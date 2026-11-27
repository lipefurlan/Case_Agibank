# Séries · Case Android Agibank

App Android em Kotlin + Jetpack Compose que lista as séries da busca
[`api.tvmaze.com/search/shows?q=postman`](https://api.tvmaze.com/search/shows?q=postman)
e mostra o detalhe de cada uma.

| | |
|---|---|
| Linguagem | Kotlin 2.1 · JVM 17 |
| UI | Jetpack Compose (Material 3 só em bottom sheet e campo de texto) dentro de Fragments |
| Arquitetura | MVVM + camadas Clean (presentation / domain / data) |
| Assíncrono | Coroutines + StateFlow |
| Rede | Retrofit + OkHttp + kotlinx.serialization |
| DI | Koin |
| Android | minSdk 24 (Android 7.0) · targetSdk 35 |
| Testes | JUnit 4, MockK, coroutines-test, MockWebServer, Robolectric (teste de UI Compose) |
| CI | GitHub Actions: testes + APK de debug a cada push e PR |

---

## Sumário
1. [Como rodar](#como-rodar)
2. [O que o app faz](#o-que-o-app-faz)
3. [Arquitetura](#arquitetura)
4. [Bibliotecas e por que cada uma](#bibliotecas-e-por-que-cada-uma)
5. [Testes](#testes)
6. [Organização do Git](#organização-do-git)
7. [Kanban](#kanban)
8. [Extras opcionais](#extras-opcionais)

---

## Como rodar

### Opção 1: Android Studio (emulador ou celular por USB)
1. Clone o repositório e abra a pasta raiz no Android Studio (Ladybug ou mais novo). O Studio baixa o Gradle e as dependências sozinho.
2. **Emulador:** escolha um dispositivo em *Device Manager* e clique em ▶ *Run 'app'*.
3. **Celular por USB:**
   1. No celular: *Configurações > Sobre o telefone*, toque 7 vezes em *Número da versão* para liberar as *Opções do desenvolvedor*.
   2. Em *Opções do desenvolvedor*, ative *Depuração USB*.
   3. Conecte o cabo, aceite o aviso "Permitir depuração USB?" no celular.
   4. O aparelho aparece na lista de dispositivos do Studio. Clique em ▶ *Run 'app'*.

Funciona a partir do Android 7.0 (API 24).

### Opção 2: APK pronto do CI (sem Android Studio)
1. No GitHub, abra a aba **Actions** e entre na execução mais recente da branch `main` com ✅.
2. Em **Artifacts**, baixe `series-debug-apk` (vem em .zip; dentro está o `app-debug.apk`).
3. Passe o APK para o celular e abra. O Android pede para permitir "instalar apps desconhecidos" para o app de arquivos: permita e instale.

### Linha de comando
```bash
./gradlew testDebugUnitTest   # todos os testes (inclusive o de UI, via Robolectric)
./gradlew assembleDebug       # gera app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug        # instala no aparelho/emulador conectado
```

O app **não precisa de configuração nenhuma** para a parte obrigatória: ele fala direto com o TVmaze.

---

## O que o app faz

### Obrigatório
- **Lista**: nome e imagem de cada série da busca `postman`, com os estados **carregando**, **erro com "Tentar novamente"**, **lista vazia** e **sucesso**. Tocar numa série abre o detalhe.
- **Detalhe**: nome, imagem (`image.medium`), **resumo em HTML renderizado** como texto (negrito e itálico preservados, sem tags), **url visível e clicável** e o botão **"Mais informações"**, que abre a página no navegador.
- **Dados faltando**: sem imagem, o pôster mostra as iniciais da série sobre um hachurado; sem resumo, aparece "Sem descrição disponível.".
- **Rotação**: o estado mora no ViewModel, então girar a tela **não refaz a requisição**.
- **Voltar**: o voltar do sistema (botão ou gesto) e o botão ← da tela voltam para a lista pelo back stack do FragmentManager.
- **Ciclo de vida**: `MainActivity` e os dois Fragments logam cada callback. No Logcat, filtre por `Lifecycle` e gire a tela para ver Activity e Fragments sendo destruídos e recriados enquanto o ViewModel sobrevive.

### Diferenciais incluídos
- **Modo escuro** que segue o sistema e **inglês** (`values-en`). No Android 13+ dá para escolher o idioma só deste app.
- **Transição do pôster**: ao abrir o detalhe, o pôster "voa" da posição na lista até o topo.
- **Acessibilidade**: alvos de toque de 48dp, `contentDescription` nos pôsteres e botões, títulos de seção marcados como heading, estados anunciados pelo leitor de tela (`liveRegion`), textos que acompanham o tamanho de fonte do sistema.
- **Elenco, episódios e séries parecidas** no detalhe, e o botão **"Assistir no streaming"**.
- **"Vale a pena assistir?" com IA e reviews anônimas**, via backend próprio (opcional, veja [Extras opcionais](#extras-opcionais)).
- Um pequeno easter egg no leque de pôsteres do topo da lista.

---

## Arquitetura

```
┌──────────────────────── presentation ────────────────────────┐
│ MainActivity (Navigator)                                     │
│   ├─ ShowListFragment ── ComposeView ── ShowListScreen       │
│   │        └─ ShowListViewModel ── StateFlow<ShowListUiState>│
│   └─ ShowDetailFragment ─ ComposeView ── ShowDetailScreen    │
│            └─ ShowDetailViewModel ─ StateFlow<ShowDetailUi…> │
└───────────────────────────────┬──────────────────────────────┘
                                │ chama
┌──────────────────────── domain (Kotlin puro) ────────────────┐
│ Casos de uso: SearchShows, GetShow, GetShowExtras,           │
│               GetSimilarShows, GetFavoriteShows              │
│ Modelos: Show, ShowExtras, Review, Insight                   │
│ Contratos: ShowRepository, InsightRepository, ReviewRepo…    │
└───────────────────────────────┬──────────────────────────────┘
                                │ implementa
┌──────────────────────── data ────────────────────────────────┐
│ ShowRepositoryImpl (cache em memória) ── TvMazeApi (Retrofit)│
│ DTOs + mappers (DTO → modelo de domínio)                     │
│ backend/: BackendApi, DeviceIdProvider (opcional)            │
└──────────────────────────────────────────────────────────────┘
        di/AppModule.kt (Koin) liga tudo
```

**Por que assim**
- **MVVM**: a tela (Composable) só desenha o estado que recebe e devolve eventos (`onRetry`, `onOpenShow`). Toda decisão fica no ViewModel, que é testável sem Android.
- **Estado como `sealed interface`**: `Loading`, `Success`, `Empty`, `Error`. O `when` do Kotlin obriga a tela a tratar todos os casos, então não existe "esqueci o estado de erro".
- **Camada domain sem Android**: modelos e casos de uso não conhecem Retrofit nem JSON. Se a API mudar, só DTO e mapper mudam.
- **Casos de uso**: uma classe por ação. A maioria só repassa ao repositório, mas é onde a regra de negócio cresce sem inchar o ViewModel (ex.: `GetSimilarShowsUseCase` ordena por gêneros em comum).
- **Cache no repositório**: a lista já traz todos os dados de cada série. O detalhe recebe só o `showId` nos `arguments` e o repositório devolve a série da memória, sem segunda chamada. Se o Android matar o processo, o detalhe busca `shows/{id}` na API.
- **Fragments + Compose**: cada Fragment cria uma `ComposeView`. A `MainActivity` é a única que conhece os dois e faz a transação (`replace` + `addToBackStack`), através da interface `Navigator`.
- **Erros**: `util/ErrorMapping.kt` traduz exceções técnicas (`IOException`, `HttpException`) em `ErrorKind` (rede, servidor, desconhecido), e a tela escolhe a mensagem.

### Pastas
```
app/src/main/java/com/felipe/tvshows/
├─ MainActivity.kt, TvShowsApp.kt   Activity única e Application (inicia o Koin)
├─ di/                              módulos do Koin
├─ domain/  model/ repository/ usecase/
├─ data/    remote/ (Retrofit + DTOs) mapper/ repository/ backend/
├─ presentation/
│   ├─ list/ detail/                Fragment + Screen + ViewModel + UiState de cada tela
│   ├─ components/                  pôster, botões, estados, animações reutilizáveis
│   ├─ theme/                       cores (claro/escuro) e tipografia
│   └─ common/                      Navigator, LifecycleLogger
└─ util/                            HtmlSummary (parser do resumo), ErrorMapping
```

---

## Bibliotecas e por que cada uma

| Biblioteca | Para quê | Por que esta |
|---|---|---|
| **Jetpack Compose** (BOM 2025.02) | UI declarativa | Pedido no case. Menos código que XML e o estado da tela vira uma função do estado do ViewModel. |
| **Fragment KTX** | Hospedar as duas telas | Pedido no case (Activity + Fragments). O `FragmentManager` dá o back stack e a restauração na rotação. |
| **Lifecycle ViewModel + runtime-compose** | ViewModel e `collectAsStateWithLifecycle` | ViewModel sobrevive à rotação; a coleta para quando o app vai para segundo plano (não gasta rede/bateria à toa). |
| **Kotlin Coroutines** | Chamadas assíncronas | Pedido no case. `suspend` deixa o código assíncrono com cara de síncrono; `viewModelScope` cancela tudo quando a tela fecha. |
| **StateFlow** (parte das coroutines) | Estado observável | Sempre tem um valor atual (ideal para estado de tela) e é testável lendo `.value`. |
| **Retrofit 2.11** | Cliente HTTP declarativo | Pedido no case. Interface + anotações, a implementação é gerada. |
| **OkHttp 4.12 + logging-interceptor** | Transporte HTTP | Base do Retrofit. Timeouts configuráveis e log das chamadas só no build de debug. |
| **kotlinx.serialization** | JSON → DTO | Feito para Kotlin: respeita nulos e valores padrão, sem reflexão. Com `ignoreUnknownKeys` lemos só os campos que usamos. |
| **Koin 4** | Injeção de dependência | Sem geração de código nem anotações: um módulo em Kotlin descreve como criar cada objeto. Mais simples de ler e configurar que Dagger/Hilt para um app deste tamanho. |
| **Coil 2.7** | Carregar imagens | Nativo para Compose (`AsyncImage`), com cache em memória e disco. Leve e escrito em Kotlin/coroutines. |
| **DataStore Preferences** | Guardar o id anônimo do aparelho (extra) | Substituto moderno do SharedPreferences, assíncrono e seguro para coroutines. |
| **Material 3** | Bottom sheet e campo de texto | Usado só onde reimplementar seria arriscado (gestos e teclado). O resto é desenhado com Compose foundation para seguir o protótipo. |
| **JUnit 4** | Testes | Padrão do Android. |
| **MockK** | Mocks | Pedido no case. Entende `suspend` (`coEvery`/`coVerify`) e classes finais do Kotlin. |
| **kotlinx-coroutines-test** | Testar coroutines | Pedido no case. `runTest` e o `MainDispatcherRule` trocam o `Dispatchers.Main` por um de teste. |
| **MockWebServer** | Servidor HTTP falso | Testa Retrofit + JSON de verdade sem depender da internet. |
| **Robolectric + compose-ui-test** | Teste de UI na JVM | Desenha a tela Compose e clica nela sem emulador, então roda no CI comum. |

Fontes: Bricolage Grotesque, Instrument Sans e JetBrains Mono (licença SIL OFL, em `docs/fonts-OFL.txt`).

---

## Testes

### Unitários (rodam no CI a cada push)
`./gradlew testDebugUnitTest`

| Arquivo | O que garante |
|---|---|
| `ShowListViewModelTest` | sucesso, lista vazia, erro de rede, erro de servidor, **Tentar novamente**, ler o estado de novo não refaz a chamada (rotação), favoritas falhando não afetam a lista |
| `ShowDetailViewModelTest` | carrega a série, summary nulo, erro e retry, elenco/episódios, parecidas, IA (veredito, limite, indisponível) e reviews |
| `ShowRepositoryImplTest` | Retrofit + JSON real no MockWebServer: url chamada, parse, cache do detalhe, embed de elenco, erro 500 |
| `ShowMapperTest` | imagem e summary nulos, http → https, elenco, opções de streaming |
| `HtmlSummaryTest` | tags removidas, negrito, parágrafos, entidades HTML, nulo |
| `GetSimilarShowsUseCaseTest` | regra das séries parecidas |
| `BackendRepositoriesTest` | corpo enviado à IA, veredito, 429 e 503, leitura das reviews |
| `ShowListScreenTest` | **teste de UI**: estado de erro mostra a mensagem e o clique em "Tentar novamente" chama o retry |

O relatório HTML fica em `app/build/reports/tests/testDebugUnitTest/` e também como artefato `test-report` em cada execução do Actions.

### Manuais (Gherkin)
Os cenários também estão em [`docs/testes-manuais.feature`](docs/testes-manuais.feature).

**Teste manual 1: erro de conexão e "Tentar novamente"**
```gherkin
Funcionalidade: Lista de séries sem internet
  Cenário: Recuperar a lista depois de uma falha de rede
    Dado que o celular está em modo avião
    Quando eu abro o app
    Então vejo o aviso "Sem conexão" e a mensagem "Não foi possível carregar as séries"
    E vejo o botão "Tentar novamente"
    Quando eu desligo o modo avião
    E toco em "Tentar novamente"
    Então vejo o carregamento e depois a lista com as séries da busca "postman"
```
| | |
|---|---|
| **Resultado esperado** | Mensagem de erro com o botão; depois de tocar, a lista aparece sem precisar reabrir o app. |
| **Resultado observado** | _(preencher após executar no aparelho)_ |

**Teste manual 2: detalhe, rotação e voltar**
```gherkin
Funcionalidade: Detalhe da série
  Cenário: Abrir o detalhe, girar a tela e voltar
    Dado que a lista de séries foi carregada
    Quando eu toco em "Postman Pat"
    Então vejo o nome, a imagem, a sinopse sem tags HTML e a url da série
    Quando eu giro o celular para paisagem
    Então o detalhe continua na tela sem novo carregamento
    Quando eu toco em "Mais informações"
    Então a página da série no TVmaze abre no navegador
    Quando eu volto para o app e uso o voltar do sistema
    Então retorno para a lista de séries
```
| | |
|---|---|
| **Resultado esperado** | Detalhe completo; a rotação não mostra carregamento (o Logcat não registra nova chamada); o navegador abre a url; o voltar retorna à lista. |
| **Resultado observado** | _(preencher após executar no aparelho)_ |

---

## Organização do Git

- **`main` só recebe código por Pull Request.** Nada é enviado direto para ela.
- **Uma branch por funcionalidade**, com prefixo do tipo: `chore/`, `feat/`, `test/`, `docs/`.
- **Commits pequenos** no padrão [Conventional Commits](https://www.conventionalcommits.org/) em português: `feat: adiciona ShowListViewModel com StateFlow`, `test: cobre erro HTTP…`, `fix: …`.
- **Cada PR tem descrição** (o que muda, testes, como validar) e só entra com o **CI verde**.
- **Merge sem squash** (merge commit): o histórico mostra cada passo de cada branch, e o merge marca onde a funcionalidade entrou.

Ordem em que o app foi construído:

| # | Branch | Conteúdo |
|---|---|---|
| 1 | `chore/setup` | projeto, Gradle, Koin vazio, CI |
| 2 | `feat/network` | Retrofit, DTOs, mapper, repositório, casos de uso |
| 3 | `feat/show-list` | tema, componentes, lista com os 4 estados |
| 4 | `feat/show-detail` | detalhe, HTML do resumo, navegação e back stack |
| 5 | `feat/theme` | modo escuro e inglês |
| 6 | `test/unit` | testes de ViewModel, repositório e teste de UI |
| 7 | `feat/cast-episodes` | elenco, episódios, parecidas (extra) |
| 8 | `feat/streaming` | botão "Assistir no streaming" (extra) |
| 9 | `feat/ai-reviews` | IA e reviews via backend (extra) |
| 10 | `docs/readme` | este README |

A pasta `backend/` (API de IA e reviews) é desenvolvida numa branch própria e não afeta o build do app (o CI do Android ignora mudanças nela).

---

## Kanban

O planejamento foi feito em um quadro com etapas grandes, cada uma com passos e um critério de "pronto quando".

| Etapa | Pronto quando | Status |
|---|---|---|
| Planejamento e estudo | escopo obrigatório separado dos diferenciais | ✅ |
| Protótipo visual e arquitetura | visual e camadas definidos antes do código | ✅ |
| Projeto e repositório | projeto compila com as bibliotecas do case | ✅ |
| Camada de dados (TVmaze) | repositório devolve `List<Show>` | ✅ |
| Injeção de dependência (Koin) | nenhuma classe cria as próprias dependências | ✅ |
| ViewModels e estados | girar a tela não refaz a chamada | ✅ |
| Activity, Fragments e navegação | lista → detalhe → voltar, girando no meio | ✅ |
| Tela de lista | os 4 estados aparecem certos | ✅ |
| Tela de detalhe | qualquer série abre, mesmo com dados faltando | ✅ |
| Multi-idioma PT/EN | nenhum texto fixo no código | ✅ |
| Acessibilidade e acabamento | alvos de 48dp, descrições, modo escuro | ✅ |
| Teste unitário e CI | testes rodando a cada push | ✅ |
| Elenco e episódios (extra) | elenco com foto e contagem de episódios | ✅ |
| Assistir no streaming (extra) | abre o app ou o navegador | ✅ |
| IA e reviews (extra) | funciona com o backend e some sem ele | ✅ |
| Testes manuais e README | README explica rodar, arquitetura e testes | ✅ |
| Revisão final e entrega | teste do zero em outra máquina | ⏳ |
| Crashlytics (opcional) | ver abaixo | 📝 documentado |
| Quiz "Que série é essa?" (bônus) | só se sobrar tempo | ⏸️ |

---

## Extras opcionais

### IA "Vale a pena assistir?" e reviews anônimas
O detalhe pode mostrar uma opinião curta gerada pelo Claude e reviews (nota + texto) de quem usa o app. Para isso existe um backend próprio na pasta `backend/`, que guarda a chave da API da Anthropic no servidor (a chave **nunca** fica no APK).

- **Sem login**: na primeira abertura o app gera um UUID, salva no DataStore e o envia no header `X-Device-Id`. É a identidade anônima do aparelho.
- **Desligado por padrão**: sem URL de backend, as seções de IA e reviews simplesmente não aparecem e o resto do app funciona igual.
- **Para ligar**, adicione no `local.properties` (arquivo que não vai para o Git) e rode de novo:
  ```properties
  # backend publicado
  backendUrl=https://seu-backend.up.railway.app/
  # ou o backend rodando no seu PC, visto de dentro do emulador
  backendUrl=http://10.0.2.2:8080/
  ```
  O `network_security_config.xml` libera http **apenas** para `10.0.2.2` e `localhost`; todo o resto exige https.
- Se o backend cair, só esses dois blocos mostram erro. Lista e detalhe continuam.

### Assistir no streaming
O TVmaze não tem lista de provedores; o app usa o `webChannel` (ex.: Netflix), a emissora (`network`) e, sem eles, o site oficial. Com uma opção o botão abre direto; com duas ou mais, abre uma folha para escolher. No Android 11+ o app tenta abrir o **app** do serviço (`FLAG_ACTIVITY_REQUIRE_NON_BROWSER`) e, se não houver, abre o navegador. O bloco `<queries>` do manifest é o que permite essa verificação.

### Crashlytics (preparado, não ativado)
Não está ligado para não exigir um projeto Firebase de quem for rodar o case. Para ativar:
1. Criar o projeto no Firebase e baixar o `google-services.json` para `app/`.
2. Adicionar os plugins `com.google.gms.google-services` e `com.google.firebase.crashlytics` e a dependência `firebase-crashlytics` (via `firebase-bom`).
3. Opcional: registrar exceções não fatais no `ErrorMapping` com `Firebase.crashlytics.recordException(e)`.

Sem esses passos o build não muda e não quebra.
