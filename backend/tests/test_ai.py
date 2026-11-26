from app.db import normalize_database_url
from tests.conftest import DEVICE_A, DEVICE_B, headers

SHOW = {
    "show_id": 42,
    "name": "Postman Pat",
    "summary": "Um carteiro e seu gato.",
    "genres": ["Children"],
    "language": "pt",
}


def test_insight_responde(client, fake_ai):
    r = client.post("/ai/insight", json=SHOW, headers=headers())
    assert r.status_code == 200
    assert r.json() == {"text": "Vale sim: Postman Pat (pt).", "cached": False}


def test_insight_usa_cache(client, fake_ai):
    client.post("/ai/insight", json=SHOW, headers=headers(DEVICE_A))
    r = client.post("/ai/insight", json=SHOW, headers=headers(DEVICE_B))
    assert r.json()["cached"] is True
    assert fake_ai.calls == 1


def test_cache_separa_idioma(client, fake_ai):
    client.post("/ai/insight", json=SHOW, headers=headers())
    r = client.post("/ai/insight", json={**SHOW, "language": "en"}, headers=headers())
    assert r.json() == {"text": "Vale sim: Postman Pat (en).", "cached": False}


def test_limite_diario_429(client, fake_ai):
    for i in range(3):  # limite de teste = 3
        assert client.post("/ai/insight", json={**SHOW, "show_id": i}, headers=headers()).status_code == 200
    r = client.post("/ai/insight", json={**SHOW, "show_id": 99}, headers=headers())
    assert r.status_code == 429
    # outro aparelho não é afetado
    assert client.post("/ai/insight", json={**SHOW, "show_id": 99}, headers=headers(DEVICE_B)).status_code == 200


def test_cache_nao_gasta_limite(client, fake_ai):
    for _ in range(10):
        assert client.post("/ai/insight", json=SHOW, headers=headers()).status_code == 200
    assert fake_ai.calls == 1


def test_falha_da_ia_vira_503_e_nao_gasta_limite(client, fake_ai):
    fake_ai.fail = True
    for _ in range(5):
        assert client.post("/ai/insight", json=SHOW, headers=headers()).status_code == 503
    fake_ai.fail = False
    assert client.post("/ai/insight", json=SHOW, headers=headers()).status_code == 200


def test_valida_idioma(client):
    assert client.post("/ai/insight", json={**SHOW, "language": "es"}, headers=headers()).status_code == 422


def test_exige_device_id(client):
    assert client.post("/ai/insight", json=SHOW).status_code == 400


def test_similar(client, fake_ai):
    r = client.post("/ai/similar", json=SHOW, headers=headers())
    body = r.json()
    assert r.status_code == 200
    assert len(body["suggestions"]) == 5
    assert body["suggestions"][0] == {"name": "Parecida 0", "reason": "mesmo clima"}
    assert body["cached"] is False


def test_sem_chave_retorna_503(client):
    from app.ai import AiService
    from app.ai import get_ai_service
    from app.main import app

    app.dependency_overrides[get_ai_service] = lambda: AiService(None, "claude-haiku-5-5")
    r = client.post("/ai/insight", json=SHOW, headers=headers())
    assert r.status_code == 503


def test_normaliza_url_do_railway():
    assert normalize_database_url("postgresql://u:p@h:5432/db") == "postgresql+psycopg://u:p@h:5432/db"
    assert normalize_database_url("postgres://u:p@h/db") == "postgresql+psycopg://u:p@h/db"
    assert normalize_database_url("sqlite:///x.db") == "sqlite:///x.db"


def test_limite_por_ip_mesmo_trocando_device(client, fake_ai):
    # Simula alguém forjando um device id novo a cada chamada, sempre do mesmo IP
    ip = {"X-Real-IP": "200.1.2.3"}
    for i in range(5):  # limite por IP de teste = 5
        h = {**headers(f"forjado-{i:04d}"), **ip}
        assert client.post("/ai/insight", json={**SHOW, "show_id": i}, headers=h).status_code == 200
    h = {**headers("forjado-9999"), **ip}
    assert client.post("/ai/insight", json={**SHOW, "show_id": 99}, headers=h).status_code == 429


def test_teto_global(client, fake_ai):
    # 8 chamadas novas (teto global de teste) vindas de IPs e aparelhos diferentes
    for i in range(8):
        h = {**headers(f"device-{i:04d}"), "X-Real-IP": f"10.0.0.{i}"}
        assert client.post("/ai/insight", json={**SHOW, "show_id": i}, headers=h).status_code == 200
    h = {**headers("device-9999"), "X-Real-IP": "10.0.0.99"}
    assert client.post("/ai/insight", json={**SHOW, "show_id": 99}, headers=h).status_code == 429


def test_limita_tamanho_da_entrada(client):
    big = {**SHOW, "summary": "x" * 3001}
    assert client.post("/ai/insight", json=big, headers=headers()).status_code == 422
    many = {**SHOW, "genres": ["g"] * 11}
    assert client.post("/ai/insight", json=many, headers=headers()).status_code == 422
