# Backend do case Agibank (IA + reviews)

API pequena em **FastAPI (Python)** que o app Android chama para duas coisas extras:

1. **IA**: "Vale a pena assistir?" e "séries parecidas", usando o Claude (Anthropic).
2. **Reviews anônimas**: nota de 1 a 5 e comentário, 1 por aparelho e série, guardadas no Postgres.

O fluxo obrigatório do app (lista e detalhe) fala **direto com o TVmaze** e funciona sem este backend.
Este serviço existe para **guardar a chave da Anthropic no servidor**: o app nunca vê a chave.

```
App Android ──(X-Device-Id)──> Backend FastAPI (Railway) ──> API do Claude
                                       │
                                       └──> Postgres (Railway): tabela reviews
```

## Para quem vem de Java/Spring

| Aqui (Python) | No Spring |
|---|---|
| `FastAPI()` em `app/main.py` | `@SpringBootApplication` |
| `APIRouter` em `app/routers/*.py` | `@RestController` |
| Modelos Pydantic em `app/schemas.py` | DTOs + Bean Validation (`@Valid`) |
| `Depends(...)` | injeção de dependência (`@Autowired`), por requisição |
| SQLAlchemy em `app/db.py` / `app/models.py` | JPA/Hibernate, `@Entity` |
| `pydantic-settings` em `app/config.py` | `@ConfigurationProperties` / `application.properties` |
| `pytest` + `TestClient` + `dependency_overrides` | `@SpringBootTest` + `MockMvc` + `@MockBean` |
| `uvicorn` | o Tomcat embutido |

## Estrutura

```
backend/
├── app/
│   ├── main.py          # cria a API, registra rotas, /health, cria a tabela no start
│   ├── config.py        # variáveis de ambiente
│   ├── db.py            # conexão com o banco
│   ├── models.py        # tabela reviews
│   ├── schemas.py       # formatos de request/response
│   ├── deps.py          # leitura e validação do header X-Device-Id
│   ├── rate_limit.py    # limite diário (IA) e por minuto (reviews)
│   ├── ai.py            # chamada ao Claude + cache
│   └── routers/
│       ├── ai.py        # /ai/insight e /ai/similar
│       └── reviews.py   # /shows/{id}/reviews
├── tests/               # pytest (SQLite temporário + IA fake, roda offline)
├── schema.sql           # SQL da tabela, para referência
├── Dockerfile
├── railway.json
└── .env.example
```

## Rodar localmente

```bash
cd backend
python -m venv .venv
source .venv/bin/activate          # Windows: .venv\Scripts\activate
pip install -r requirements-dev.txt
cp .env.example .env               # e coloque sua ANTHROPIC_API_KEY
uvicorn app.main:app --reload
```

- API em `http://localhost:8000`
- Documentação interativa (Swagger) em `http://localhost:8000/docs`
- Sem `DATABASE_URL` de Postgres, usa um SQLite local (`local.db`).
- No emulador Android, o seu computador é `http://10.0.2.2:8000`.

Testes:

```bash
pytest -q
```

Os testes não chamam a Anthropic nem precisam de Postgres: usam um SQLite temporário e uma IA fake.

## Deploy no Railway (passo a passo)

1. Entre em [railway.com](https://railway.com) com o GitHub e clique em **New Project → Deploy from GitHub repo** e escolha `Case_Agibank`.
2. No serviço criado, abra **Settings**:
   - **Root Directory**: `backend` (o Railway vai achar o `Dockerfile` e o `railway.json` daí).
   - **Branch**: `main` (depois do merge do PR).
3. No projeto, clique em **+ New → Database → PostgreSQL**. O Railway cria o banco.
4. Volte ao serviço do backend → **Variables** e adicione:
   | Variável | Valor |
   |---|---|
   | `DATABASE_URL` | `${{Postgres.DATABASE_URL}}` (referência ao banco criado no passo 3) |
   | `ANTHROPIC_API_KEY` | sua chave, criada em [platform.claude.com](https://platform.claude.com) → API Keys |
   | `ANTHROPIC_MODEL` | `claude-haiku-5-5` (opcional, já é o padrão) |
   | `AI_DAILY_LIMIT_PER_DEVICE` | `20` (opcional) |
   | `AI_DAILY_LIMIT_PER_IP` | `60` (opcional) |
   | `AI_DAILY_LIMIT_GLOBAL` | `1000` (opcional, teto do serviço inteiro por dia) |
5. Em **Settings → Networking**, clique em **Generate Domain**. Você recebe algo como `https://case-agibank-production.up.railway.app`.
6. Teste: abra `https://SEU-DOMINIO/health` (deve responder `{"status":"ok"}`) e `https://SEU-DOMINIO/docs`.
7. No app, coloque essa URL em `local.properties`: `backendUrl=https://SEU-DOMINIO/`.

A tabela `reviews` é criada sozinha no primeiro start (o SQL equivalente está em `schema.sql`).

### Teto de gasto (importante: o repo e a URL são públicos)

O código e a URL do backend ficam públicos, então qualquer pessoa pode chamar a API.
A chave nunca sai do servidor, e o gasto fica limitado em camadas:

1. **No Console da Anthropic** (a proteção definitiva): em [platform.claude.com](https://platform.claude.com) → **Settings → Limits**,
   defina um **limite de gasto mensal** baixo (ex.: US$ 5). Se alguém abusar, a API para de responder e o app só mostra que a IA está indisponível.
   Vale também criar uma chave só para este projeto, para poder revogar sem afetar mais nada.
2. **Limites do backend** por dia: 20 perguntas por aparelho, 60 por IP e 1000 no total do serviço (variáveis acima).
   O device id pode ser forjado por quem ler o código; o limite por IP e o teto global seguram isso.
3. **Cache de 24h** por série e idioma: a mesma pergunta não é paga de novo.
4. **Entrada e saída pequenas**: nome até 200 caracteres, sinopse até 3000, até 10 gêneros;
   `max_tokens` baixo (800 no insight, 1200 nas sugestões) e `effort: low`.

Conta de padeiro com o Haiku 5.5 (US$ 0,10 por milhão de tokens de entrada e US$ 0,50 de saída):
cada pergunta usa algo como 500 tokens de entrada e até 800 de saída, ou seja, menos de US$ 0,0005.
O teto global de 1000 por dia dá no máximo uns US$ 0,50 por dia.

## Contrato da API

Regras gerais:

- JSON em **snake_case**.
- Toda chamada (menos `/health`) exige o header **`X-Device-Id`**: o UUID que o app gera na primeira abertura e guarda.
  Aceita letras, números e hífen, de 8 a 64 caracteres. Sem ele: **400**.
- Erros vêm como `{"detail": "mensagem"}`. Erro de validação (422) vem com `detail` em lista, padrão do FastAPI.

| Código | Quando |
|---|---|
| 200 | ok |
| 204 | review apagada |
| 400 | `X-Device-Id` ausente ou inválido |
| 422 | corpo inválido (nota fora de 1..5, idioma diferente de `pt`/`en`, etc.) |
| 429 | limite atingido (IA: por dia, por aparelho, por IP ou no total; reviews: por minuto). O app mostra "limite atingido". |
| 503 | IA indisponível (sem chave, erro ou recusa da Anthropic). O app esconde/avisa e segue normal. |

### `POST /ai/insight`: "Vale a pena assistir?"

Request:

```http
POST /ai/insight
X-Device-Id: 3f2c9a1e-7b4d-4c1a-9f0e-2a6b8c4d1e77
Content-Type: application/json

{
  "show_id": 169,
  "name": "Breaking Bad",
  "summary": "A high school chemistry teacher diagnosed with cancer turns to manufacturing meth...",
  "genres": ["Drama", "Crime", "Thriller"],
  "language": "pt"
}
```

- `summary` pode ser `null` e deve vir **sem HTML** (o TVmaze manda com `<p>`, o app limpa antes).
- `language`: `"pt"` ou `"en"`, define o idioma da resposta.

Response 200:

```json
{
  "text": "Vale sim. É para quem curte drama intenso e personagens que mudam aos poucos; a atuação de Bryan Cranston segura cada episódio.",
  "cached": false
}
```

`cached: true` quando a mesma série no mesmo idioma já foi perguntada (por qualquer aparelho) nas últimas 24h.
Resposta em cache **não gasta** o limite diário do aparelho. Se a IA falhar, também não gasta.

### `POST /ai/similar`: séries parecidas (opcional no app)

Mesmo corpo do `/ai/insight`. Response 200:

```json
{
  "suggestions": [
    { "name": "Better Call Saul", "reason": "Mesmo universo, mesma tensão moral e humor seco." },
    { "name": "Ozark", "reason": "Família comum afundando no crime organizado." },
    { "name": "Narcos", "reason": "Tráfico de drogas contado com ritmo de thriller." },
    { "name": "The Sopranos", "reason": "Anti-herói complexo dividido entre família e crime." },
    { "name": "Fargo", "reason": "Gente comum, crime e consequências que fogem do controle." }
  ],
  "cached": false
}
```

Os nomes vêm no título original para o app buscar no TVmaze (`/search/shows?q=<nome>`) e mostrar o pôster.
Conta no mesmo limite diário do `/ai/insight`.

### `GET /shows/{show_id}/reviews`: média e lista

`show_id` é o id da série no TVmaze. Query opcional `limit` (1 a 200, padrão 50).

```http
GET /shows/169/reviews
X-Device-Id: 3f2c9a1e-7b4d-4c1a-9f0e-2a6b8c4d1e77
```

Response 200:

```json
{
  "average": 4.5,
  "count": 2,
  "reviews": [
    { "rating": 5, "text": "Melhor série que já vi", "created_at": "2026-11-26T01:10:55.319246Z", "mine": true },
    { "rating": 4, "text": null, "created_at": "2026-11-25T22:03:10.120000Z", "mine": false }
  ]
}
```

- Sem reviews: `{"average": null, "count": 0, "reviews": []}`.
- `average` com até 2 casas decimais; `count` é o total da série (a lista traz as mais recentes).
- `mine: true` marca a review deste `X-Device-Id`; ela sempre aparece na lista, mesmo que fora do `limit`.
- `created_at` é ISO 8601 em UTC (pode vir com `Z` ou `+00:00`; `Instant.parse`/`OffsetDateTime.parse` leem os dois).

### `POST /shows/{show_id}/reviews`: criar ou editar a minha

Upsert: se este aparelho já avaliou a série, atualiza; senão, cria.

```http
POST /shows/169/reviews
X-Device-Id: 3f2c9a1e-7b4d-4c1a-9f0e-2a6b8c4d1e77
Content-Type: application/json

{ "rating": 5, "text": "Melhor série que já vi" }
```

- `rating`: inteiro de 1 a 5 (obrigatório).
- `text`: opcional, até 1000 caracteres; texto em branco vira `null`.

Response 200: o **mesmo formato do GET**, já atualizado (o app só substitui o estado da tela).
Limite: 10 envios por minuto por aparelho (429 acima disso).

### `DELETE /shows/{show_id}/reviews/me`: apagar a minha

Response 204, sem corpo (também 204 se não havia review).

### `GET /health`

`{"status": "ok"}`. Usado pelo healthcheck do Railway.

## Decisões e limites conhecidos

- **Sem login**: o aparelho é identificado por um UUID anônimo. Desinstalar o app gera outro UUID (uma nova "pessoa"). É uma troca consciente por simplicidade.
- **Modelo**: `claude-haiku-5-5` com `effort: low`, porque a pergunta é simples e a resposta é curta: rápido e barato. Dá para trocar pela variável `ANTHROPIC_MODEL`.
- **IP real**: atrás do proxy do Railway, o IP vem do header `X-Real-IP` (ou do último item de `X-Forwarded-For`).
- **Cache e limites ficam em memória**: valem para 1 instância e zeram quando o serviço reinicia. Com mais instâncias, o próximo passo é levar isso para o Postgres ou um Redis.
- **Sugestões com JSON garantido**: `/ai/similar` usa *structured outputs* do SDK da Anthropic (`messages.parse` com um modelo Pydantic), então a resposta sempre vem no formato certo.
- **Migração**: a tabela é criada no start (`create_all`, idempotente). Se o schema crescer, o caminho natural é Alembic (o "Flyway do Python").
