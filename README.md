# Séries · Case Android Agibank

App Android em Kotlin + Jetpack Compose que lista as séries da busca
[`api.tvmaze.com/search/shows?q=postman`](https://api.tvmaze.com/search/shows?q=postman)
e mostra o detalhe de cada uma. Case técnico de Felipe Furlan para a vaga de Desenvolvedor Android Júnior.

<a href="docs/video/arquitetura.mp4"><img src="docs/video/capa.jpg" width="720" alt="Vídeo da arquitetura: clique para assistir"></a>

**Sobre mim.** Sou Felipe Furlan, engenheiro de computação. Meu dia a dia é com APIs REST, Java no backend e Angular no front, e este case foi meu mergulho no Android moderno. As 5 séries do carrossel no topo da lista (Silo, Severance, Ted Lasso, Nocturne e Dark) são as minhas favoritas: um jeito de deixar um pouco de mim no app.

| Pasta | O que é |
| --- | --- |
| `app/` | O aplicativo. Fala **direto com o TVmaze** para tudo que o case pede. Funciona sozinho, sem servidor nosso. |
| `backend/` | Extra opcional: API em Spring Boot + Kotlin no Railway que guarda a chave da IA (Claude) e as reviews anônimas no Postgres. Veja [backend/README.md](backend/README.md). |
| `docs/` | Vídeo da arquitetura (`video/`), diagrama (`arquitetura.png`), prints das telas e dos estados (`telas/`, `estados/`), prints dos testes manuais no Galaxy S8 (`testes/`), testes manuais em Gherkin e licença das fontes. |

O app foi desenhado em volta de uma ideia: **cada decisão precisa ter um motivo que eu consiga explicar**.

| Decisão | Por quê | Onde está |
| --- | --- | --- |
| Três camadas: presentation, domain, data | Cada camada só conhece a de baixo. Se o TVmaze mudar o JSON, só DTO e mapper mudam; tela e regra de negócio ficam iguais | `presentation/`, `domain/`, `data/` |
| MVVM com `StateFlow` | A tela só desenha o estado; toda decisão fica no ViewModel, que é testável sem Android | `*ViewModel.kt` |
| Estado como `sealed interface` (Loading, Success, Empty, Error) | O `when` do Kotlin obriga a tela a tratar os 4 casos. Não existe "esqueci o estado de erro" | `*UiState.kt` |
| ViewModel guarda o estado | Ele sobrevive à rotação, então girar a tela **não refaz a requisição** | `ShowListViewModel` |
| 1 Activity + 2 Fragments, cada um com uma `ComposeView` | O case pede Fragments. O `FragmentManager` dá o back stack (botão voltar) e a restauração de graça | `MainActivity`, `*Fragment.kt` |
| Detalhe recebe só o `showId` | O repositório já tem a série em memória desde a lista: o detalhe abre na hora, sem segunda chamada | `ShowRepositoryImpl` |
| Koin para injeção de dependência | Um módulo em Kotlin diz como criar cada objeto. Sem anotações e sem geração de código: mais simples que Dagger/Hilt num app deste tamanho | `di/AppModule.kt` |
| Chave da IA só no servidor | Tudo que está no APK pode ser extraído. Por isso a IA passa por um backend nosso | `backend/` |
| Tudo em português | O app é para o público do Agibank. Nenhum texto fica fixo no código: todos vêm do `strings.xml`, e a IA responde sempre em pt-BR. "Mais informações" tem exatamente o nome que o case pede | `res/values/strings.xml` |

---

## Sumário
1. [Como rodar](#como-rodar)
2. [O que o app faz](#o-que-o-app-faz) (com as [telas](#telas))
3. [Arquitetura, camada por camada](#arquitetura-camada-por-camada)
4. [Os 4 estados da lista](#os-4-estados-da-lista)
5. [Ponte com o que eu já conhecia](#ponte-com-o-que-eu-já-conhecia)
6. [De onde vem o "Assistir no Disney+"](#de-onde-vem-o-assistir-no-disney)
7. [Bibliotecas e por que cada uma](#bibliotecas-e-por-que-cada-uma)
8. [Testes](#testes)
9. [Organização do Git](#organização-do-git)
10. [Kanban](#kanban)
11. [Extras: IA e reviews](#extras-ia-e-reviews)
12. [Escolhas que vale conhecer](#escolhas-que-vale-conhecer)

---

## Como rodar

### Opção 1: Android Studio (emulador ou celular por USB)
1. Clone o repositório e abra a pasta raiz no Android Studio (Ladybug ou mais novo). O Studio baixa o Gradle e as dependências sozinho.
2. **Emulador:** escolha um dispositivo em *Device Manager* e clique em ▶ *Run 'app'*.
3. **Celular por USB:**
   1. No celular: *Configurações > Sobre o telefone*, toque 7 vezes em *Número da versão* para liberar as *Opções do desenvolvedor*.
   2. Em *Opções do desenvolvedor*, ative *Depuração USB*.
   3. Conecte o cabo e aceite o aviso "Permitir depuração USB?".
   4. O aparelho aparece na lista do Studio. Clique em ▶ *Run 'app'*.

Funciona a partir do Android 7.0 (API 24).

### Opção 2: APK pronto do CI (sem Android Studio)
1. No GitHub, abra a aba **Actions** e entre na execução mais recente da `main` com ✅.
2. Em **Artifacts**, baixe `series-debug-apk` (vem em .zip; dentro está o `app-debug.apk`).
3. Passe o APK para o celular e abra. Permita "instalar apps desconhecidos" e instale.

### Linha de comando
```bash
./gradlew testDebugUnitTest   # roda os testes unitários
./gradlew assembleDebug       # gera app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug        # instala no aparelho/emulador conectado
```

**Não precisa configurar nada.** Tudo que o case pede (lista, detalhe, "Mais informações", estados de carregando, erro e vazio) fala **direto com o TVmaze** e funciona sem nenhum servidor nosso.

> **O backend é opcional.** Ele só atende os extras de IA ("Vale a pena assistir?") e reviews. Por padrão o app aponta para o backend publicado (`https://caseagibank-production.up.railway.app/`); se ele estiver fora do ar, só esses dois blocos mostram erro e o resto do app segue igual. Para desligar ou trocar, veja [Extras](#extras-ia-e-reviews).

---

## O que o app faz

### Obrigatório
- **Lista**: nome e imagem de cada série da busca `postman`, com os estados **carregando**, **erro com "Tentar novamente"**, **lista vazia** e **sucesso**. Tocar numa série abre o detalhe.
- **Detalhe**: nome, imagem (`image.medium`), **resumo em HTML renderizado** como texto (negrito e itálico preservados, sem tags), **url visível e clicável** e o botão **"Mais informações"**, que abre a página no navegador.
- **Dados faltando**: sem imagem, o pôster mostra as iniciais da série; sem resumo, aparece "Sem descrição disponível.".
- **Rotação**: girar a tela não refaz a requisição.
- **Voltar**: o voltar do sistema (botão ou gesto) e o ← da tela voltam para a lista pelo back stack.
- **Ciclo de vida**: `MainActivity` e os dois Fragments logam cada callback. No Logcat, filtre por `Lifecycle` e gire a tela: Activity e Fragments são destruídos e recriados, o ViewModel sobrevive.

### Diferenciais
- **Busca pelo nome**, **Top 10 da semana** e **recomendados para a sua busca** na lista.
- **Elenco, episódios e "Parecidas com esta"** no detalhe.
- **"Assistir em Disney+"** (ou Netflix, BBC...): abre o app do serviço se estiver instalado. Veja [de onde vem](#de-onde-vem-o-assistir-no-disney).
- **"Vale a pena assistir?" com IA** e **reviews anônimas**, via backend próprio.
- **Modo escuro** que segue o sistema e **acessibilidade** (alvos de 48dp, descrições para leitor de tela, títulos marcados como heading, fonte que acompanha o sistema).
- Transição do pôster da lista até o detalhe, e um pequeno easter egg no carrossel do topo.

### Telas

Prints do APK rodando, nos temas claro e escuro (o tema segue o do sistema).

<table>
  <tr>
    <th></th>
    <th>Claro</th>
    <th>Escuro</th>
  </tr>
  <tr>
    <td><b>Lista</b><br>Favoritas, Top 10 da semana e resultados da busca</td>
    <td><img src="docs/telas/lista-claro.jpg" width="260" alt="Lista no tema claro"></td>
    <td><img src="docs/telas/lista-escuro.jpg" width="260" alt="Lista no tema escuro"></td>
  </tr>
  <tr>
    <td><b>Detalhe</b><br>Botão "Assistir no Apple TV" e a opinião da IA</td>
    <td><img src="docs/telas/detalhe-claro.jpg" width="260" alt="Detalhe no tema claro"></td>
    <td><img src="docs/telas/detalhe-escuro.jpg" width="260" alt="Detalhe no tema escuro"></td>
  </tr>
  <tr>
    <td><b>Mais abaixo no detalhe</b><br>Elenco, episódios e "Parecidas com esta"</td>
    <td><img src="docs/telas/elenco-parecidas-claro.jpg" width="260" alt="Elenco e parecidas no tema claro"></td>
    <td><img src="docs/telas/elenco-parecidas-escuro.jpg" width="260" alt="Elenco e parecidas no tema escuro"></td>
  </tr>
</table>

Os estados de carregando, erro e vazio estão em [Os 4 estados da lista](#os-4-estados-da-lista).

---

## Arquitetura, camada por camada

<img src="docs/arquitetura.png" width="900" alt="Diagrama das camadas presentation, domain e data, com o Koin ligando tudo">

<details><summary>Versão em texto do diagrama</summary>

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
│   GetSimilarShows, RecommendShows, GetAiringThisWeek, ...    │
│ Modelos: Show, ShowExtras, Review, Insight                   │
│ Contratos: ShowRepository, InsightRepository, ReviewRepo…    │
└───────────────────────────────┬──────────────────────────────┘
                                │ implementa
┌──────────────────────── data ────────────────────────────────┐
│ ShowRepositoryImpl (cache em memória) ── TvMazeApi (Retrofit)│
│ DTOs + mappers (DTO → modelo de domínio)                     │
│ backend/: BackendApi, DeviceIdProvider                       │
└──────────────────────────────────────────────────────────────┘
        di/AppModule.kt (Koin) liga tudo
```

</details>

O caminho de um toque, do começo ao fim:

1. O `ShowListFragment` cria uma `ComposeView` com a `ShowListScreen`.
2. A tela pede o estado ao `ShowListViewModel` com `collectAsStateWithLifecycle` (a coleta para sozinha quando o app vai para segundo plano).
3. O ViewModel, dentro do `viewModelScope`, chama o caso de uso `SearchShowsUseCase("postman")`.
4. O caso de uso chama o `ShowRepository` (uma **interface**, do domínio).
5. O `ShowRepositoryImpl` (da camada data) chama o `TvMazeApi` (Retrofit), recebe os DTOs, converte para `Show` com o mapper e guarda no cache.
6. O ViewModel publica `Success(lista)` no `StateFlow`. O Compose redesenha a tela.
7. Erros técnicos (`IOException`, `HttpException`) viram um `ErrorKind` (rede, limite de chamadas do TVmaze com HTTP 429, servidor, desconhecido) em `util/ErrorMapping.kt`, e a tela escolhe a mensagem.

**Por que uma interface para o repositório?** O domínio diz *o que* precisa ("me dê as séries"), a camada data diz *como* (Retrofit, cache). Nos testes o ViewModel recebe um repositório falso (MockK) e não depende de internet.

**Por que casos de uso, se a maioria só repassa?** É o lugar certo para a regra de negócio crescer sem inchar o ViewModel. Exemplos reais: `GetSimilarShowsUseCase` (mesmo idioma, gêneros em comum, bônus para o mesmo canal) e `RecommendShowsUseCase` (pesos por gênero da busca).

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

## Os 4 estados da lista

A tela de lista nunca "adivinha" o que mostrar: ela recebe um `ShowListUiState` do ViewModel e desenha exatamente aquele caso.

```kotlin
sealed interface ShowListUiState {
    data object Loading : ShowListUiState                          // carregando
    data class Success(val shows: List<Show>) : ShowListUiState    // deu certo, com séries
    data object Empty : ShowListUiState                            // deu certo, mas sem séries
    data class Error(val kind: ErrorKind) : ShowListUiState        // falhou (rede, servidor...)
}
```

Quem decide o estado é o `ShowListViewModel.fetch()`: começa em `Loading`, chama a busca e termina em `Success`, `Empty` ou `Error`. Clique em cada estado para ver a tela:

<details>
<summary><b>⏳ Loading</b>: ao abrir o app ou ao tocar em "Tentar novamente"</summary>

<img src="docs/estados/loading.png" width="280" alt="Lista no estado carregando">

Aparece enquanto a chamada ao TVmaze não volta. É o valor inicial do `StateFlow`, então a tela nunca começa vazia.
</details>

<details>
<summary><b>✅ Success</b>: a busca voltou com séries</summary>

<img src="docs/estados/success.png" width="280" alt="Lista com as séries da busca postman">

`Success(shows)` carrega a lista. A tela mostra os pôsteres; tocar num deles abre o detalhe.
</details>

<details>
<summary><b>📭 Empty</b>: a busca deu certo, mas não achou nada</summary>

<img src="docs/estados/empty.png" width="280" alt="Lista vazia">

Separado de `Success` de propósito: uma lista vazia precisa de uma mensagem ("Nenhuma série encontrada"), não de uma tela em branco. Dá para ver buscando um nome que não existe.
</details>

<details>
<summary><b>⚠️ Error</b>: sem internet ou servidor fora do ar</summary>

<img src="docs/estados/error.png" width="280" alt="Lista com erro de conexão e botão Tentar novamente">

`Error(kind)` diz o tipo do problema (`ErrorKind`: rede, limite de chamadas (HTTP 429), servidor ou desconhecido), e a função `ErrorStateMessage`, usada pela lista e pelo detalhe, escolhe a mensagem. O botão "Tentar novamente" chama `retry()`, que volta para `Loading`. Dá para ver com o celular em modo avião (é o teste manual 1).
</details>

Como é uma `sealed interface`, o `when` da tela é obrigado a tratar os 4 casos: esquecer o `Error` vira erro de compilação. O `ShowListViewModelTest` cobre os caminhos até `Success`, `Empty` e `Error`.

---

## Ponte com o que eu já conhecia

Meu repertório vem de REST com Java no backend e Angular no front. A maior parte dos conceitos tem um equivalente direto:

| No app (Android) | Equivalente que eu já usava | O que muda |
| --- | --- | --- |
| Composable (`ShowListScreen`) | Componente Angular | É uma função, não uma classe; redesenha quando o estado muda |
| `StateFlow` | `BehaviorSubject` do RxJS | Sempre tem um valor atual; a tela "assina" e redesenha |
| ViewModel | Service com o estado da tela | Sobrevive à rotação; é destruído quando a tela sai de vez |
| Retrofit (`TvMazeApi`) | Feign / `HttpClient` do Angular | Interface + anotações (`@GET`); a implementação é gerada |
| DTO + mapper | DTO + conversão para entidade no Spring | Mesmo papel: o formato da API não vaza para o resto |
| Koin (`AppModule`) | Injeção do Spring (`@Autowired`, `@Bean`) | Sem anotações: um módulo Kotlin declara `single { }` e `viewModel { }` |
| `suspend` + coroutines | `async/await` | `viewModelScope` cancela tudo quando a tela fecha |
| `sealed interface` de estado | `type` union no TypeScript | O compilador exige tratar todos os casos |
| Fragment + back stack | Rotas do Angular Router | O `FragmentManager` guarda o histórico do voltar |
| MockK | Mockito | Entende `suspend` e classes finais do Kotlin |

---

## De onde vem o "Assistir no Disney+"

O TVmaze **não tem uma lista de provedores de streaming**. O que ele informa, para cada série, é onde ela passa:

```json
{
  "name": "Daredevil: Born Again",
  "network": null,
  "webChannel": { "name": "Disney+", "officialSite": "https://www.disneyplus.com/" },
  "officialSite": "https://www.disneyplus.com/series/daredevil-born-again/..."
}
```

- `webChannel`: o **streaming** (Netflix, Disney+, Globoplay, Apple TV+).
- `network`: o **canal de TV** (BBC One, HBO, CBS).

O app monta as opções em `ShowMapper.streamingOptions()`, nesta ordem: `webChannel`, depois `network`. Se nenhum dos dois tiver link, usa o `officialSite` da série. Links repetidos aparecem uma vez só.

No detalhe (`StreamingButton.kt`):
- **1 opção**: o botão já diz o nome, "Assistir em Disney+", e abre direto.
- **2 ou mais**: "Assistir no streaming" abre uma folha para escolher.
- **Nenhuma**: o botão não aparece, e "Mais informações" vira o botão principal.

Ao tocar, no Android 11+ o app tenta abrir o **aplicativo** do serviço (`FLAG_ACTIVITY_REQUIRE_NON_BROWSER`); se ele não estiver instalado, abre no navegador. O bloco `<queries>` do manifest é o que permite perguntar ao Android se o app existe.

**Limite honesto:** o link vai para a página do serviço, não para o episódio. O TVmaze não informa o id da série dentro da Disney+ ou da Netflix.

O mesmo campo serve à regra de "Parecidas com esta": duas séries no mesmo canal ganham pontos extras (Disney+ com Disney+).

---

## Bibliotecas e por que cada uma

| Biblioteca | Para quê | Por que esta |
|---|---|---|
| **Jetpack Compose** (BOM 2025.02) | UI declarativa | Pedido no case. Menos código que XML, e a tela vira uma função do estado. |
| **Fragment KTX** | Hospedar as duas telas | Pedido no case. O `FragmentManager` dá o back stack e a restauração na rotação. |
| **Lifecycle ViewModel + runtime-compose** | ViewModel e `collectAsStateWithLifecycle` | ViewModel sobrevive à rotação; a coleta para em segundo plano (não gasta rede nem bateria à toa). |
| **Kotlin Coroutines** | Chamadas assíncronas | Pedido no case. `suspend` deixa o assíncrono com cara de síncrono. |
| **StateFlow** | Estado observável | Sempre tem valor atual (ideal para tela) e é testável lendo `.value`. |
| **Retrofit 2.11** | Cliente HTTP | Pedido no case. Interface + anotações. |
| **OkHttp 4.12 + logging-interceptor** | Transporte HTTP | Base do Retrofit. Timeouts e log das chamadas só no build de debug. |
| **kotlinx.serialization** | JSON → DTO | Feito para Kotlin: respeita nulos e valores padrão, sem reflexão. `ignoreUnknownKeys` lê só o que usamos. |
| **Koin 4** | Injeção de dependência | Sem anotações nem geração de código. Mais simples que Dagger/Hilt para este tamanho. |
| **Coil 2.7** | Imagens | Nativo para Compose (`AsyncImage`), com cache em memória e disco. |
| **DataStore Preferences** | Guardar o id anônimo do aparelho | Substituto moderno do SharedPreferences, seguro para coroutines. |
| **Material 3** | Bottom sheet e campo de texto | Só onde reimplementar seria arriscado (gestos e teclado). O resto segue o protótipo próprio. |
| **JUnit 4 · MockK · coroutines-test** | Testes | Pedidos no case. MockK entende `suspend`; `runTest` controla o tempo das coroutines. |
| **MockWebServer** | Servidor HTTP falso | Testa Retrofit + JSON de verdade sem internet. |

Fontes: Bricolage Grotesque, Instrument Sans e JetBrains Mono (licença SIL OFL, em `docs/fonts-OFL.txt`).

---

## Testes

### Unitários (rodam no CI a cada push)
`./gradlew testDebugUnitTest`

São três arquivos, um por camada, cada um cobrindo um dos exemplos do enunciado:

| Arquivo | Camada | O que garante |
|---|---|---|
| `ShowListViewModelTest` (7 testes) | presentation | o ViewModel termina em **sucesso**, **vazio**, **erro de rede** ou **limite de chamadas (HTTP 429)**; ler o estado várias vezes não refaz a chamada (rotação); a abertura espera o Top 10 para mostrar tudo de uma vez, mas um Top 10 lento não prende a tela. Usa MockK e coroutines-test |
| `ShowMapperTest` (3 testes) | data | a **transformação dos dados da API**: os campos principais, imagem e resumo ausentes viram `null`, imagem http vira https. JUnit puro |
| `ShowRepositoryImplTest` (5 testes) | data | Retrofit + JSON de verdade num servidor falso (MockWebServer): a url chamada e o parse, o detalhe vindo do cache sem nova chamada, o erro 500 virando `HttpException`, o HTTP 429 na agenda com nova tentativa, e as favoritas embutidas sem chamada de rede |

Poucos testes de propósito: o enunciado pede pelo menos um, e cada um destes eu sei explicar linha por linha.

O relatório HTML fica em `app/build/reports/tests/testDebugUnitTest/` e como artefato `test-report` em cada execução do Actions.

### Manuais (Gherkin)
Também em [`docs/testes-manuais.feature`](docs/testes-manuais.feature).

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
| **Resultado esperado** | Mensagem de erro com o botão; depois de tocar, a lista aparece sem reabrir o app. |
| **Resultado observado** | ✅ Galaxy S8, 29/11. Em modo avião o app abriu com "Sem conexão", "Não foi possível carregar as séries" e o botão "Tentar novamente". Tocar ainda sem internet manteve o erro, sem travar. Depois de desligar o modo avião, um toque mostrou o carregamento e a lista com as séries de "postman", sem reabrir o app. |

<img src="docs/testes/teste-1-sem-internet.jpg" width="220" alt="Erro sem internet"> <img src="docs/testes/teste-1-depois-de-tentar.jpg" width="220" alt="Lista depois de tentar novamente">

**Teste manual 2: rotação e detalhe em paisagem**
```gherkin
Funcionalidade: Rotação e detalhe da série
  Cenário: Girar a lista e abrir o detalhe em paisagem
    Dado que a lista de séries foi carregada em retrato
    Quando eu giro o celular para paisagem
    Então a lista, a busca e o Top 10 continuam na tela sem novo carregamento
    Quando eu toco em uma série
    Então o detalhe abre em paisagem com o nome, a imagem, a sinopse e os botões
```
| | |
|---|---|
| **Resultado esperado** | Girar não mostra carregamento nem perde a lista (o ViewModel sobrevive à rotação); o detalhe funciona em paisagem. |
| **Resultado observado** | ✅ Galaxy S8, 29/11. Ao girar para paisagem, a lista, a busca e o Top 10 continuaram na tela sem carregamento. Tocando em "Nocturne", o detalhe abriu em paisagem com nome, imagem, sinopse e os botões "Assistir em Apple TV" e "Mais informações", e rolou normalmente. |

<img src="docs/testes/teste-2-rotacao.jpg" width="220" alt="Lista em paisagem depois de girar">

**Teste manual 3: busca sem resultados (estado vazio)**
```gherkin
Funcionalidade: Busca sem resultados
  Cenário: Buscar uma série que não existe
    Dado que a lista de séries foi carregada
    Quando eu toco em "Buscar série pelo nome"
    E digito "xyzabc123" (a busca roda enquanto digito)
    Então vejo o carregamento
    E depois vejo a tela de lista vazia com "Nenhuma série encontrada para “xyzabc123”"
    E o app não fecha nem mostra erro
```
| | |
|---|---|
| **Resultado esperado** | A busca termina sem resultados e aparece o estado **Vazio**, com o termo buscado na mensagem, em vez de erro ou tela em branco. |
| **Resultado observado** | ✅ Galaxy S8, 29/11. Busquei "xr4hvgygg" (um termo que não existe, no lugar de "xyzabc123"). A busca roda enquanto digito, e apareceu "Lista vazia" com "Nenhuma série encontrada para “xr4hvgygg”" e o botão "Atualizar". Sem erro e sem fechar. |

<img src="docs/testes/teste-3-lista-vazia.jpg" width="220" alt="Estado de lista vazia">

---

## Organização do Git

- **`main` só recebe código por Pull Request**, e eu só faço o merge com o **CI verde** (regra combinada no projeto; não há proteção de branch configurada no GitHub).
- **Uma branch por funcionalidade**, com prefixo do tipo: `chore/`, `feat/`, `test/`, `docs/`.
- **Commits pequenos** em [Conventional Commits](https://www.conventionalcommits.org/), em português: `feat: adiciona ShowListViewModel com StateFlow`.
- **Merge sem squash**: o histórico mostra cada passo, e o merge marca onde a funcionalidade entrou.
- **Ajustes de revisão em lote**: depois da primeira entrega, cada rodada de feedback vira um PR só (Feedback 1, Feedback 2...) com a lista dos tópicos, em vez de um PR por ajuste.

| # | Branch | Conteúdo |
|---|---|---|
| 1 | `chore/setup` | projeto, Gradle, Koin vazio, CI |
| 2 | `feat/network` | Retrofit, DTOs, mapper, repositório, casos de uso |
| 3 | `feat/show-list` | tema, componentes, lista com os 4 estados |
| 4 | `feat/show-detail` | detalhe, HTML do resumo, navegação e back stack |
| 5 | `feat/theme` | modo escuro |
| 6 | `test/unit` | testes de ViewModel, repositório e de UI |
| 7 | `feat/cast-episodes` | elenco, episódios, parecidas |
| 8 | `feat/streaming` | botão "Assistir no streaming" |
| 9 | `feat/ai-reviews` | IA e reviews via backend |
| 10 | `docs/readme` | README |
| 11+ | `feedback-1`, `feat/feedback-2` | rodadas de ajustes |

A pasta `backend/` tem branches próprias e não afeta o build do app (o CI do Android ignora mudanças nela).

---

## Kanban

O planejamento foi feito num quadro com as três colunas pedidas: **A fazer**, **Em andamento** e **Concluído**. Cada cartão é uma etapa grande com um critério de "pronto quando".

### A fazer

| Cartão | Pronto quando |
|---|---|
| Crashlytics (opcional) | preparado e documentado em [Crashlytics](#crashlytics-preparado-não-ativado); falta ligar o Firebase |
| IA personalizada | um formulário de gosto (gêneros que curto e que não curto, salvos no DataStore) vai junto no pedido, e a opinião da IA leva isso em conta |
| IA lê as reviews | o backend coloca as reviews da série no prompt, e o rodapé da opinião passa a dizer em quantas ela se baseou |
| Recomendações pelas reviews | a lista recomenda séries com base nas reviews dos usuários (as mais bem avaliadas e parecidas com as que você curtiu) |
| Login com perfil de usuário | entrar com uma conta (ex.: Google) no lugar do id anônimo do aparelho; o backend passa a saber quem é quem |
| Criar perfil | favoritas, gosto e reviews ficam na conta e aparecem iguais em qualquer aparelho |
| Compartilhar série | botão no detalhe abre o compartilhar do Android com o nome e o link da série |

### Em andamento

| Cartão | Pronto quando |
|---|---|
| Revisão final e entrega | clone do zero, `./gradlew testDebugUnitTest assembleDebug` verde e os 3 testes manuais executados no aparelho (feitos, com prints); falta só deixar o repositório público |

### Concluído

| Cartão | Pronto quando |
|---|---|
| Planejamento e estudo | escopo obrigatório separado dos diferenciais |
| Protótipo visual e arquitetura | visual e camadas definidos antes do código |
| Projeto e repositório | projeto compila com as bibliotecas do case |
| Camada de dados (TVmaze) | repositório devolve `List<Show>` |
| Injeção de dependência (Koin) | nenhuma classe cria as próprias dependências |
| ViewModels e estados | girar a tela não refaz a chamada |
| Activity, Fragments e navegação | lista → detalhe → voltar, girando no meio |
| Tela de lista | os 4 estados aparecem certos |
| Tela de detalhe | qualquer série abre, mesmo com dados faltando |
| Textos em `strings.xml` | nenhum texto fixo no código |
| Acessibilidade e acabamento | alvos de 48dp, descrições, modo escuro |
| Teste unitário e CI | testes rodando a cada push |
| Elenco e episódios (extra) | elenco com foto e contagem de episódios |
| Assistir no streaming (extra) | abre o app ou o navegador |
| IA e reviews (extra) | funciona com o backend e some sem ele |
| Testes manuais, README e vídeo | README explica o porquê de cada decisão; vídeo em `docs/video/` |

---

## Extras: IA e reviews

```
App Android ──(X-Device-Id)──> Backend Spring Boot (Railway) ──> API do Claude
                                         │
                                         └──> Postgres (Railway): reviews
```

O botão **"Vale a pena assistir?"** pede ao Claude (Anthropic) uma opinião curta com selo *sim / talvez / pule*. As **reviews** são nota de 1 a 5 e comentário, uma por aparelho e série.

| Regra | Onde é garantida |
| --- | --- |
| A chave da Anthropic nunca vai para o APK | fica só na variável de ambiente do backend; o app conhece só a URL, que não é segredo |
| Sem login | na primeira abertura o app gera um UUID, salva no DataStore e envia no header `X-Device-Id` |
| Gasto limitado | backend: 20 perguntas por aparelho por dia, 60 por IP, 1000 no total, cache de 24h por série; e um teto mensal no console da Anthropic |
| Backend fora do ar não derruba o app | só os blocos de IA e reviews mostram erro; lista, detalhe e streaming continuam |
| Obrigatório independente do extra | a lista e o detalhe falam direto com o TVmaze, nunca passam pelo backend |

**Trocar ou desligar o backend** pelo `local.properties` (não vai para o Git):
```properties
backendUrl=https://outro-app.up.railway.app/   # outro backend
backendUrl=http://10.0.2.2:8080/               # backend rodando no seu PC, visto do emulador
backendUrl=                                    # vazio: esconde IA e reviews
```
O `network_security_config.xml` libera http **apenas** para `10.0.2.2` e `localhost`; todo o resto exige https.

Por que Spring Boot + Kotlin no backend: é o Spring que eu já uso no dia a dia, e Kotlin deixa a mesma linguagem do app ao servidor. Detalhes, contrato da API e deploy em [backend/README.md](backend/README.md).

### Crashlytics (preparado, não ativado)
Não está ligado para não exigir um projeto Firebase de quem for rodar o case. Para ativar:
1. Criar o projeto no Firebase e baixar o `google-services.json` para `app/`.
2. Adicionar os plugins `com.google.gms.google-services` e `com.google.firebase.crashlytics` e a dependência `firebase-crashlytics` (via `firebase-bom`).
3. Opcional: registrar exceções não fatais no `ErrorMapping` com `Firebase.crashlytics.recordException(e)`.

---

## Escolhas que vale conhecer

- **Cache em memória, não banco local.** A lista já traz todos os dados de cada série, então o detalhe lê da memória. Se o Android matar o processo, o detalhe busca `shows/{id}` na API. Room seria peso a mais para um app sem modo offline.
- **"Em alta" sem endpoint de "em alta".** O TVmaze não tem ranking. O Top 10 usa a agenda dos últimos 7 dias (`schedule` dos EUA e `schedule/web` dos streamings), ordenada pelo `weight`, que é a popularidade que o próprio TVmaze calcula, e depois pela nota.
- **Abertura em um carregamento só.** A busca "postman" e o Top 10 saem em paralelo (`async`, como um `Promise.all`), e a tela aparece inteira de uma vez. Se o Top 10 passar de 2 s, a busca aparece sozinha e ele entra depois. O TVmaze aceita cerca de 20 chamadas a cada 10 s por IP, então o Top 10 roda no máximo 3 por vez e repete quando recebe HTTP 429.
- **Favoritas embutidas.** As 5 séries do carrossel (Silo, Severance, Ted Lasso, Nocturne e Dark) ficam no código (`data/local/FavoritesSeed.kt`), no mesmo formato do DTO do TVmaze. Aparecem na hora, até offline, e não gastam o limite de chamadas.
- **Recomendados.** Completam a busca até 20 séries, pelos gêneros que mais aparecem nos resultados e no mesmo idioma.
- **Parecidas sem chamada de rede.** `GetSimilarShowsUseCase` escolhe entre séries já carregadas: mesmo idioma (não mistura Marvel com Dark), 2 gêneros em comum quando a série tem 2 ou mais, +3 pontos para o mesmo canal, desempate por popularidade e nota.
- **Resumo HTML sem WebView.** `HtmlSummary` converte `<p>`, `<b>`, `<i>` e entidades em texto do Compose. Mais leve que uma WebView e segue a fonte e as cores do app.
- **Material 3 só onde vale.** O visual segue um protótipo próprio (minimalista, com o azul do Agibank só como destaque). Bottom sheet e campo de texto usam Material 3 porque gestos e teclado são difíceis de acertar do zero.
- **minSdk 24.** Cobre aparelhos antigos (testei num celular velho). Recursos novos, como abrir direto no app do streaming (Android 11), têm alternativa para versões anteriores.
- **Versão no rodapé.** O hash do commit aparece no fim da lista, para saber exatamente qual código está rodando no aparelho.
