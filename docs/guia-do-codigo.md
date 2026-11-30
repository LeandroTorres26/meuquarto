# Guia do código: as partes fundamentais

Este guia é para você ler o código do meuquarto com o arquivo aberto ao lado e entender o que cada parte faz e por que ela está ali. Ele não cobre tudo: escolhe as peças que sustentam o resto e mostra uma requisição inteira passando por elas.

Os outros dois guias continuam valendo:

- `docs/poo-no-projeto.md`: as cinco hierarquias de POO, linha por linha.
- `docs/defesa-tecnica.md`: cada tecnologia (o que é, por que está aqui, perguntas prováveis) e os cinco fluxos em resumo.

Aqui o foco é o **código**: trechos reais, explicados na ordem em que são executados.

Convenções deste guia:

- Caminhos Java são relativos a `backend/src/main/java/com/meuquarto/`. Caminhos do frontend são relativos a `frontend/src/`.
- Os trechos estão simplificados: sem `import`, e `...` marca o que foi cortado. O arquivo de verdade é sempre a referência.
- BR-xx e FR-xx são as regras e os requisitos de `docs/requirements.md`.

---

## 1. O mapa do repositório

| Pasta | O que tem |
|---|---|
| `backend/` | A API em Java 21 + Spring Boot. É onde estão as regras de negócio e o acesso ao banco. |
| `frontend/` | O site em Next.js + TypeScript. Desenha as telas e conversa com a API. |
| `infra/` | O `docker-compose.yml`, que sobe os três serviços locais: `postgres`, `api` e `web`. |
| `docs/` | Requisitos, decisões (ADRs), protótipos das telas, design system e estes guias. |
| `.github/workflows/` | O CI: compila, testa e procura segredos a cada PR. |

Dentro do backend, o que importa:

| Caminho | O que tem |
|---|---|
| `src/main/java/com/meuquarto/` | O código Java. |
| `src/main/resources/application.yml` | A configuração (banco, sessão, chaves das plataformas). |
| `src/main/resources/db/migration/` | As migrations do Flyway (`V1` a `V22`): a estrutura das tabelas, em SQL. |
| `src/test/java/com/meuquarto/` | Os testes. |

---

## 2. O caminho de uma requisição

Quase tudo no projeto segue o mesmo caminho. Decore este desenho e você consegue se localizar em qualquer arquivo:

```
Navegador (tela React)
  │  fetch("/api/highlights")  + cookie SESSION + cabeçalho X-XSRF-TOKEN
  ▼
Next.js: proxy.ts            repassa /api/* para a API Java
  ▼
Spring Security              confere a sessão e o token CSRF
  ▼
Controller      (api/)        lê o JSON, valida, pega o id do usuário na sessão
  ▼
Serviço         (application/) abre a transação, busca os objetos, chama a regra
  ▼
Entidade        (domain/)     aplica a regra de negócio (ou lança uma exceção)
  ▼
Repositório     (infra/)      o JPA transforma em SQL
  ▼
PostgreSQL
```

Na volta, o serviço devolve um objeto, o controller o transforma em JSON e o navegador desenha a tela. Se uma regra for quebrada, a exceção sobe até o `DomainErrors`, que a transforma numa resposta de erro (seção 4.10).

---

## 3. A estrutura do backend

### 3.1 O ponto de partida

`ApiApplication.java` é a classe com o `main`. A anotação `@SpringBootApplication` faz o Spring procurar, a partir deste pacote, todas as classes anotadas (`@RestController`, `@Service`, `@Configuration`...), criar um objeto de cada e ligar umas às outras.

```java
@SpringBootApplication
public class ApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}
```

### 3.2 Módulos e camadas

O código é dividido por **assunto** (módulo) e, dentro de cada assunto, por **papel** (camada):

| Módulo | Assunto |
|---|---|
| `identity` | Contas: cadastro, login, senha, excluir conta. |
| `profile` | O perfil público: endereço (slug), nome, bio, tema, coleção, destaques, "Agora". |
| `media` | As obras e as plataformas: busca no catálogo, contas vinculadas, sincronização. |
| `shared` | O que todos usam: a base das exceções, as regras de validação, a segurança. |

| Camada | O que vai nela | Exemplo no `profile` |
|---|---|---|
| `api/` | Controllers e os `record` de entrada e saída (DTOs). | `HighlightController` |
| `application/` | Os casos de uso: um método por ação do usuário, com a transação. | `ProfileHighlights` |
| `domain/` | As entidades e as regras de negócio. Não sabe nada de HTTP. | `HighlightList`, `Slug` |
| `infra/` | Repositórios JPA e chamadas a serviços externos. | `HighlightListRepository` |

A regra: as dependências apontam para dentro. O `api` usa o `application`, que usa o `domain`. O `domain` não importa nada das outras três. Entre módulos, só se chama o `application` do outro (por exemplo, o `Accounts`, do `identity`, chama o `ProfileAccounts`, do `profile`, para criar o perfil no cadastro).

Essas regras são testes: `backend/src/test/java/com/meuquarto/architecture/ArchitectureRules.java` (ArchUnit). Se alguém importar um repositório de outro módulo, o build falha.

### 3.3 Injeção de dependência

Nenhuma classe de serviço ou controller dá `new` no que usa. Ela declara o que precisa no construtor, e o Spring entrega:

```java
@RestController
public class HighlightController {
    private final ProfileHighlights highlights;

    public HighlightController(ProfileHighlights highlights) {  // o Spring passa o objeto pronto
        this.highlights = highlights;
    }
}
```

Os campos são `final`: depois de criado, o controller sempre usa o mesmo serviço. Nos testes, dá para trocar uma peça por uma falsa sem mudar a classe.

---

## 4. Um caso completo: destacar uma obra

Vamos seguir o clique em "Destacar" na tela de destaques, do botão até a tabela, e depois o caminho de volta quando dá erro. É o melhor exemplo do projeto, porque passa por todas as camadas e tem uma regra de negócio clara: **cada lista tem no máximo 4 destaques** (BR-02).

### 4.1 A tela

`components/collection/DestaquesScreen.tsx` é um componente de cliente (a primeira linha é `"use client"`: ele roda no navegador e reage a cliques).

```tsx
function highlight(item: CollectionItem) {
  void act(async () => {
    await addHighlight({ category: highlightCategory, collectionItemId: item.id });
    await refreshOverview();
    toast(<><strong>{item.media.title}</strong> está nos destaques.</>);
  }, ...);
}
```

- `addHighlight` faz a chamada à API (próxima seção).
- `refreshOverview` busca as listas de novo para a tela mostrar a ordem certa.
- `act` é uma função da própria tela que mostra a mensagem de erro se algo der errado (seção 4.10).

### 4.2 O cliente da API e o CSRF

`lib/api-client.ts` concentra todas as chamadas que o navegador faz. `addHighlight` é só um atalho:

```ts
export const addHighlight = (input: { category: Category | null; collectionItemId: number }) =>
  postJson<Highlight>("/api/highlights", input);
```

O `postJson` chama o `sendRaw`, que faz o trabalho importante:

```ts
for (let attempt = 0; attempt < 2; attempt++) {
  const token = await ensureCsrfToken(deps, attempt > 0);
  const res = await deps.fetch(path, {
    method,
    credentials: "same-origin",
    headers: { "Content-Type": "application/json", Accept: "application/json", [CSRF_HEADER]: token },
    body: JSON.stringify(body),
  });
  if (res.status === 403 && attempt === 0) continue;   // token velho: pega outro e tenta de novo
  if (!res.ok) throw await toError(res);
  return { status: res.status, data: ... };
}
```

- **CSRF** é um ataque em que outro site faz o seu navegador mandar uma requisição para cá, aproveitando o seu cookie de sessão. A defesa: toda requisição que muda dados precisa levar no cabeçalho `X-XSRF-TOKEN` o valor do cookie `XSRF-TOKEN`. Outro site não consegue ler esse cookie, então não consegue montar o cabeçalho.
- `ensureCsrfToken` lê o cookie e, se ele ainda não existir, chama `GET /api/auth/csrf` para a API criá-lo.
- O endereço é relativo (`/api/highlights`). O navegador nunca sabe onde a API Java está.

### 4.3 O proxy do Next

`proxy.ts` roda no servidor do Next antes de cada página:

```ts
if (pathname === "/api" || pathname.startsWith("/api/")) {
  return NextResponse.rewrite(new URL(pathname + search, apiUrl()));
}
```

Toda chamada a `/api/...` é repassada para `API_URL` (em casa, `http://localhost:8080`; no ar, o endereço do Render) com o mesmo método, corpo e cookies. Para o navegador, a API e o site são o mesmo endereço, então não existe configuração de CORS e os cookies são do site.

O mesmo arquivo também redireciona: quem já entrou e abre `/entrar` vai para `/painel`; quem não entrou e abre `/painel` vai para `/entrar`.

### 4.4 Spring Security

`shared/security/SecurityConfig.java` define quem pode acessar o quê. O trecho central:

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/api/health").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/slugs/*/availability").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/public/profiles/**").permitAll()
        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login").permitAll()
        .anyRequest().authenticated())
.csrf(csrf -> csrf.spa())
```

- **Negado por padrão**: só as rotas listadas abrem sem login. Todo o resto (`anyRequest()`) exige sessão. Uma rota nova já nasce protegida.
- `/api/highlights` não está na lista, então sem o cookie `SESSION` a resposta é `401`.
- `csrf.spa()` liga a conferência do cabeçalho `X-XSRF-TOKEN` descrita na seção 4.2. Sem ele, a resposta é `403`.

### 4.5 O controller

`profile/api/HighlightController.java`:

```java
@RestController
@RequestMapping("/api/highlights")
public class HighlightController {
    ...
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HighlightResponse add(@CurrentUserId long userId, @Valid @RequestBody AddRequest body) {
        return HighlightResponse.of(highlights.add(userId, body.category(), body.collectionItemId()));
    }

    public record AddRequest(MediaCategory category, @NotNull @Positive Long collectionItemId) {}
}
```

Linha por linha:

- `@RestController`: os métodos devolvem dados, que o Spring converte em JSON.
- `@RequestMapping` + `@PostMapping`: este método atende `POST /api/highlights`.
- `@ResponseStatus(HttpStatus.CREATED)`: se der certo, a resposta é `201 Created`.
- `@RequestBody AddRequest body`: o JSON `{"category":"MOVIE","collectionItemId":12}` vira um objeto `AddRequest`.
- `@Valid`: antes de entrar no método, o Spring confere as anotações do `record` (`@NotNull`, `@Positive`). Se falhar, a resposta é `400` e o método nem roda.
- `@CurrentUserId long userId`: o id de quem está logado, tirado da sessão (seção 5.3). **O dono dos dados nunca vem do corpo da requisição**, senão qualquer um poderia mandar o id de outra pessoa.
- `HighlightResponse.of(...)`: o controller não devolve a entidade; ele copia só os campos que a tela precisa para um `record` de resposta. Assim o JSON não muda quando a entidade muda.

O controller não tem nenhuma regra: valida, chama **um** método do serviço e converte o resultado.

### 4.6 O serviço

`profile/application/ProfileHighlights.java`, método `add`:

```java
@Transactional
public HighlightView add(long userId, MediaCategory category, long collectionItemId) {
    long profileId = lockedProfileIdOf(userId);
    CollectionItem item = items.findByIdAndProfileId(collectionItemId, profileId)
            .orElseThrow(() -> new HighlightException(Problem.NOT_IN_COLLECTION));
    HighlightList list = findList(profileId, category)
            .orElseGet(() -> HighlightList.forProfile(profileId, category));
    list.highlight(item);
    HighlightList saved = lists.saveAndFlush(list);
    ...
    return viewsOf(List.of(saved)).highlightView(added);
}
```

Linha por linha:

1. `@Transactional`: tudo o que o método grava no banco vai junto. Se uma exceção escapar, nada é gravado (*rollback*).
2. `lockedProfileIdOf(userId)`: acha o perfil do usuário e **trava a linha** dele no banco até o fim da transação (`ProfileRepository.lockById`, seção 4.8). Se a pessoa clicar duas vezes muito rápido, a segunda requisição espera a primeira terminar, e as duas não conseguem passar juntas pelo limite de 4.
3. `items.findByIdAndProfileId(...)`: busca o item **na coleção do próprio usuário**. Se o id for de outra pessoa, o resultado é vazio, e o erro é o mesmo de um item que não existe (`NOT_IN_COLLECTION`). Assim ninguém descobre ids dos outros testando.
4. `.orElseThrow(...)`: o `Optional` é uma caixa que pode estar vazia. `orElseThrow` abre a caixa ou lança a exceção.
5. `findList(...).orElseGet(...)`: busca a lista da categoria; se ainda não existir, cria uma nova em memória.
6. `list.highlight(item)`: **a regra de negócio está aqui, na entidade**, e não no serviço (próxima seção).
7. `lists.saveAndFlush(list)`: grava a lista e os destaques dela, e manda o SQL ao banco na hora (o *flush*), para os ids novos já existirem na linha seguinte.

O serviço orquestra: busca, chama a regra e grava. Ele não decide se o destaque cabe na lista.

### 4.7 A entidade e a regra de negócio

`profile/domain/HighlightList.java`:

```java
@Entity
@Table(name = "highlight_lists")
public class HighlightList {

    public static final int LIMIT = 4;   // BR-02

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Enumerated(EnumType.STRING)
    private MediaCategory category;    // null = "Favoritos de tudo"

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "list_id", nullable = false)
    @OrderBy("position")
    private List<Highlight> highlights = new ArrayList<>();

    protected HighlightList() {}       // só para o JPA

    public static HighlightList forProfile(long profileId, MediaCategory category) {
        return new HighlightList(profileId, category);
    }

    public void highlight(CollectionItem item) {
        if (item.profileId() != profileId)              throw new HighlightException(Problem.NOT_IN_COLLECTION);
        if (item.hidden())                              throw new HighlightException(Problem.ITEM_HIDDEN);
        if (category != null && category != item.category())
                                                        throw new HighlightException(Problem.CATEGORY_MISMATCH);
        if (highlights.stream().anyMatch(h -> h.collectionItemId() == item.id()))
                                                        throw new HighlightException(Problem.ALREADY_HIGHLIGHTED);
        if (highlights.size() >= LIMIT)                 throw new HighlightException(Problem.HIGHLIGHT_LIMIT_REACHED);
        highlights.add(new Highlight(item.id(), highlights.size()));
    }

    public List<Highlight> highlights() {
        return Collections.unmodifiableList(highlights);
    }
}
```

O que o JPA faz aqui:

- `@Entity` + `@Table`: a classe corresponde à tabela `highlight_lists`; cada objeto é uma linha.
- `@Id` + `@GeneratedValue(IDENTITY)`: o id é gerado pelo PostgreSQL ao inserir.
- `@Column`: liga o campo à coluna. `updatable = false` impede que uma lista mude de dono depois de criada.
- `@Enumerated(EnumType.STRING)`: o enum é gravado como texto (`'MOVIE'`), não como número. Se alguém reordenar o enum, os dados antigos continuam certos.
- `@OneToMany`: uma lista tem vários `Highlight`. `cascade = ALL` faz o `save` da lista gravar os destaques junto; `orphanRemoval = true` apaga do banco o destaque que sai da lista Java.
- O construtor vazio `protected` existe porque o JPA precisa criar o objeto antes de preencher os campos com o que leu do banco. Ele é `protected` para o resto do código não criar uma lista sem dono.

O que é POO aqui:

- **Encapsulamento**: não há `setHighlights` nem `setCategory`. A única forma de pôr um destaque na lista é o método `highlight`, que confere todas as regras antes. O getter devolve uma lista **não modificável**, então ninguém de fora consegue fazer `list.highlights().add(...)` e furar o limite.
- **Método fábrica**: `forProfile` dá nome à criação e mantém o construtor de verdade `private`.
- **Composição**: a lista *tem* destaques (`Highlight`), e só ela os altera (o construtor e o `moveTo` do `Highlight` são visíveis só dentro do pacote).

Por que a regra fica na entidade? Porque assim ela vale para qualquer caminho que mexa na lista e pode ser testada com um `new`, sem subir o Spring nem o banco (seção 4.11).

### 4.8 O repositório

`profile/infra/HighlightListRepository.java` é só uma interface. O Spring Data gera a implementação quando a aplicação sobe:

```java
public interface HighlightListRepository extends JpaRepository<HighlightList, Long> {

    List<HighlightList> findByProfileId(long profileId);

    Optional<HighlightList> findByProfileIdAndCategory(long profileId, MediaCategory category);

    Optional<HighlightList> findByProfileIdAndCategoryIsNull(long profileId);

    @Query("""
            select l from HighlightList l join l.highlights h
            where h.id = :highlightId and l.profileId = :profileId
            """)
    Optional<HighlightList> findByHighlightIdAndProfileId(@Param("highlightId") long highlightId,
            @Param("profileId") long profileId);
}
```

- `JpaRepository<HighlightList, Long>`: entidade e tipo do id. Daí vêm prontos `save`, `saveAndFlush`, `findById`, `findAll`, `delete`...
- **Consulta pelo nome do método**: o Spring lê `findByProfileIdAndCategory` como `where profile_id = ? and category = ?`.
- `@Query`: quando o nome ficaria grande demais, escreve-se a consulta em JPQL. JPQL parece SQL, mas fala das classes e dos campos Java (`HighlightList`, `l.profileId`), não das tabelas.
- `:highlightId` e `@Param`: parâmetros nomeados. O valor nunca é colado no texto da consulta, então não existe injeção de SQL.

A trava da seção 4.6 está no `ProfileRepository`:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select p from Profile p where p.id = :id")
Optional<Profile> lockById(@Param("id") long id);
```

`PESSIMISTIC_WRITE` vira `select ... for update` no PostgreSQL: a linha fica travada para outras escritas até a transação acabar.

### 4.9 O banco

A tabela foi criada pela migration `backend/src/main/resources/db/migration/V7__create_highlights.sql`:

```sql
CREATE TABLE highlight_lists (
    id         BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    profile_id BIGINT      NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,
    category   VARCHAR(16),
    CONSTRAINT highlight_lists_profile_category_key UNIQUE NULLS NOT DISTINCT (profile_id, category),
    ...
);

CREATE TABLE highlights (
    id                 BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    list_id            BIGINT NOT NULL REFERENCES highlight_lists (id) ON DELETE CASCADE,
    collection_item_id BIGINT NOT NULL REFERENCES collection_items (id) ON DELETE CASCADE,
    position           INT    NOT NULL,
    CONSTRAINT highlights_list_item_key UNIQUE (list_id, collection_item_id),
    ...
);
```

- `REFERENCES ... ON DELETE CASCADE`: chave estrangeira. Apagar um perfil apaga as listas dele, e apagar uma lista apaga os destaques.
- `UNIQUE (list_id, collection_item_id)`: a mesma obra não entra duas vezes na mesma lista (BR-07), nem que o código Java falhe. O banco é a última linha de defesa.
- `UNIQUE NULLS NOT DISTINCT (profile_id, category)`: um perfil tem uma lista por categoria, e só uma lista de "Favoritos de tudo" (a de `category` nula).
- O limite de 4 **não** está no banco: é regra do domínio. O comentário antigo nessa migration fala em "plano", da época em que existia loja; uma migration já aplicada nunca é editada, então o comentário ficou.

Quem cria as tabelas é o Flyway, rodando as migrations em ordem quando a API sobe. O Hibernate só confere se as entidades batem com as tabelas (`ddl-auto: validate` no `application.yml`); se não baterem, a API nem sobe.

### 4.10 O caminho de volta quando dá erro

Se a lista já tem 4 destaques, `highlight` lança `HighlightException(Problem.HIGHLIGHT_LIMIT_REACHED)`. O que acontece:

1. **A exceção** (`profile/domain/HighlightException.java`) estende `DomainException` e passa um código e um tipo para o construtor da base:

   ```java
   public final class HighlightException extends DomainException {
       public enum Problem {
           HIGHLIGHT_LIMIT_REACHED(ErrorKind.CONFLICT),
           NOT_IN_COLLECTION(ErrorKind.NOT_FOUND),
           ...
       }
       public HighlightException(Problem problem) {
           super(problem.name(), problem.kind);
           this.problem = problem;
       }
   }
   ```

2. **A transação é desfeita**: a exceção escapou de um método `@Transactional`, então nada foi gravado.

3. **O tradutor de erros** (`shared/api/DomainErrors.java`) pega qualquer `DomainException`:

   ```java
   @RestControllerAdvice
   class DomainErrors {
       @ExceptionHandler(DomainException.class)
       ResponseEntity<ErrorResponse> domain(DomainException e) {
           ResponseEntity.BodyBuilder response = ResponseEntity.status(statusOf(e.kind()));
           ...
           return response.body(new ErrorResponse(e.code()));
       }

       static HttpStatus statusOf(ErrorKind kind) {
           return switch (kind) {
               case INVALID -> HttpStatus.BAD_REQUEST;
               case CONFLICT -> HttpStatus.CONFLICT;
               case TOO_MANY -> HttpStatus.TOO_MANY_REQUESTS;
               case NOT_FOUND -> HttpStatus.NOT_FOUND;
               case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
           };
       }
   }
   ```

   É **polimorfismo**: o handler não sabe se recebeu uma `HighlightException` ou uma `InvalidSlugException`. Ele só pergunta `e.kind()` e `e.code()`, que toda `DomainException` tem. O domínio não conhece HTTP; quem decide que `CONFLICT` vira `409` é esta classe, na camada `api`.

4. **A resposta** sai como `409 Conflict` com o corpo `{"error":"HIGHLIGHT_LIMIT_REACHED"}`. Nunca há mensagem técnica nem pilha de erro (`include-stacktrace: never` no `application.yml`).

5. **No navegador**, o `toError` do `api-client.ts` lê o código e lança um `ApiError`. A tela troca o código pela frase em português, que está em `lib/collection.ts`:

   ```ts
   HIGHLIGHT_LIMIT_REACHED: "Os destaques dessa lista estão cheios. Remova um para destacar outro.",
   ```

   A API devolve códigos, e o frontend escolhe o texto. Assim a regra fica num lugar e a redação da tela, em outro.

### 4.11 Os testes deste caso

Há dois tipos de teste para o mesmo comportamento.

**Teste de unidade, sem Spring** (`backend/src/test/java/com/meuquarto/profile/domain/BR02HighlightLimitTest.java`). O nome do teste é o da regra:

```java
@Test
void aCategoryListAcceptsTheFourthHighlightAndRefusesTheFifth() {
    HighlightList list = HighlightList.forProfile(PROFILE, MediaCategory.MOVIE);

    fill(list, 4);

    assertThat(list.highlights()).hasSize(4);
    assertThat(problemOf(() -> list.highlight(item(5, MediaCategory.MOVIE))))
            .isEqualTo(Problem.HIGHLIGHT_LIMIT_REACHED);
    assertThat(list.highlights()).hasSize(4);
}
```

Roda em milissegundos, porque é só Java: cria a lista com `forProfile`, enche e confere.

**Teste de integração** (`backend/src/test/java/com/meuquarto/profile/HighlightApiTests.java`). Sobe a aplicação inteira com um PostgreSQL de verdade num contêiner (Testcontainers) e faz requisições HTTP simuladas (MockMvc):

```java
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, HighlightApiTests.Fakes.class})
class HighlightApiTests {

    @Test
    void anonymousVisitorsAreRejectedOnEveryEndpoint() throws Exception {
        mvc.perform(get("/api/highlights")).andExpect(status().isUnauthorized());
        ...
    }

    @Test
    void anotherUsersItemAndHighlightLookLikeMissingOnes() throws Exception {
        Cookie owner = signUp("a@example.com", "leandro");
        Cookie other = signUp("b@example.com", "maria");
        long ownersItem = addToCollection(owner, "MOVIE", "m1");
        ...
        highlight(other, "MOVIE", ownersItem).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_IN_COLLECTION"));
    }
}
```

Toda rota nova tem estes dois testes de autorização: **anônimo** recebe `401`, e **outro usuário** não consegue ver nem mexer no que não é dele. `Fakes` troca o registro de catálogos por um catálogo falso: nenhum teste chama a internet.

---

## 5. Quem é você: login e sessão

Todo o caso anterior dependia de `@CurrentUserId`. Esta seção mostra de onde ele vem.

### 5.1 O login

`identity/api/AuthController.java`:

```java
@PostMapping("/login")
public MeResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
    Authentication authentication = accounts.signIn(body.email(), body.password());
    startSession(authentication, request, response);
    AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
    return new MeResponse(principal.getUsername(), accounts.slugOf(principal.userId()).orElse(null));
}
```

`identity/application/Accounts.java`, método `signIn`:

```java
public Authentication signIn(String rawEmail, String password) {
    String email = rawEmail == null ? "" : rawEmail.strip().toLowerCase(java.util.Locale.ROOT);
    Optional<Duration> wait = throttle.retryAfter(email);
    if (wait.isPresent()) {
        throw new TooManyAttemptsException(wait.get());
    }
    try {
        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password));
        throttle.recordSuccess(email);
        return result;
    } catch (AuthenticationException e) {
        throttle.recordFailure(email);
        throw e;
    }
}
```

- O e-mail é normalizado (sem espaços, minúsculo), para `Ana@x.com` e `ana@x.com` serem a mesma conta.
- `throttle` (`identity/domain/LoginThrottle.java`) conta as falhas por e-mail. Depois de várias seguidas, pede para esperar (`429` com o cabeçalho `Retry-After`). Isso atrapalha quem tenta adivinhar senhas.
- `authenticationManager.authenticate(...)` é do Spring Security: busca o usuário pelo e-mail e compara a senha digitada com o **hash Argon2** guardado em `users.password_hash`. A senha em si nunca é gravada. O codificador é configurado em `identity/infra/IdentitySecurityConfig.java`.

### 5.2 A sessão

O `startSession` do controller:

```java
private void startSession(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    request.getSession(true);
    sessionFixation.onAuthentication(authentication, request, response);   // troca o id da sessão
    SecurityContext context = contextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    contextHolder.setContext(context);
    contextRepository.saveContext(context, request, response);             // grava na sessão
}
```

- A sessão ganha um **id novo** no login. Se alguém tivesse plantado um id de sessão antes, ele deixa de valer (*session fixation*).
- O usuário logado é guardado na sessão, e a sessão é gravada no PostgreSQL pelo Spring Session (tabelas `spring_session`, criadas pela `V4`). Por isso o login sobrevive a um reinício da API.
- O navegador recebe o cookie `SESSION`, configurado no `SecurityConfig.cookieSerializer()`: `HttpOnly` (o JavaScript não lê), `Secure` (só vai por HTTPS) e `SameSite=Lax` (não vai em requisições disparadas por outros sites).

### 5.3 De onde vem o `@CurrentUserId`

O usuário guardado na sessão é um `AccountPrincipal` (`identity/infra/AccountPrincipal.java`), que tem o `userId`. A anotação `shared/security/CurrentUserId.java` só pede ao Spring Security esse campo:

```java
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@AuthenticationPrincipal(expression = "userId()")
public @interface CurrentUserId {}
```

Em cada requisição: o cookie `SESSION` chega, o Spring Session acha a sessão no banco, o Spring Security põe o `AccountPrincipal` no contexto, e o parâmetro anotado com `@CurrentUserId` recebe `principal.userId()`. Os módulos `profile` e `media` usam a anotação sem importar nada do `identity`.

O `AccountPrincipal` implementa `UserDetails`, uma interface do Spring Security. Não cite como exemplo de POO do projeto (veja "O que NÃO conta" no `poo-no-projeto.md`).

### 5.4 O cadastro

`Accounts.signUp` cria o usuário e o perfil na mesma transação:

```java
@Transactional
public SignedUp signUp(String rawEmail, String password, String rawSlug) {
    EmailAddress email = EmailAddress.of(rawEmail);           // valida o formato
    passwordPolicy.check(password, email);                     // regras da senha
    if (users.existsByEmail(email.value())) {
        throw new AccountRuleException(Rule.EMAIL_TAKEN);
    }
    User user;
    try {
        user = users.saveAndFlush(new User(email, passwordEncoder.encode(password)));
    } catch (DataIntegrityViolationException raceWithAnotherSignUp) {
        throw new AccountRuleException(Rule.EMAIL_TAKEN);
    }
    String slug = profiles.createProfile(user.id(), rawSlug);  // chama o módulo profile
    return new SignedUp(new AccountPrincipal(user.id(), user.email(), null), slug);
}
```

- O `existsByEmail` responde rápido no caso comum. O `catch` cobre o caso raro de dois cadastros iguais ao mesmo tempo: a restrição `UNIQUE` do banco recusa o segundo, e o erro vira o mesmo `EMAIL_TAKEN`.
- `profiles.createProfile` é do `ProfileAccounts`, um serviço `application` do módulo `profile`. Se o slug for inválido ou já existir, a exceção desfaz também o usuário: ou os dois existem, ou nenhum.

---

## 6. Objetos de valor e validação: o `Slug`

Um **objeto de valor** é uma classe pequena que representa um dado com regras, como o endereço do perfil. Se um objeto `Slug` existe, ele é válido; o resto do código não precisa conferir de novo.

`profile/domain/Slug.java`:

```java
public record Slug(String value) {

    private static final List<ValidationRule<String, Problem>> RULES = List.of(
            new SlugLengthRule(),
            new SlugCharactersRule(),
            new SlugHyphenRule(),
            new SlugReservedRule());

    public Slug {                                       // construtor compacto do record
        Problem problem = check(value).orElse(null);
        if (problem != null) {
            throw new InvalidSlugException(problem);
        }
    }

    public static Slug of(String raw) {
        return new Slug(normalize(raw));                // tira espaços e põe em minúsculas
    }

    public static Optional<Problem> check(String normalized) {
        return ValidationRule.firstProblem(RULES, normalized);
    }
}
```

- `record`: uma classe imutável só com dados. O Java gera o construtor, o `value()`, o `equals` e o `hashCode`. Dois `Slug` com o mesmo texto são iguais.
- O **construtor compacto** (`public Slug { ... }`) roda antes de os campos serem preenchidos. Se uma regra falhar, a exceção impede que o objeto exista.
- `RULES` é uma lista de objetos de classes diferentes, todos vistos como `ValidationRule`. O `firstProblem` pergunta a cada um, em ordem, e devolve o primeiro problema. É a hierarquia 3 do `poo-no-projeto.md`, com a interface genérica, o `default`, o `static` e a classe abstrata `LengthRule` (template method).

O mesmo padrão aparece em `EmailAddress`, `DisplayName`, `Bio`, `Note` e `SearchQuery`.

---

## 7. Buscar obras: o catálogo

Quando você digita "Duna" na busca de filmes, a API pergunta ao TMDB. Para livros, ao Open Library; para jogos, ao IGDB; para música, ao Deezer; para anime e mangá, ao AniList.

### 7.1 Quem atende cada categoria

`media/application/CatalogSearch.java`:

```java
public Result search(MediaCategory category, String rawQuery) {
    SearchQuery query = SearchQuery.of(rawQuery);
    return registry.forCategory(category)
            .filter(CatalogProvider::isAvailable)
            .map(provider -> new Result(true, visible(provider.search(category, query.text()))))
            .orElseGet(() -> new Result(false, List.of()));
}
```

`media/domain/CatalogRegistry.java`:

```java
public Optional<CatalogProvider> forCategory(MediaCategory category) {
    for (CatalogProvider provider : providers) {
        if (provider.serves(category)) {
            return Optional.of(provider);
        }
    }
    return Optional.empty();
}
```

O serviço não sabe qual plataforma vai responder. Ele pede ao registro "quem atende filmes?", e o registro pergunta a cada catálogo `serves(category)`. Não há `if (categoria == FILME) usarTmdb()`: para pôr uma plataforma nova, cria-se uma classe nova, e nem o registro nem o serviço mudam. É polimorfismo de subtipo (hierarquia 2 do `poo-no-projeto.md`).

### 7.2 Onde o Spring entra

As classes dos catálogos não têm nenhuma anotação do Spring. Quem as cria é `media/infra/CatalogConfig.java`:

```java
@Configuration
class CatalogConfig {

    @Bean
    CatalogProvider tmdbCatalog(@Value("${meuquarto.catalog.tmdb.token:}") String token, ...) {
        return new TmdbCatalog(HttpCatalogProvider.newClient(), Clock.systemUTC(), Duration.ofMinutes(10), baseUrl, token);
    }

    ...

    @Bean
    CatalogRegistry catalogRegistry(List<CatalogProvider> providers) {   // o Spring junta todos os catálogos
        return new CatalogRegistry(providers);
    }
}
```

- `@Bean`: o objeto devolvido pelo método passa a ser gerenciado pelo Spring e pode ser injetado em outras classes.
- `@Value("${...}")`: lê a configuração. A chave do TMDB vem da variável de ambiente `TMDB_API_KEY` (veja o `application.yml`), nunca do código. Sem chave, o catálogo diz que está indisponível e a tela avisa.
- `List<CatalogProvider> providers`: o Spring entrega todos os beans desse tipo. Um catálogo novo é só mais um método `@Bean`.

### 7.3 A chamada HTTP

`media/infra/HttpCatalogProvider.java` é a classe abstrata com o algoritmo comum (template method): conferir se está disponível, montar a requisição, chamar com tempo limite (3 segundos para conectar, 5 para responder), guardar a resposta por alguns minutos e sobreviver a falhas. Cada plataforma só preenche os passos abstratos (montar o endereço e ler o JSON).

```java
@Override
public final List<CatalogEntry> search(MediaCategory category, String query) {
    if (!isAvailable() || !serves(category)) {
        return List.of();
    }
    return load(...).map(body -> parse(() -> parseSearch(category, body), List.of()))
            .orElse(List.of());
}
```

O método é `final`: as subclasses não podem mudar a ordem dos passos. Se a plataforma cair, demorar ou devolver lixo, a resposta é uma lista vazia e um aviso no log, nunca uma exceção que derrube a tela.

---

## 8. Sincronização, em resumo

Quando você vincula sua conta do Letterboxd, a API passa a buscar o que você assistiu. A ideia central:

- `media/application/SyncScheduler.java`: o método `runBatch`, com `@Scheduled`, roda a cada 15 minutos e chama `SyncService.syncDueAccounts`, que pega as contas que não sincronizam há 6 horas.
- `media/application/SyncService.java`: para cada conta, pede ao `ActivityRegistry` o `ActivityProvider` da plataforma e chama a atividade recente. Uma plataforma fora do ar não para as outras. O botão "Sincronizar agora" usa o `syncNow`, com intervalo mínimo de 15 minutos por conta (BR-03).
- `media/application/MediaSnapshots.java`: grava uma **cópia** de cada obra (título, ano, capa) na tabela `media_items`.

Por que a cópia? Porque o perfil público lê **só o banco**. Abrir `/{slug}` nunca chama Letterboxd, TMDB ou outra plataforma, então o perfil abre rápido e continua funcionando com uma plataforma fora do ar.

A hierarquia dos provedores de atividade (RSS do Letterboxd e do Goodreads, JSON do Last.fm, AniList e MyAnimeList) está explicada em detalhe no `poo-no-projeto.md`, hierarquia 1.

---

## 9. O frontend: o essencial

### 9.1 Rotas são pastas

No Next.js, cada pasta dentro de `app/` com um `page.tsx` é um endereço:

| Arquivo | Endereço |
|---|---|
| `app/page.tsx` | `/` (página inicial) |
| `app/entrar/page.tsx` | `/entrar` |
| `app/cadastro/page.tsx` | `/cadastro` |
| `app/painel/page.tsx` | `/painel` |
| `app/painel/destaques/page.tsx` | `/painel/destaques` |
| `app/[slug]/page.tsx` | `/qualquer-coisa`: o perfil público. Os colchetes marcam uma parte variável. |
| `app/[slug]/[categoria]/page.tsx` | `/leandrotorres/filmes`: uma categoria do perfil. |
| `app/[slug]/quarto/page.tsx` | `/leandrotorres/quarto`: o quarto em 3D. |

As rotas fixas (`/painel`, `/entrar`) ganham da variável, por isso ninguém consegue ter o slug `painel` (e a `SlugReservedRule` também o recusa).

### 9.2 Componente de servidor e componente de cliente

- **Servidor** (o padrão): roda no servidor do Next, busca dados e manda HTML pronto para o navegador. Pode ler cookies e variáveis de ambiente. Não reage a cliques.
- **Cliente** (arquivo que começa com `"use client"`): roda no navegador. Tem estado (`useState`), reage a cliques e chama a API pelo `api-client.ts`.

Por isso há dois jeitos de falar com a API:

| Quem chama | Arquivo | Como |
|---|---|---|
| Componente de servidor | `lib/session.ts`, `lib/public-profile.ts` | Direto no endereço da API (`API_URL`), repassando o cookie quando precisa saber quem é. |
| Componente de cliente | `lib/api-client.ts` | Em `/api/...` no próprio site, com o token CSRF; o `proxy.ts` repassa. |

O endereço da API só existe no servidor (`lib/api.ts` começa com `import "server-only"`, que quebra o build se um componente de cliente o importar).

### 9.3 A página do perfil público

`app/[slug]/page.tsx` é um componente de servidor:

```tsx
async function Profile({ params }: { params: Props["params"] }) {
  const { slug } = await params;
  const result = await getPublicProfile(slug);
  if (result.kind === "not-found") notFound();
  if (result.kind === "unavailable") {
    return ( ... "Não foi possível abrir esse perfil agora" ... );
  }
  const { profile } = result;
  ...
  return (
    <ProfileShell theme={profile.theme} ownerSlug={profile.slug}>
      <ProfileHeader profile={profile} />
      ...
      {sections.map((section) => (
        <CategoryShelf key={section.category} slug={profile.slug} section={section} />
      ))}
    </ProfileShell>
  );
}
```

- `getPublicProfile` (`lib/public-profile.ts`) chama `GET /api/public/profiles/{slug}` com tempo limite de 5 segundos e devolve um de três resultados: `ok`, `not-found` ou `unavailable`. A página trata os três; um erro da API nunca vira tela branca.
- `notFound()` mostra a página de "perfil não encontrado".
- `generateMetadata`, no mesmo arquivo, monta o título e a descrição que aparecem no Google e na prévia do link no WhatsApp (Open Graph).
- `export default function ProfilePage` envolve tudo num `<Suspense>`: enquanto os dados chegam, aparece "Carregando perfil…".

### 9.4 Um componente de cliente: o formulário de login

`components/LoginForm.tsx` guarda o que você digita em estado (`useState`), chama `logIn` do `api-client.ts` ao enviar e mostra o erro traduzido. Um detalhe que o professor pode perguntar:

```tsx
useLayoutEffect(
  () => () => {
    setPassword("");
    setSending(false);
  },
  [],
);
```

O Next guarda as últimas páginas visitadas escondidas no documento, em vez de destruí-las (Cache Components). A função devolvida pelo `useLayoutEffect` roda quando a página sai da tela, e apaga a senha digitada. Sem isso, a senha ficaria num campo escondido.

### 9.5 Estilos

O visual vem do design system em `docs/design-system/` e dos protótipos em `docs/design/telas/`. O `npm run sync:design` copia esses CSS para `frontend/src/styles/`. Não edite as cópias: mude a origem em `docs/` e rode o comando. As cores e os espaçamentos são variáveis CSS (`var(--accent)`, `var(--l4)`), nunca valores soltos.

---

## 10. Configuração e ambiente

- `backend/src/main/resources/application.yml`: a configuração da API. Os valores secretos aparecem como `${DB_PASSWORD:}`, que quer dizer "leia a variável de ambiente `DB_PASSWORD`; se não existir, use vazio". Trechos que valem saber:

  ```yaml
  spring:
    datasource:
      url: ${DB_URL:jdbc:postgresql://localhost:5432/meuquarto}
    jpa:
      open-in-view: false
      hibernate:
        ddl-auto: validate   # o Hibernate só confere; quem cria tabela é o Flyway
    session:
      timeout: 30d           # a sessão dura 30 dias
  server:
    error:
      include-stacktrace: never
  ```

- `.env.example` (na raiz): a lista dos nomes das variáveis, sem valores. O `.env` de verdade fica só no seu computador e é ignorado pelo git.
- `infra/docker-compose.yml`: sobe `postgres`, `api` e `web` com essas variáveis.
- No ar, as mesmas variáveis são digitadas nos painéis do Render e da Vercel (`docs/deploy.md`).

---

## 11. O que pode ficar para depois

Estas partes funcionam, mas não são o centro do projeto. Saiba uma frase sobre cada uma e siga em frente:

| Parte | Onde | Uma frase |
|---|---|---|
| Quarto em 3D | `frontend/src/features/room/` | Desenha as obras como objetos num quarto. Só a hierarquia `RoomObject` importa para a POO (hierarquia 5). |
| Imagem de prévia do link | `app/opengraph-image.tsx`, `app/[slug]/opengraph-image.tsx` | Gera a imagem que aparece ao compartilhar o link. |
| "Agora" | `profile/application/ProfileNow.java`, `components/now/` | O que você está vendo, lendo ou ouvindo no momento, automático ou escolhido à mão. |
| Testes de arquitetura | `backend/src/test/java/com/meuquarto/architecture/` | Falham o build se uma camada importar o que não deve. |
| Cabeçalhos de segurança | `SecurityConfig.securityFilterChain`, bloco `headers` | Pedem ao navegador para não abrir a API dentro de outro site, entre outros. |
| CI | `.github/workflows/` | A cada PR, compila, roda os testes, confere o frontend e procura segredos commitados. |

---

## 12. Roteiro de estudo

Leia nesta ordem, com o arquivo aberto. Cada passo usa o anterior.

1. `ApiApplication.java` e a seção 3 (módulos e camadas).
2. O caso completo da seção 4, arquivo por arquivo: `DestaquesScreen.tsx` → `api-client.ts` → `proxy.ts` → `SecurityConfig.java` → `HighlightController.java` → `ProfileHighlights.java` → `HighlightList.java` → `HighlightListRepository.java` → `V7__create_highlights.sql` → `HighlightException.java` → `DomainErrors.java`.
3. Os dois testes: `BR02HighlightLimitTest.java` e `HighlightApiTests.java`.
4. Login e sessão: `AuthController.java`, `Accounts.java`, `CurrentUserId.java`.
5. `Slug.java` e as regras de validação.
6. O catálogo: `CatalogSearch.java`, `CatalogRegistry.java`, `CatalogConfig.java`, `HttpCatalogProvider.java`.
7. O perfil público: `app/[slug]/page.tsx`, `lib/public-profile.ts`, `profile/application/PublicProfiles.java`.

### Exercícios: siga o caminho sozinho

Para cada ação abaixo, ache o controller, o serviço, a regra no domínio e a tabela, como na seção 4. Se conseguir contar em voz alta, você entendeu a estrutura.

1. **Remover um destaque** (`DELETE /api/highlights/{id}`): `HighlightController.remove` → `ProfileHighlights.remove` → `HighlightList.unhighlight`. O que acontece com as posições dos que ficam?
2. **Salvar o perfil** (`PUT /api/profile`): `ProfileController.update` → `ProfileEditor.update`. Onde o slug novo é validado? O que acontece se outro perfil já usa esse slug?
3. **Adicionar uma obra à coleção** (`POST /api/collection`): `CollectionController` → `ProfileCollection`. Por que adicionar a mesma obra duas vezes devolve `200` e não `201`? (Dica: BR-07 em `CollectionItem.java`.)
4. **Vincular o Letterboxd** (`POST /api/linked-accounts`): está descrito no Fluxo 2 do `defesa-tecnica.md`. Ache cada passo no código.

---

## 13. Perguntas de código prováveis

- **"Por que a entidade tem um construtor vazio `protected`?"** O JPA cria o objeto vazio e depois preenche os campos com o que leu do banco. É `protected` para o resto do código não conseguir criar uma entidade incompleta.
- **"Por que o id do usuário não vem no JSON?"** Porque qualquer um pode mudar o JSON. O id vem da sessão (`@CurrentUserId`), que só a API controla.
- **"Por que um item de outra pessoa dá `404` e não `403`?"** Para não confirmar que o id existe. Para quem pergunta, o que não é seu e o que não existe parecem iguais.
- **"Por que usar `record` nos DTOs?"** São só dados, imutáveis, e o Java gera construtor, getters, `equals` e `toString`. Menos código para errar.
- **"O que é `Optional`?"** Uma caixa que pode estar vazia. Obriga quem recebe a tratar o "não achou" (`orElseThrow`, `orElseGet`), em vez de receber `null` e quebrar depois com `NullPointerException`.
- **"Para que serve o `@Transactional`?"** Para que tudo dentro do método seja gravado junto ou nada seja gravado. Com `readOnly = true`, avisa que o método só lê.
- **"Por que `saveAndFlush` e não só `save`?"** O `save` pode adiar o SQL até o fim da transação. O `flush` manda na hora: os ids gerados ficam disponíveis e um erro de restrição do banco aparece ali, onde dá para tratar.
- **"Para que trava a linha do perfil?"** Dois cliques ao mesmo tempo poderiam ver 3 destaques cada um e inserir o quinto. Com a trava, o segundo espera o primeiro terminar e vê 4.
- **"Por que a regra do limite está na entidade e não no serviço?"** A entidade é dona da lista: qualquer caminho que mexa nela passa pela regra, e o teste da regra roda sem Spring nem banco.
- **"Por que o domínio não lança erro HTTP direto?"** O domínio não sabe que existe HTTP. Ele diz o tipo do erro (`ErrorKind`), e a camada `api` (`DomainErrors`) decide o status. Se amanhã a mesma regra rodar num programa de terminal, o domínio não muda.
- **"Como a API sabe quem está chamando?"** Pelo cookie `SESSION`. O Spring Session acha a sessão no PostgreSQL e o Spring Security põe o usuário no contexto.
- **"E se o TMDB cair?"** A busca de filmes responde vazia com um aviso; as outras categorias e os perfis públicos continuam funcionando, porque os perfis leem só o banco.
