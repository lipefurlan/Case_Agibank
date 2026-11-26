"""Integração com a API da Anthropic (Claude).

A chave fica só aqui no servidor (variável ANTHROPIC_API_KEY). O app
Android nunca vê a chave: ele chama este backend, e o backend chama o
Claude. Analogia Spring: é um @Service que usa um client HTTP (como um
Feign client), só que o client é o SDK oficial `anthropic`.
"""
import threading
import time
from functools import lru_cache

import anthropic
from pydantic import BaseModel

from app.config import get_settings
from app.schemas import ShowInfo, SimilarShow


class AiUnavailable(Exception):
    """A IA não pôde responder (sem chave, erro na Anthropic, recusa...)."""


class TTLCache:
    """Cache simples em memória: a mesma pergunta não é paga duas vezes."""

    def __init__(self, ttl_seconds: int):
        self.ttl = ttl_seconds
        self._lock = threading.Lock()
        self._data: dict[tuple, tuple[float, object]] = {}

    def get(self, key: tuple):
        with self._lock:
            item = self._data.get(key)
            if item is None:
                return None
            expires_at, value = item
            if time.monotonic() > expires_at:
                del self._data[key]
                return None
            return value

    def set(self, key: tuple, value) -> None:
        with self._lock:
            self._data[key] = (time.monotonic() + self.ttl, value)

    def clear(self) -> None:
        with self._lock:
            self._data.clear()


# ---------- Prompts ----------

_INSIGHT_SYSTEM = {
    "pt": (
        "Você é um crítico de séries simpático e direto, dentro de um app de séries. "
        "O usuário quer saber se vale a pena assistir a uma série. "
        "Responda em português do Brasil, em no máximo 3 frases curtas (até 60 palavras). "
        "Comece com 'Vale sim', 'Depende' ou 'Talvez não', diga para quem a série é indicada "
        "e cite um ponto forte. Sem spoilers, sem markdown, sem listas, sem emojis. "
        "Se não conhecer a série, baseie-se só na sinopse e nos gêneros informados."
    ),
    "en": (
        "You are a friendly, straight-talking TV critic inside a TV shows app. "
        "The user wants to know whether a show is worth watching. "
        "Answer in English, in at most 3 short sentences (up to 60 words). "
        "Start with 'Yes', 'It depends' or 'Probably not', say who the show is for "
        "and name one strength. No spoilers, no markdown, no lists, no emojis. "
        "If you don't know the show, rely only on the synopsis and genres given."
    ),
}

_SIMILAR_SYSTEM = {
    "pt": (
        "Você recomenda séries de TV. Sugira 5 séries reais e conhecidas parecidas com a informada "
        "(não repita a própria série). Use o nome original da série, como aparece no TVmaze, "
        "para o app conseguir buscar. O motivo deve ter no máximo 15 palavras, em português do Brasil."
    ),
    "en": (
        "You recommend TV shows. Suggest 5 real, well-known shows similar to the given one "
        "(do not repeat the show itself). Use the show's original title, as listed on TVmaze, "
        "so the app can search for it. Each reason must be at most 15 words, in English."
    ),
}


def _describe(show: ShowInfo) -> str:
    genres = ", ".join(show.genres) if show.genres else "-"
    summary = show.summary or "-"
    return f"Série / Show: {show.name}\nGêneros / Genres: {genres}\nSinopse / Synopsis: {summary}"


class _SimilarList(BaseModel):
    suggestions: list[SimilarShow]


# ---------- Serviço ----------

class AiService:
    def __init__(self, client: anthropic.AsyncAnthropic | None, model: str):
        self.client = client
        self.model = model

    def _require_client(self) -> anthropic.AsyncAnthropic:
        if self.client is None:
            raise AiUnavailable("ANTHROPIC_API_KEY não configurada")
        return self.client

    async def insight(self, show: ShowInfo) -> str:
        """'Vale a pena assistir?' em texto curto."""
        client = self._require_client()
        try:
            response = await client.messages.create(
                model=self.model,
                max_tokens=800,  # teto baixo: resposta curta e custo previsível
                # effort "low": pergunta simples, resposta curta, gasta menos tokens
                output_config={"effort": "low"},
                system=_INSIGHT_SYSTEM[show.language],
                messages=[{"role": "user", "content": _describe(show)}],
            )
        except anthropic.APIError as e:  # rede, 429, 5xx, 4xx...
            raise AiUnavailable(f"Erro ao chamar a IA: {type(e).__name__}") from e

        if response.stop_reason == "refusal":
            raise AiUnavailable("A IA não quis responder sobre esta série")
        text = "".join(b.text for b in response.content if b.type == "text").strip()
        if not text:
            raise AiUnavailable("A IA respondeu vazio")
        return text

    async def similar(self, show: ShowInfo) -> list[SimilarShow]:
        """5 séries parecidas, em JSON validado (structured outputs)."""
        client = self._require_client()
        try:
            response = await client.messages.parse(
                model=self.model,
                max_tokens=1200,
                output_config={"effort": "low"},
                output_format=_SimilarList,
                system=_SIMILAR_SYSTEM[show.language],
                messages=[{"role": "user", "content": _describe(show)}],
            )
        except anthropic.APIError as e:
            raise AiUnavailable(f"Erro ao chamar a IA: {type(e).__name__}") from e

        if response.stop_reason == "refusal" or response.parsed_output is None:
            raise AiUnavailable("A IA não conseguiu sugerir séries")
        return response.parsed_output.suggestions[:5]


@lru_cache
def get_ai_service() -> AiService:
    """Cria o serviço uma vez (singleton). Nos testes isso é trocado por um fake."""
    settings = get_settings()
    client = (
        anthropic.AsyncAnthropic(api_key=settings.anthropic_api_key, timeout=30.0, max_retries=2)
        if settings.anthropic_api_key
        else None
    )
    return AiService(client, settings.anthropic_model)
