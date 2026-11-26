"""Endpoints de IA: 'Vale a pena assistir?' e séries parecidas.

Fluxo de cada chamada:
1. Tem no cache (mesma série + idioma)? Devolve na hora, sem custo e sem
   gastar o limite do aparelho (`cached: true`).
2. O aparelho ainda tem cota hoje? Se não, HTTP 429.
3. Chama o Claude, guarda no cache e só então desconta 1 da cota
   (se a IA falhar, o usuário não perde uma tentativa).
"""
from fastapi import APIRouter, Depends, HTTPException

from app.ai import AiService, AiUnavailable, TTLCache, get_ai_service
from app.config import get_settings
from app.deps import device_id
from app.rate_limit import DailyQuota
from app.schemas import InsightOut, ShowInfo, SimilarOut

router = APIRouter(prefix="/ai", tags=["ai"])

_settings = get_settings()
quota = DailyQuota(limit=_settings.ai_daily_limit_per_device)
cache = TTLCache(ttl_seconds=_settings.ai_cache_ttl_seconds)

LIMIT_MSG = "Limite diário de perguntas à IA atingido"


def _check_quota(me: str) -> None:
    if quota.remaining(me) <= 0:
        raise HTTPException(status_code=429, detail=LIMIT_MSG)


@router.post("/insight", response_model=InsightOut)
async def insight(show: ShowInfo, me: str = Depends(device_id), ai: AiService = Depends(get_ai_service)):
    """Responde 'Vale a pena assistir?' em até 3 frases."""
    key = ("insight", show.show_id, show.language)
    if (hit := cache.get(key)) is not None:
        return InsightOut(text=hit, cached=True)

    _check_quota(me)
    try:
        text = await ai.insight(show)
    except AiUnavailable as e:
        raise HTTPException(status_code=503, detail=str(e)) from e
    cache.set(key, text)
    quota.consume(me)
    return InsightOut(text=text, cached=False)


@router.post("/similar", response_model=SimilarOut)
async def similar(show: ShowInfo, me: str = Depends(device_id), ai: AiService = Depends(get_ai_service)):
    """Sugere 5 séries parecidas (o app pode buscar cada nome no TVmaze)."""
    key = ("similar", show.show_id, show.language)
    if (hit := cache.get(key)) is not None:
        return SimilarOut(suggestions=hit, cached=True)

    _check_quota(me)
    try:
        suggestions = await ai.similar(show)
    except AiUnavailable as e:
        raise HTTPException(status_code=503, detail=str(e)) from e
    cache.set(key, suggestions)
    quota.consume(me)
    return SimilarOut(suggestions=suggestions, cached=False)
