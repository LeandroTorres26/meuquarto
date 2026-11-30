# meuquarto

Link-in-bio for media taste: a public profile at `/{slug}` showing highlights of films, series, anime, manga, books, games and music, synced from the platforms the user already uses (Letterboxd, AniList, MyAnimeList, Last.fm, Goodreads) or added by hand. Academic project (POO P2, Fatec Baixada Santista), possible TCC. Deadline for P2: end of Nov 2026.

## Read before working

| What | Where |
|---|---|
| Product context | `docs/briefing.md` |
| Requirements, business rules (BR-xx) | `docs/requirements.md` |
| Architecture and module boundaries | `docs/architecture.md` |
| Decisions and their reasons | `docs/adr/` |
| Data model | `docs/data-model.md` |
| Screens and flows | `docs/screens.md` |
| Visual design: prototypes of every screen | `docs/design/telas/` (start with its `README.md`) |
| Design system: tokens, components, rules | `docs/design-system/` (start with its `README.md`) |
| Scope, milestones, epics | `docs/backlog.md` |
| Threats and security controls | `docs/security.md` |

The GitHub issue being worked on is the spec for the task. If an issue conflicts with these docs, stop and ask.

## Stack

- `backend/`: Java 21, Spring Boot 4, Maven, Spring Security (session cookie, CSRF), Spring Data JPA, PostgreSQL, Flyway, Testcontainers.
- `frontend/`: Next.js 16 + TypeScript (Cache Components). Public profile pages are server-rendered (SEO and Open Graph). Calls the backend REST API; never holds secrets.
- `infra/`: Docker Compose (web, api, postgres).
- Hosting: web on Vercel, API on Render (Docker), PostgreSQL on Neon (ADR 0025, steps in `docs/deploy.md`).
- Payments: none in the P2 (no store, no Stripe, no paid plans; ADR 0024). The store is roadmap for the TCC.
- Profile photos: none in the P2. The profile header always shows the initial of the display name; photo upload is roadmap (no file storage of any kind, no `stored_objects`).

## Security (every issue)

Security is a requirement of every issue, not a later phase. Read `docs/security.md` before working on auth, endpoints, uploads, integrations, payments, infra or CI. Non-negotiable:

- Never commit secrets. `.env` is ignored; add new variable names to `.env.example` without values. If a secret ever lands in git, stop and tell the owner (it must be rotated, not just deleted).
- Every endpoint is private by default; the owner of any data comes from the session, never from the request. Each new endpoint gets an authorization test (anonymous and other-user cases).
- Validate every input (Bean Validation, size limits); no string-built SQL; no user-provided URLs fetched; usernames sent to providers are validated and URL-encoded.
- No raw HTML from users or providers in the UI; no secrets in the frontend bundle; no passwords, tokens or cookies in logs.
- New dependencies: well-maintained, pinned versions; mention them in the PR.
- If something in the issue would weaken security, stop and ask instead of working around it.

## Backend conventions

- Modular monolith, package by module: `com.meuquarto.<module>` with modules `identity`, `profile`, `media` (ADR 0001); the room is frontend only.
- Inside each module, four light layers (ADR 0014): `api/` (controllers, request/response DTOs), `application/` (use cases, transactions, authorization), `domain/` (entities, value objects, business rules), `infra/` (repositories, external clients). Dependencies point inward: `api` → `application` → `domain`; `domain` imports nothing from the other three.
- Controllers are thin: validate, call one application service, map the result. No business rules in controllers or repositories.
- Between modules, call only the other module's `application` services and DTOs; never its `domain` entities, repositories, tables or `infra`.
- These module and layer rules are tests (`backend/src/test/java/com/meuquarto/architecture`, ArchUnit): a violation fails the build. Don't weaken a rule to make code pass; fix the dependency or ask.
- Integrations are the OO showcase: one class per platform implementing `CatalogProvider` or `ActivityProvider` (in `media/infra`), resolved by a registry. Adding a platform must not touch other modules.
- Every business rule (BR-xx in `docs/requirements.md`) lives in `domain`, is unit-tested without Spring in a test named after it, and is referenced in a comment only where the code would otherwise be unclear.
- Schema changes only through new Flyway migrations in `backend/src/main/resources/db/migration` (`V<n>__snake_case_description.sql`); never edit an applied migration. Hibernate only validates the schema (`ddl-auto: validate`).
- Integration tests that touch the database use `@Import(TestcontainersConfiguration.class)` (`com.meuquarto.support`); never H2 or mocks for persistence.
- State-changing requests in tests use `.with(RealCsrf.token(mvc))` (`com.meuquarto.support`), the same cookie-to-header flow as the web app. Never spring-security-test's `csrf()`: it swaps the token repository inside the shared CsrfFilter and breaks later tests in the same context.
- External APIs are never called while rendering a public profile; the profile reads local data (snapshot in `media_items`).
- External calls have timeouts, respect rate limits and fail per provider (one provider down never breaks the others). Tests mock providers; no test hits a real external API.
- Secrets only from environment variables. Never commit keys; `.env.example` lists the names.

## Frontend conventions

- Implement screens from `docs/design/telas/*.html`, keeping class names from `site.css` and `docs/design-system/components/bundle.css`, and using the design system components (`HighlightCard`, `HighlightGrid`, `CategoryTag`…). Tokens come from `docs/design-system/tokens.json` / `meuquarto.tokens.css`; no hard-coded colors or spacing.
- Design system CSS lives in `frontend/src/styles/` (copies of the files in `docs/`, because the Docker build context is `frontend/`). Never edit them there: change the source in `docs/design-system/` or `docs/design/telas/` and run `npm run sync:design` (also copies the placeholder covers to `public/covers`). `src/app/globals.css` holds the app-only additions.
- Cache Components keep up to 3 visited pages in the document, hidden (React Activity), instead of unmounting them. Page-level side effects must not outlive their page: no `html:has(...)` locks on a page's own elements (set a class from a layout effect instead, like the room's `room-open`), modal dialogs use `useCloseWhenHidden`, and transient UI (menus) and every password field reset in a `useLayoutEffect` cleanup (a hidden sign-in page must not keep the typed password).
- Repeated items (cards, rows, covers) align through shared grid tracks (`subgrid`), never through text length or guessed heights (see the header of `site.css`).
- The browser only talks to the Next origin: `/api/*` is proxied to `API_URL` at runtime by `src/proxy.ts` (ADR 0016). Browser code uses `src/lib/api-client.ts` (CSRF handled); server components use `src/lib/session.ts`. Never put the API address or secrets in client code.
- UI copy in pt-BR (informal "você", sentence case, no emoji, no exclamation marks). Code, identifiers, commits and technical docs in English.
- Accessibility as in the design system README: real buttons and links, labels on inputs, visible focus, contrast 4.5:1, `prefers-reduced-motion` respected.
- Icons: Lucide.

## Object-oriented requirements (course)

This is the P2 project of the POO course: the professor requires inheritance, abstract classes, interfaces and subtype polymorphism in **our own code**, and Spring features (`UserDetails`, `JpaRepository`, annotations) do not count. The owner must be able to explain every hierarchy line by line.

- Every feature that matches one of the hierarchies in ADR 0018 (`ActivityProvider`, `CatalogProvider`, `ValidationRule`, `DomainException`, `RoomObject`) implements it exactly as designed there. Don't replace it with `if`/`switch` on a type or with a framework class.
- Hierarchies are plain Java: no Spring or JPA annotations or base classes inside them, readable, small methods, no framework magic. Callers use the base type and never `instanceof`.
- Update `docs/poo-no-projeto.md` (the owner's study guide, pt-BR) in the same PR whenever a hierarchy is added or changed.

## Workflow

- One GitHub issue at a time. Branch `<type>/<issue-number>-<short-slug>` (types: `feat`, `fix`, `chore`, `docs`), from `main`.
- Commits in Conventional Commits style (`feat(profile): ...`). Small, focused commits.
- Open a PR linked to the issue (`Closes #n`) using the PR template. The owner reviews and merges every PR; never merge, force-push to `main` or enable auto-merge.
- A PR is ready only when: CI passes (`.github/workflows/ci.yml`: backend verify, frontend lint/typecheck/format/build/audit, Docker image builds; `.github/workflows/security.yml`: gitleaks over the whole history), new behavior has tests, migrations run on a clean database, and the docs that changed (API, decisions, rules) are updated in the same PR.
- A new architectural decision gets a new ADR in `docs/adr/` (next number, same template).
- Don't add features outside the issue. Out-of-scope findings become a note in the PR or a new issue suggestion.

## Commands

Backend (from `backend/`, needs JDK 21; Maven comes from the wrapper):
- `./mvnw verify`: compile and run all tests (the CI gate). Needs Docker running: integration tests start a real PostgreSQL with Testcontainers.
- `./mvnw spring-boot:test-run`: run the API on http://localhost:8080 with a throwaway PostgreSQL container (no setup)
- `./mvnw spring-boot:run`: run the API against the compose database (set `DB_PASSWORD` from `.env`)

Frontend (from `frontend/`, needs Node 22):
- `npm ci`: install exactly what the lockfile pins
- `npm run dev`: dev server on http://localhost:3000 (expects the API at `API_URL`, default `http://localhost:8080`)
- `npm run lint`, `npm run typecheck`, `npm run format:check`, `npm run test` (Vitest, pure logic), `npm run build`: the CI gate
- `npm run sync:design`: copy the design system CSS from `docs/` into `src/styles/`
- `npm run format`: apply Prettier

Whole stack (from the repo root, needs Docker; copy `.env.example` to `.env` first):
- `docker compose -f infra/docker-compose.yml --env-file .env up --build`
- `docker compose -f infra/docker-compose.yml --env-file .env down` (add `-v` to wipe the database volume). Every compose command needs `--env-file .env`.
- `yarn stack`, `yarn stack:ps`, `yarn stack:logs`, `yarn stack:down`: shortcuts for the commands above (root `package.json`, scripts only; `stack` runs in the background and `stack:down` keeps the volume). The frontend still uses npm.
- `yarn dev`: the stack without the web container, plus `npm run dev` in `frontend/` on port 3000 (reloads on save, API on localhost:8080).

Next.js 16 differs from older versions (Cache Components are on): read `frontend/AGENTS.md` and the docs in `frontend/node_modules/next/dist/docs/` before writing frontend code.
