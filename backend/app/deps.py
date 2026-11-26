"""Dependências compartilhadas pelos endpoints."""
import re

from fastapi import Header, HTTPException

_DEVICE_ID_RE = re.compile(r"^[A-Za-z0-9-]{8,64}$")


def device_id(x_device_id: str | None = Header(default=None)) -> str:
    """Lê o header X-Device-Id (UUID gerado pelo app na 1ª abertura).

    Não é login: só identifica o aparelho de forma anônima, para
    "1 review por aparelho" e para o limite de uso da IA.
    """
    if not x_device_id or not _DEVICE_ID_RE.match(x_device_id):
        raise HTTPException(status_code=400, detail="Header X-Device-Id ausente ou inválido")
    return x_device_id
