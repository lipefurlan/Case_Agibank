"""Configuração dos testes.

Usamos um SQLite temporário no lugar do Postgres e um FakeAi no lugar
do Claude, então os testes rodam offline, sem chave e sem custo.
(Analogia: @MockBean no Spring Boot Test.)
"""
import os
import tempfile

_tmp = tempfile.NamedTemporaryFile(suffix=".db", delete=False)
os.environ["DATABASE_URL"] = f"sqlite:///{_tmp.name}"
os.environ["ANTHROPIC_API_KEY"] = ""
os.environ["AI_DAILY_LIMIT_PER_DEVICE"] = "3"
os.environ["AI_DAILY_LIMIT_PER_IP"] = "5"
os.environ["AI_DAILY_LIMIT_GLOBAL"] = "8"
os.environ["REVIEWS_WRITES_PER_MINUTE"] = "5"

import pytest  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402

from app.ai import AiUnavailable, get_ai_service  # noqa: E402
from app.db import Base, engine  # noqa: E402
from app.main import app  # noqa: E402
from app.routers import ai as ai_router  # noqa: E402
from app.routers import reviews as reviews_router  # noqa: E402
from app.schemas import SimilarShow  # noqa: E402

DEVICE_A = "11111111-1111-1111-1111-111111111111"
DEVICE_B = "22222222-2222-2222-2222-222222222222"


class FakeAi:
    def __init__(self):
        self.calls = 0
        self.fail = False

    async def insight(self, show):
        self.calls += 1
        if self.fail:
            raise AiUnavailable("fora do ar")
        return f"Vale sim: {show.name} ({show.language})."

    async def similar(self, show):
        self.calls += 1
        if self.fail:
            raise AiUnavailable("fora do ar")
        return [SimilarShow(name=f"Parecida {i}", reason="mesmo clima") for i in range(5)]


@pytest.fixture
def fake_ai():
    fake = FakeAi()
    app.dependency_overrides[get_ai_service] = lambda: fake
    yield fake
    app.dependency_overrides.pop(get_ai_service, None)


@pytest.fixture
def client(fake_ai):
    # Estado limpo a cada teste: banco, cache e limites
    Base.metadata.drop_all(bind=engine)
    ai_router.reset_limits()
    reviews_router.write_limiter.reset()
    with TestClient(app) as c:  # o `with` roda o lifespan (cria as tabelas)
        yield c


def headers(device: str = DEVICE_A) -> dict:
    return {"X-Device-Id": device}
