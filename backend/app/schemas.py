"""Formatos de entrada/saída da API (equivalem aos DTOs no Spring).

O Pydantic valida o JSON que chega (como @Valid + Bean Validation) e
serializa o que sai. Os campos estão em snake_case, que é o contrato
combinado com o app.
"""
from datetime import datetime
from typing import Annotated, Literal

from pydantic import BaseModel, Field, field_validator


# ---------- Reviews ----------

class ReviewIn(BaseModel):
    rating: int = Field(ge=1, le=5, description="Nota de 1 a 5")
    text: str | None = Field(default=None, max_length=1000)

    @field_validator("text")
    @classmethod
    def blank_to_none(cls, v: str | None) -> str | None:
        if v is None:
            return None
        v = v.strip()
        return v or None


class ReviewOut(BaseModel):
    rating: int
    text: str | None
    created_at: datetime
    mine: bool


class ReviewsSummary(BaseModel):
    average: float | None = Field(description="Média das notas, null se não houver reviews")
    count: int
    reviews: list[ReviewOut]


# ---------- IA ----------

class ShowInfo(BaseModel):
    show_id: int
    name: str = Field(min_length=1, max_length=200)
    summary: str | None = Field(default=None, max_length=3000, description="Sinopse já sem HTML")
    genres: list[Annotated[str, Field(max_length=40)]] = Field(default_factory=list, max_length=10)
    language: Literal["pt", "en"] = "pt"


class InsightOut(BaseModel):
    text: str
    cached: bool


class SimilarShow(BaseModel):
    name: str
    reason: str


class SimilarOut(BaseModel):
    suggestions: list[SimilarShow]
    cached: bool
