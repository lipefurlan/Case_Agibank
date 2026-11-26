# Backend do case Agibank (IA + reviews)

API em **Spring Boot 3 + Kotlin** que o app Android usa para dois extras:

1. **IA**: "Vale a pena assistir?" (com selo *yes / maybe / skip*) e "séries parecidas", usando o Claude (Anthropic).
2. **Reviews anônimas**: nota de 1 a 5 e comentário, 1 por aparelho e série, guardadas no Postgres.

O fluxo obrigatório do app (lista e detalhe) fala **direto com o TVmaze** e funciona sem este backend.
Ele existe para **guardar a chave da Anthropic no servidor**: o app nunca vê a chave.

```
App Android ──(X-Device-Id)──> Backend Spring Boot (Railway) ──> API do Claude
                                         │
                                         └──> Postgres (Railway): tabela reviews (Flyway)
```

Tudo em Kotlin, igual ao app: o mesmo idioma do front ao back.

## Stack

| Peça | Escolha | Por quê |
|---|---|---|
| Linguagem | Kotlin 2.2 (JVM 21) | mesma linguagem do app |
| Framework | Spring Boot 3.5 (Web MVC, Validation, Data JPA, Actuator) | o Spring que já uso no dia a dia |
| Banco | Postgres no Railway, **Flyway** para migrações | schema versionado em SQL (`src/main/resources/db/migration`) |
| Local e testes | H2 em memória no modo Postgres | roda sem instalar nada |
| IA | SDK oficial `com.anthropic:anthropic-java`, modelo `claude-haiku-5-5` | rápido e barato para respostas curtas |
| Cache | Caffeine (24h) | a mesma pergunta não é paga duas vezes |
| Testes | JUnit 5 + **MockK** + springmockk + MockMvc | MockK é o "Mockito do Kotlin" |
| Build e deploy | Gradle (Kotlin DSL), Dockerfile em 2 estágios, `railway.json` | o Railway detecta o Dockerfile sozinho |

## Estrutura

```
backend/
├── build.gradle.kts              # dependências (o "pom.xml")
├── Dockerfile / railway.json     # deploy
├── .env.example                  # variáveis (sem chave real)
└── src/
    ├── main/kotlin/br/com/agibankcase/backend/
    │   ├── Application.kt        # main + conversão da DATABASE_URL do Railway
    │   ├── config/               # AppProperties (@ConfigurationProperties), WebConfig, DatabaseUrl
    │   ├── web/                  # @DeviceId (header X-Device-Id), IP do cliente, tratamento de erros
    │   ├── ratelimit/            # cota diária e janela por minuto, em memória
    │   ├── review/               # Entity, Repository, Service, Controller, DTOs
    │   └── ai/                   # AiClient (interface), ClaudeAiClient, AiService (cache + limites), Controller
    ├── main/resources/
    │   ├── application.yml
    │   └── db/migration/V1__create_reviews.sql
    └── test/kotlin/...           # 24 testes (unidade com MockK + integração com MockMvc e H2)
```

Camadas no padrão Controller → Service → Repository. A IA fica atrás da interface `AiClient`,
então nos testes ela é trocada por um mock (`@MockkBean`) e nada chama a Anthropic.

## Rodar localmente

Requisito: JDK 21 (o Gradle Wrapper baixa o resto).

```bash
cd backend
export ANTHROPIC_API_KEY=sk-ant-...   # opcional: sem ela, os endpoints de IA respondem 503
./gradlew bootRun
```

- API em `http://localhost:8080`, health em `http://localhost:8080/health`.
- Sem `DATABASE_URL`, usa H2 em memória (as reviews somem ao reiniciar).
- Para usar um Postgres local: `export DATABASE_URL=postgresql://user:senha@localhost:5432/banco`.
- No emulador Android, o seu computador é `http://10.0.2.2:8080`.

Testes:

```bash
./gradlew test
```

## Deploy no Railway (passo a passo)

1. Entre em [railway.com](https://railway.com) com o GitHub → **New Project → Deploy from GitHub repo** → `Case_Agibank`.
2. No serviço criado, em **Settings**:
   - **Root Directory**: `backend` (o Railway acha o `Dockerfile` e o `railway.json` ali).
   - **Branch**: `main` (depois do merge do PR).
3. No projeto, **+ New → Database → PostgreSQL**.
4. No serviço do backend → **Variables**:
   | Variável | Valor |
   |---|---|
   | `DATABASE_URL` | `${{Postgres.DATABASE_URL}}` (referência ao banco do passo 3) |
   | `ANTHROPIC_API_KEY` | sua chave, criada em [platform.claude.com](https://platform.claude.com) → API Keys |
   | `ANTHROPIC_MODEL` | `claude-haiku-5-5` (opcional, já é o padrão) |
   | `AI_DAILY_LIMIT_PER_DEVICE` | `20` (opcional) |
   | `AI_DAILY_LIMIT_PER_IP` | `60` (opcional) |
   | `AI_DAILY_LIMIT_GLOBAL` | `1000` (opcional, teto do serviço inteiro por dia) |
5. **Settings → Networking → Generate Domain**. Você recebe algo como `https://case-agibank-production.up.railway.app`.
6. Teste `https://SEU-DOMINIO/health` → `{"status":"UP",...}`.
7. No app, em `local.properties`: `backendUrl=https://SEU-DOMINIO/`.

No primeiro start o Flyway cria a tabela `reviews` (e registra a versão em `flyway_schema_history`).
O Hibernate roda com `ddl-auto: validate`: ele só confere se as entidades batem com o banco, quem muda o schema é sempre o Flyway.

A `DATABASE_URL` do Railway vem como `postgresql://user:senha@host:porta/banco`. O `Application.kt`
converte para `jdbc:postgresql://host:porta/banco` com usuário e senha separados, que é o que o JDBC espera.

### Teto de gasto (o repo e a URL são públicos)

Qualquer pessoa pode chamar a API. A chave nunca sai do servidor, e o gasto fica limitado em camadas:

1. **No Console da Anthropic** (a proteção definitiva): em [platform.claude.com](https://platform.claude.com) → **Settings → Limits**,
   defina um **limite de gasto mensal** baixo (ex.: US$ 5). Se alguém abusar, a API para de responder e o app só mostra que a IA está indisponível.
   Use uma chave só para este projeto, para poder revogar sem afetar mais nada.
2. **Limites do backend** por dia: 20 perguntas por aparelho, 60 por IP e 1000 no total do serviço.
   O device id pode ser forjado por quem ler o código; o limite por IP e o teto global seguram isso.
3. **Cache de 24h** por série e idioma: a mesma pergunta não é paga de novo, e resposta em cache não gasta o limite.
4. **Entrada e saída pequenas**: nome até 200 caracteres, sinopse até 3000, até 10 gêneros de até 40 caracteres;
   `max_tokens` baixo (800 no insight, 1200 nas sugestões) e `effort: low`.

Conta de padeiro com o Haiku 5.5 (US$ 0,10 por milhão de tokens de entrada e US$ 0,50 de saída):
cada pergunta usa algo como 500 tokens de entrada e até 800 de saída, menos de US$ 0,0005.
O teto global de 1000 por dia dá no máximo uns US$ 0,50 por dia.

## Contrato da API

- JSON em **snake_case**.
- Toda chamada (menos `/health`) exige o header **`X-Device-Id`**: o UUID que o app gera na primeira abertura.
  Aceita letras, números e hífen, de 8 a 64 caracteres. Sem ele: **400**.
- Erros vêm como `{"detail": "mensagem"}`.

| Código | Quando |
|---|---|
| 200 | ok |
| 204 | review apagada |
| 400 | `X-Device-Id` ausente ou inválido |
| 422 | corpo inválido (nota fora de 1..5, idioma diferente de `pt`/`en`, texto grande demais...) |
| 429 | limite atingido (IA: por dia, por aparelho, IP ou total; reviews: 10 por minuto). O app mostra "limite atingido". |
| 503 | IA indisponível (sem chave, erro ou recusa da Anthropic). O app avisa e segue normal. |

### `POST /ai/insight`: "Vale a pena assistir?"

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
  "text": "É para quem curte drama intenso e personagens que mudam aos poucos; a atuação de Bryan Cranston segura cada episódio.",
  "verdict": "yes",
  "cached": false
}
```

- `verdict`: `"yes"` (vale sim), `"maybe"` (depende) ou `"skip"` (pode pular). O app usa para o selo.
- `cached: true` quando a mesma série no mesmo idioma já foi perguntada (por qualquer aparelho) nas últimas 24h.

### `POST /ai/similar`: séries parecidas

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

Os nomes vêm no título original para o app buscar no TVmaze (`/search/shows?q=<nome>`). Conta no mesmo limite diário.

### `GET /shows/{show_id}/reviews`: média e lista

`show_id` é o id da série no TVmaze. Query opcional `limit` (1 a 200, padrão 50).

```json
{
  "average": 4.5,
  "count": 2,
  "reviews": [
    { "rating": 4, "text": null, "created_at": "2026-11-26T01:23:06.166254Z", "mine": true },
    { "rating": 5, "text": "Muito boa", "created_at": "2026-11-26T01:23:06.077090Z", "mine": false }
  ]
}
```

- Sem reviews: `{"average": null, "count": 0, "reviews": []}`.
- `average` com até 2 casas; `count` é o total da série; a lista vem da mais recente para a mais antiga.
- `mine: true` marca a review deste `X-Device-Id`; ela sempre aparece, mesmo fora do `limit`.
- `created_at` é ISO 8601 em UTC (`Instant.parse` lê direto).

### `POST /shows/{show_id}/reviews`: criar ou editar a minha

Upsert: se este aparelho já avaliou a série, atualiza; senão, cria.

```json
{ "rating": 5, "text": "Melhor série que já vi" }
```

- `rating`: inteiro de 1 a 5 (obrigatório). `text`: opcional, até 1000 caracteres; em branco vira `null`.
- Response 200: o **mesmo formato do GET**, já atualizado.

### `DELETE /shows/{show_id}/reviews/me`: apagar a minha

204 sem corpo (também 204 se não havia review).

### `GET /health`

`{"status":"UP"}` (Spring Actuator). Usado pelo healthcheck do Railway.

## Decisões e limites conhecidos

- **Sem login**: o aparelho é um UUID anônimo. Reinstalar o app gera outro UUID. Troca consciente por simplicidade.
- **Respostas da IA em JSON com schema** (*structured outputs*): o insight volta `{verdict, text}` e as sugestões `{suggestions: [...]}`, sempre no formato certo.
- **IP real**: atrás do proxy do Railway, vem do header `X-Real-IP` (ou do último item de `X-Forwarded-For`).
- **Cache e limites em memória**: valem para 1 instância e zeram quando o serviço reinicia. Com mais instâncias, o próximo passo é Redis ou uma tabela no Postgres.
- **Testes sem Docker**: H2 no modo Postgres cobre o que usamos. A migração também foi rodada num Postgres 16 de verdade.
  Um próximo passo seria Testcontainers para rodar os testes contra Postgres real no CI.
