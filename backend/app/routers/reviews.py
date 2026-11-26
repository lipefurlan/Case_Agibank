"""Reviews anônimas: 1 por aparelho e série.

Analogia Spring: é um @RestController. O `Depends(...)` injeta a sessão
do banco e o device id em cada requisição.
"""
from fastapi import APIRouter, Depends, HTTPException, Path, Query, Response
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.config import get_settings
from app.db import get_db
from app.deps import device_id
from app.models import Review
from app.rate_limit import SlidingWindow
from app.schemas import ReviewIn, ReviewOut, ReviewsSummary

router = APIRouter(prefix="/shows/{show_id}/reviews", tags=["reviews"])

write_limiter = SlidingWindow(limit=get_settings().reviews_writes_per_minute, window_seconds=60)

ShowId = Path(ge=1, description="id da série no TVmaze")


def build_summary(db: Session, show_id: int, me: str, limit: int = 50) -> ReviewsSummary:
    avg, count = db.execute(
        select(func.avg(Review.rating), func.count(Review.id)).where(Review.show_id == show_id)
    ).one()
    rows = db.scalars(
        select(Review)
        .where(Review.show_id == show_id)
        .order_by(Review.created_at.desc(), Review.id.desc())
        .limit(limit)
    ).all()
    reviews = [
        ReviewOut(rating=r.rating, text=r.text, created_at=r.created_at, mine=r.device_id == me)
        for r in rows
    ]
    # Garante que a review do próprio aparelho sempre aparece, mesmo fora do limite
    if not any(r.mine for r in reviews):
        own = db.scalar(select(Review).where(Review.show_id == show_id, Review.device_id == me))
        if own:
            reviews.insert(0, ReviewOut(rating=own.rating, text=own.text, created_at=own.created_at, mine=True))
    return ReviewsSummary(
        average=round(float(avg), 2) if avg is not None else None,
        count=count,
        reviews=reviews,
    )


@router.get("", response_model=ReviewsSummary)
def list_reviews(
    show_id: int = ShowId,
    limit: int = Query(default=50, ge=1, le=200),
    me: str = Depends(device_id),
    db: Session = Depends(get_db),
):
    """Média, total e as reviews mais recentes da série (`mine` marca a sua)."""
    return build_summary(db, show_id, me, limit)


@router.post("", response_model=ReviewsSummary)
def upsert_review(
    body: ReviewIn,
    show_id: int = ShowId,
    me: str = Depends(device_id),
    db: Session = Depends(get_db),
):
    """Cria ou atualiza a review deste aparelho para a série (upsert)."""
    if not write_limiter.allow(me):
        raise HTTPException(status_code=429, detail="Muitas reviews em pouco tempo, tente de novo em instantes")

    review = db.scalar(select(Review).where(Review.show_id == show_id, Review.device_id == me))
    if review is None:
        review = Review(show_id=show_id, device_id=me, rating=body.rating, text=body.text)
        db.add(review)
    else:
        review.rating = body.rating
        review.text = body.text
    db.commit()
    return build_summary(db, show_id, me)


@router.delete("/me", status_code=204)
def delete_my_review(
    show_id: int = ShowId,
    me: str = Depends(device_id),
    db: Session = Depends(get_db),
):
    """Apaga a review deste aparelho (se existir)."""
    review = db.scalar(select(Review).where(Review.show_id == show_id, Review.device_id == me))
    if review:
        db.delete(review)
        db.commit()
    return Response(status_code=204)
