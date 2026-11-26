"""Endpoints de IA: 'Vale a pena assistir?' e séries parecidas.

Fluxo de cada chamada:
1. Tem no cache (mesma série + idioma)? Devolve na hora, sem custo e sem
   gastar o limite do aparelho (`cached: true`).
2. Ainda há cota hoje para o aparelho, para o IP e no total do serviço?
   Se não, HTTP 429. (O device id pode ser forjado por quem ler o código
   público; o limite por IP e o teto global seguram o gasto mesmo assim.)
3. Chama o Claude, guarda no cache e só então desconta 1 das cotas
   (se a IA falhar, o usuário não perde uma tentativa).
"""
from fastapi import APIRouter, Depends, HTTPException

from app.ai import AiService, AiUnavailable, TTLCache, get_ai_service
from app.config import get_settings
from app.deps import client_ip, device_id
from app.rate_limit import DailyQuota
from app.schemas import InsightOut, ShowInfo, SimilarOut

router = APIRouter(prefix="/ai", tags=["ai"])

_settings = get_settings()
quota = DailyQuota(limit=_settings.ai_daily_limit_per_device)
ip_quota = DailyQuota(limit=_settings.ai_daily_limit_per_ip)
global_quota = DailyQuota(limit=_settings.ai_daily_limit_global)
GLOBAL = "global"
cache = TTLCache(ttl_seconds=_settings.ai_cache_ttl_seconds)

LIMIT_MSG = "Limite diário de perguntas à IA atingido"


def _check_quota(me: str, ip: str) -> None:
    if quota.remaining(me) <= 0 or ip_quota.remaining(ip) <= 0 or global_quota.remaining(GLOBAL) <= 0:
        raise HTTPException(status_code=429, detail=LIMIT_MSG)


def _consume(me: str, ip: str) -> None:
    quota.consume(me)
    ip_quota.consume(ip)
    global_quota.consume(GLOBAL)


def reset_limits() -> None:
    """Usado nos testes."""
    for q in (quota, ip_quota, global_quota):
        q.reset()
    cache.clear()


@router.post("/insight", response_model=InsightOut)
async def insight(show: ShowInfo, me: str = Depends(device_id), ip: str = Depends(client_ip), ai: AiService = Depends(get_ai_service)):
    """Responde 'Vale a pena assistir?' em até 3 frases."""
    key = ("insight", show.show_id, show.language)
    if (hit := cache.get(key)) is not None:
        return InsightOut(text=hit, cached=True)

    _check_quota(me, ip)
    try:
        text = await ai.insight(show)
    except AiUnavailable as e:
        raise HTTPException(status_code=503, detail=str(e)) from e
    cache.set(key, text)
    _consume(me, ip)
    return InsightOut(text=text, cached=False)


@router.post("/similar", response_model=SimilarOut)
async def similar(show: ShowInfo, me: str = Depends(device_id), ip: str = Depends(client_ip), ai: AiService = Depends(get_ai_service)):
    """Sugere 5 séries parecidas (o app pode buscar cada nome no TVmaze)."""
    key = ("similar", show.show_id, show.language)
    if (hit := cache.get(key)) is not None:
        return SimilarOut(suggestions=hit, cached=True)

    _check_quota(me, ip)
    try:
        suggestions = await ai.similar(show)
    except AiUnavailable as e:
        raise HTTPException(status_code=503, detail=str(e)) from e
    cache.set(key, suggestions)
    _consume(me, ip)
    return SimilarOut(suggestions=suggestions, cached=False)
