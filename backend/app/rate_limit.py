"""Limites de uso por aparelho, em memória.

Simples de propósito: vale para 1 instância no Railway (o caso aqui) e
zera quando o serviço reinicia. Com várias instâncias, o próximo passo
seria guardar os contadores no Postgres ou num Redis.
"""
import threading
import time
from collections import defaultdict, deque
from datetime import datetime, timezone


class DailyQuota:
    """N chamadas por aparelho por dia (dia em UTC)."""

    def __init__(self, limit: int):
        self.limit = limit
        self._lock = threading.Lock()
        self._counts: dict[tuple[str, str], int] = defaultdict(int)

    @staticmethod
    def _today() -> str:
        return datetime.now(timezone.utc).date().isoformat()

    def remaining(self, key: str) -> int:
        with self._lock:
            return max(0, self.limit - self._counts[(key, self._today())])

    def consume(self, key: str) -> bool:
        """Conta 1 uso. Retorna False se já estourou o limite."""
        with self._lock:
            k = (key, self._today())
            if self._counts[k] >= self.limit:
                return False
            self._counts[k] += 1
            return True

    def reset(self) -> None:
        with self._lock:
            self._counts.clear()


class SlidingWindow:
    """N chamadas por aparelho dentro de uma janela de X segundos."""

    def __init__(self, limit: int, window_seconds: float = 60.0):
        self.limit = limit
        self.window = window_seconds
        self._lock = threading.Lock()
        self._hits: dict[str, deque[float]] = defaultdict(deque)

    def allow(self, key: str) -> bool:
        now = time.monotonic()
        with self._lock:
            hits = self._hits[key]
            while hits and now - hits[0] > self.window:
                hits.popleft()
            if len(hits) >= self.limit:
                return False
            hits.append(now)
            return True

    def reset(self) -> None:
        with self._lock:
            self._hits.clear()
