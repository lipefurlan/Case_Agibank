from tests.conftest import DEVICE_A, DEVICE_B, headers

URL = "/shows/1/reviews"


def test_health(client):
    assert client.get("/health").json() == {"status": "ok"}


def test_lista_vazia(client):
    r = client.get(URL, headers=headers())
    assert r.status_code == 200
    assert r.json() == {"average": None, "count": 0, "reviews": []}


def test_exige_device_id(client):
    assert client.get(URL).status_code == 400
    assert client.post(URL, json={"rating": 5}, headers={"X-Device-Id": "x"}).status_code == 400


def test_cria_review_e_calcula_media(client):
    client.post(URL, json={"rating": 5, "text": "Ótima"}, headers=headers(DEVICE_A))
    r = client.post(URL, json={"rating": 2, "text": None}, headers=headers(DEVICE_B))
    body = r.json()
    assert r.status_code == 200
    assert body["count"] == 2
    assert body["average"] == 3.5
    mine = [rv for rv in body["reviews"] if rv["mine"]]
    assert len(mine) == 1 and mine[0]["rating"] == 2


def test_mine_depende_do_aparelho(client):
    client.post(URL, json={"rating": 4}, headers=headers(DEVICE_A))
    as_b = client.get(URL, headers=headers(DEVICE_B)).json()
    assert as_b["reviews"][0]["mine"] is False
    as_a = client.get(URL, headers=headers(DEVICE_A)).json()
    assert as_a["reviews"][0]["mine"] is True


def test_upsert_um_por_aparelho(client):
    client.post(URL, json={"rating": 1, "text": "ruim"}, headers=headers())
    r = client.post(URL, json={"rating": 5, "text": "  mudei de ideia  "}, headers=headers())
    body = r.json()
    assert body["count"] == 1
    assert body["reviews"][0]["rating"] == 5
    assert body["reviews"][0]["text"] == "mudei de ideia"


def test_reviews_separadas_por_serie(client):
    client.post("/shows/1/reviews", json={"rating": 5}, headers=headers())
    assert client.get("/shows/2/reviews", headers=headers()).json()["count"] == 0


def test_valida_nota(client):
    assert client.post(URL, json={"rating": 0}, headers=headers()).status_code == 422
    assert client.post(URL, json={"rating": 6}, headers=headers()).status_code == 422


def test_apaga_minha_review(client):
    client.post(URL, json={"rating": 3}, headers=headers())
    assert client.delete(f"{URL}/me", headers=headers()).status_code == 204
    assert client.get(URL, headers=headers()).json()["count"] == 0


def test_rate_limit_de_escrita(client):
    for _ in range(5):
        assert client.post(URL, json={"rating": 3}, headers=headers()).status_code == 200
    assert client.post(URL, json={"rating": 3}, headers=headers()).status_code == 429
