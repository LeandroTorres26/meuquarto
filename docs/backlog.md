# Scope and backlog

## Scope: MVP (P2) vs roadmap
**In P2:** everything in `requirements.md` FR-01..FR-20 (room as minimal prototype).
**Roadmap (TCC):** profile photo upload (re-encoded, size limited), full room (inventory, layout editor, paid objects), taste compatibility, embeddable widgets, story cards, yearly recap, "recommend me something", mixed collections, spoiler/private profile, visit stats, subscriptions, dedicated item page `/{slug}/item/{id}` and global work page `/obra/{id}` ("who else has it"), more integrations (see table below), CSV import (Skoob etc.), OAuth account linking, account export, admin panel, Google login, queue-based sync.

### Roadmap: future integrations (each = one new `ActivityProvider`)
Feasibility is a first guess and must be checked per platform (API availability and terms) before committing.

| Category | Platform | Likely route | Feasibility |
|---|---|---|---|
| Games | Epic Games Store | No public library API; CSV/manual import or third-party tools | Low |
| Games | Xbox / Game Pass | Xbox profile via third-party API (e.g. OpenXBL); Game Pass catalog is not a user library | Medium-low |
| Games | PlayStation (PSN) | Unofficial APIs only | Low |
| Games | GOG | Public profile / Galaxy export | Medium |
| Games | Backloggd, HowLongToBeat | No official API; CSV import | Low |
| Movies/Series | Trakt, Simkl | Official public APIs | High |
| Movies/Series | IMDb | CSV export import | Medium |
| Anime/Manga | MyAnimeList | API v2 with client id (moved into P2, ADR 0023) | High |
| Anime/Manga | Kitsu | Public API | High |
| Books | StoryGraph, Skoob | CSV import (no scraping) | Medium |
| Music | Spotify (top items, now playing), ListenBrainz | OAuth / public API | Medium-high |

## Timeline (2026-10-12 → 2026-11-30)
| Week | Milestone | Focus |
|---|---|---|
| 1 (Oct 12-18) | M0 Foundation | Repo, monorepo skeleton, CI, VPS + deploy "hello world"; start Claude Design in parallel |
| 2-3 (Oct 19-Nov 1) | M1 Profile | Auth, profile, highlights CRUD, catalog search, public page, Open Graph |
| 3-5 (Oct 26-Nov 15) | M2 Integrations | Provider interface, Letterboxd, AniList, Last.fm, Steam, Goodreads, sync job, "Agora" |
| 5-6 (Nov 9-22) | M3 Monetization (dropped, ADR 0024) | Time goes to polish, the room and the docs |
| 6-7 (Nov 16-30) | M4 Room + polish | Room prototype, LGPD, docs, validation survey, presentation. Buffer. |

Cut order if late: Goodreads > Steam > room prototype > Last.fm. Never cut: CRUD, business rules, deploy.

## GitHub setup
Labels: `feature bug chore docs`, `backend frontend infra`, `P0 P1 P2`. Project columns: Backlog, A fazer, Em andamento, Em revisão, Feito. One branch per issue, PR linked (`Closes #n`), PR/issue templates. Actions: CI on PR, deploy on `main`, project automations. Agent works one issue at a time; owner reviews and merges every PR.

## Epics > features > issues
### E0 Foundation (M0)
- Monorepo skeleton: Spring Boot (Java 21, Maven), Next.js, `infra/docker-compose`
- Flyway baseline + Testcontainers test harness
- GitHub Actions CI (build, test, lint) for backend and frontend
- VPS provisioning, domain `.com.br`, HTTPS, deploy workflow on merge (replaced on 2026-11-28 by Vercel, Render and Neon, ADR 0025)
- Issue/PR templates, labels, Project board and automations
- `docs/` + ADR 1-4 committed
- API terms review (TMDB, AniList, IGDB, Deezer, Last.fm, Steam, Open Library) → ADR 10

### E1 Identity (M1)
- Sign up / sign in / sign out (session cookie, CSRF)
- Password change; account deletion (FR-02)
- Terms, privacy and cookie banner

### E2 Profile (M1)
- Profile entity + slug rule (BR-01) + reserved words
- Edit profile (name, bio, slug, theme). Profile photo upload was dropped from the P2 on 2026-11-29 (roadmap): the header shows the initial of the name
- Public profile page read straight from the database (NFR-02)
- Open Graph metadata and image
- Item details modal (S17) with `?item=` URL state and external links

### E3 Catalog and highlights (M1)
- `CatalogProvider` interface + TMDB (movies/series)
- AniList catalog (anime/manga), Open Library (books), IGDB (games), Deezer (music)
- `media_items` snapshot + canonical key/dedup (BR-04)
- Collection per category: add manually, remove, hide, note (BR-07)
- Highlights: mark "Destacar" inside the collection + reorder (BR-02)
- Public category listing `/{slug}/{categoria}` (S18): search, sort, pagination
- "Favoritos de tudo" list
- Highlight limit rule, 4 per list for everyone (BR-02), with a "list is full" note in S7

### E4 Integrations (M2)
- `ActivityProvider` interface, `ProviderRegistry`, linked accounts CRUD and validation
- Letterboxd RSS adapter (TMDB id mapping)
- AniList activity adapter
- Last.fm adapter (done, #32: now playing for Agora, albums played enough for the collection; provisional rows, see ADR 0005)
- Steam: link only (no API key available, ADR 0023); the adapter was built in #33 and removed in #161
- Goodreads RSS adapter (done, #34; provisional rows, see ADR 0005)
- Sync upserts collection items per platform rules (BR-10); unlink keeps highlighted/noted items as manual (FR-16)
- Sync scheduler + manual sync with cooldown (BR-03) + `sync_runs` + backoff
- "Agora" block auto + override (BR-06) + adult filter (BR-08)
- Provider response cache and rate limiting (NFR-03)

### E5 Monetization (M3): out of the P2 (ADR 0024)
The owner chose not to take the monetization challenge in the P2. The epic is roadmap for the TCC and nothing in it is built:
- Products and paid themes, Stripe Checkout (Pix + card), webhook with signature check and idempotency (BR-09), entitlements, purchases page, Stripe test to live checklist.
- What stayed from it: the four themes, free for everyone, applied on the profile and the whole site (ADR 0022).

### E6 Room prototype (M4)
- Design spike and ADR 0013 (technology): accepted in [ADR 0013](adr/0013-room-rendering-technology.md)
- Scene from highlights (posters, shelf, vinyl, console, board)
- "Ver quarto" entry from profile; lazy loading

### E7 Quality and delivery (M4)
- OpenAPI docs published
- E2E smoke test of main flows
- Observability: structured logs, basic health endpoint, uptime check
- Taste survey (15-20 people) → slide
- Presentation deck and demo script; OO design slide (Strategy/Adapter)

## Pending outside the code (owner)
- Confirm with professor all P2 requirements are met (hosting, individual work)
- Check domain `meuquarto.com.br`, social handles, INPI
- Create Twitch app for IGDB, TMDB and Last.fm API keys
- Choose VPS provider
