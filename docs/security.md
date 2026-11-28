# Security

Security is part of every issue, not a phase. This file is the baseline: what we protect, the threats we expect, and the controls each layer must have. A PR that touches one of these areas must keep its controls (see the PR checklist).

## What we protect
- User credentials and sessions.
- Personal data: e-mail, profile, linked usernames (LGPD).
- Secrets: API keys (TMDB, IGDB, Last.fm, MyAnimeList), database credentials, SSH keys.
- Availability of public profiles.

## Cryptography and authentication (ADR 0012)
Rule: only ready-made, maintained components; no hand-written cryptography, token formats or auth filters.

| Need | Component |
|---|---|
| Authentication, sessions, CSRF, access control | Spring Security |
| Password hashing | Argon2id (`Argon2PasswordEncoder`) behind `DelegatingPasswordEncoder` |
| Session storage | Spring Session JDBC (PostgreSQL), ID rotated on login |
| Transport | TLS 1.2/1.3 by the reverse proxy (deploy not built), HSTS |
| Backups | restic (AES-256), off the VPS |

## Main threats
| Threat | Where | Controls |
|---|---|---|
| Account takeover (credential stuffing, brute force) | sign in | Argon2id, common-password check, per-account lockout (`LoginThrottle`: 5 failures in 15 min, keyed by the normalized e-mail) on sign in, generic error messages, session rotation on login, logout invalidates session |
| Session theft / CSRF | painel | HttpOnly + Secure + SameSite=Lax cookie (set on Spring Session's `CookieSerializer`, tested), CSRF tokens on state-changing requests, short idle timeout |
| IDOR (editing someone else's data) | every painel endpoint | owner taken from the session, never from the request body or path; authorization test per endpoint |
| XSS | profile name, bio, notes, provider data | React escaping only, no `dangerouslySetInnerHTML`, strict CSP, sanitize on input length/charset, provider strings treated as untrusted |
| Provider keys and responses (catalogs) | `TMDB_API_KEY`, `TWITCH_CLIENT_SECRET` and other catalog credentials | Read only from the environment, sent only in an `Authorization` header (never in a URL), never logged (a failed call logs the provider and the kind of failure only), never sent to the browser. Catalog calls go to a fixed base URL, ids are validated before they enter a URL, queries are URL-encoded, redirects are not followed, responses are capped at 2 MB, and poster URLs must be a plain path on the provider image host. IGDB: the Twitch secret is sent only in the body of the token POST (never a URL), the app token lives in memory only and is renewed on 401 once, and the user's search text is escaped and length-limited before it enters the Apicalypse query body (`IgdbCatalog.quote`), so it cannot add clauses; covers are built from a validated `image_id`. The search endpoint needs a session |
| SSRF / injection via usernames | linked accounts | The platform decides the username format (`ActivityProvider.usernameRules`: length, then a strict ASCII pattern matched against the whole name) and nothing is sent before it passes, both at link time and again inside the RSS template. The name is URL-encoded and only fills a path: each provider has a fixed origin (`baseUri`), and the built URL must keep that scheme, host and port and carry no user info, query or fragment. No user-provided URL is ever fetched, redirects are not followed, requests have connect and read timeouts, bodies are capped at 2 MB and at 200 items per feed, a provider failure is one value or one error code and the log names only the provider and the kind of failure. Linking is private (session), limited per IP (10 per 10 min) and the one-account-per-provider check runs before the outbound request |
| Profile links built from usernames (FR-12a) | public profile, S9 | The profile URL of every linked account is built on the server by `ProfileUrls` from a fixed https host and path per platform; the username must be a plain token (`[A-Za-z0-9_.-]`, never only dots, at most 64 characters) and is percent-encoded, otherwise the account simply has no link. A URL typed by the user is never accepted, stored or shown. Link-only platforms (Backloggd, Trakt, StoryGraph) are only format-checked (1 to 40 characters of the same set) and nothing is ever sent to them. The frontend renders only absolute https links, with `rel="noopener noreferrer"`. Tested with `../`, `?`, `#`, `@`, spaces, CRLF and Unicode look-alikes. |
| XXE / XML bombs in provider feeds | RSS providers (Letterboxd, Goodreads) | `RssActivityProvider` parses with `disallow-doctype-decl` (a DOCTYPE is refused outright, so no external entities, external DTDs or entity expansion), secure processing on, `ACCESS_EXTERNAL_DTD` and `ACCESS_EXTERNAL_SCHEMA` empty, XInclude off; the response size cap bounds the rest. Tested with external entity, file entity, external DTD and billion-laughs payloads |
| Last.fm key, username and hosts | `LastFmProvider` | `LASTFM_API_KEY` is read only from the environment. Last.fm takes the key in the query string, so the request URL is built, used once and never logged, never put in an exception message or a `cause`; failures log the provider and the kind (class name, HTTP status or Last.fm's numeric error code) only. A key that is missing or not plain alphanumeric makes the provider unavailable and nothing is sent (so a bad value can never alter the URL). The username must match Last.fm's format (2 to 15 characters, a letter first, then letters, numbers, `_` or `-`) before any request and is URL-encoded; the host is fixed (`ws.audioscrobbler.com`), redirects are not followed, there are connect and request timeouts, the body is capped at 4 MB, requests are spaced 250 ms apart (Last.fm allows about 5 per second) and the sync keeps the 15 min cooldown. Covers only from `lastfm.freetls.fastly.net` and `lastfm-img2.akamaized.net` over https, with a plain `/i/u/...` image path (no user info, port, query, `..`; the placeholder star is dropped). Titles are plain text cut at 300 characters; one malformed track is skipped without failing the sync. Tested with identifier injection cases, hostile cover URLs, a key-in-logs check over every failure kind (invalid key, 4xx/5xx, bad JSON, timeout, refused connection) and the authorization cases (anonymous, other user) |
| Goodreads identifier and hosts | `GoodreadsProvider` | The "username" is the numeric Goodreads id (1 to 12 ASCII digits; a pasted `-name` suffix is dropped), validated before any request and URL-encoded; the host is fixed (`www.goodreads.com`), the two shelf queries are constants of the class, redirects are not followed. Covers only from `i.gr-assets.com`, `images.gr-assets.com` and `s.gr-assets.com` over https (no user info, port or look-alike hosts; the "nophoto" placeholder is dropped); the book description, which may carry HTML, is never read; book ids must be digits. Tested with identifier injection cases (`../`, `?`, `#`, `@`, CRLF, full-width digits) and the same image cases as Letterboxd |
| MyAnimeList client ID, username and hosts | `MyAnimeListProvider` | `MAL_CLIENT_ID` is read only from the environment and sent only in the `X-MAL-CLIENT-ID` header, so no request URL ever carries it; failures log the provider and the kind (class name or HTTP status) only, never a URL, header or payload, and the exceptions built for them have no message or cause. A client ID that is missing or not plain letters and digits (16 to 64) makes the provider unavailable and nothing is sent (so a bad value can never alter a header). The username must match MyAnimeList's format (2 to 16 characters: letters, numbers, `_` or `-`) before any request and is URL-encoded; the host is fixed (`api.myanimelist.net`), redirects are not followed, there are connect and request timeouts, the body is capped at 4 MB, requests are spaced 500 ms apart and the sync keeps the 15 min cooldown. The `paging.next` URL of an answer is never requested (the next page is built from the offset), so a hostile answer cannot send the server elsewhere; at most 10 pages per list. The ids sent to AniList are positive integers in GraphQL variables (the query text is a constant). MyAnimeList titles, pictures and scores are never stored or shown: the stored work is the AniList one, with AniList's allow-listed cover host. Adult works are dropped (BR-08). `GET /api/linked-accounts/providers` is behind the session like the rest and exposes only whether a platform is configured. Tested with identifier injection cases, a client-id-in-logs check over every failure kind (401, 5xx, bad JSON, AniList down, timeout, refused connection), a `paging.next` that cannot resolve, and the authorization cases (anonymous, other user) |
| Hostile content in feed items (images, titles, ids) | `LetterboxdProvider`, `GoodreadsProvider` (and later RSS leaves) | A poster URL from a feed is kept only if it is `https`, has no user info or port, and its host is in a fixed list (`a.ltrbxd.com`, `image.tmdb.org`); anything else gives no image, so a feed cannot make the browser load an arbitrary URL. Titles are stored as plain text (the UI never renders HTML from a provider) and cut at 300 characters; the TMDB id must be digits; a malformed item is skipped without failing the sync. The test-only constructor that changes the feed origin is package-private and is never read from configuration. Tested with off-list, look-alike, user-info, port, scheme and `javascript:`/`data:` URLs |
| Malicious uploads | avatar | JPEG and PNG only, detected by magic bytes (name and `Content-Type` ignored; WebP, GIF, SVG refused); 2 MB limit in Tomcat and again in the use case; dimensions read from the header and refused above 4096 px before any decode (decompression bombs), decoding subsampled; truncated or damaged files refused; centered square crop to 512 px, EXIF orientation applied, re-encoded as a new JPEG with no metadata (EXIF, GPS, comments, trailing data or polyglot payloads do not survive); random `avatars/<uuid>.jpg` keys generated by us; private bucket served only through `GET /api/public/avatars/{name}` with strict name check (404 without touching storage), `nosniff` and immutable cache headers; 20 uploads per 10 min per IP; the previous object and the account's avatar are deleted after the commit (best effort). Tested with oversized, truncated, corrupt, fake-type, polyglot and metadata-carrying files |
| Secret leakage | repo, CI, logs | `.gitignore` for `.env`, secret scanning in CI, secrets only in GitHub environments and server env, no secrets or tokens in logs |
| Vulnerable dependencies | backend, frontend, images | pinned versions, `npm audit` of production dependencies in CI, GitHub's security alerts, pinned base images; versions are updated by hand when an alert or a need appears (no automatic update PRs) |
| Abuse of public endpoints | search, sync, profile | manual sync cooldown (BR-03), pagination caps; no per-IP rate limit (see below) |
| Server compromise | VPS | SSH keys only, no root login, firewall (only 80/443/SSH), unattended security updates, fail2ban, database and MinIO not exposed publicly |
| Data loss | database | daily encrypted backups off the server, restore tested |

## Controls by layer

### Repository and CI
- `.env` and key files ignored; only `.env.example` with names.
- Secret scanning in layers: optional local pre-commit hook (`.githooks/pre-commit`), GitHub push protection, gitleaks over the full history on every PR (required check), GitHub secret scanning alerts.
- No automatic version updates: the owner removed Dependabot's update PRs on 2026-11-14 so the project keeps the versions it was built and tested with until the delivery. GitHub's security alerts stay on, and a vulnerable dependency is updated by hand. CodeQL was removed on 2026-11-27 (hard to explain in the course, false positives); gitleaks stays.
- Owner reviews every PR; no direct pushes to `main` once CI exists.

### Backend
- Spring Security defaults on; deny by default, explicit public routes (`/api/public/**`, auth endpoints).
- Bean Validation on every request DTO; size limits on strings and lists.
- JPA parameters only (no string-built SQL).
- Error responses without stack traces or internal details.
- Security headers on every API response (Spring Security): `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`, HSTS (1 year, includeSubDomains; Spring sends it on HTTPS only), `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`. Tested.
- CORS is disabled: the browser only talks to the Next.js origin, which proxies `/api`. A cross-origin preflight is refused (tested).
- No per-IP rate limiting (removed on 2026-11-28, see the amendments to ADR 0015 and ADR 0017: fewer pieces to operate for the P2). Brute force on sign in is slowed by `LoginThrottle` alone (below); the manual sync has its own per-account cooldown (BR-03, 15 min, 429 `SYNC_COOLDOWN`). Abuse of the other public endpoints is not throttled in the app; if it becomes a problem in production it is handled at the edge (Caddy or the host), which is roadmap, not P2.
- Sync stores and shows only our own error codes (`sync_runs.error`, `linked_accounts.last_error`), never provider response text; a provider failure is logged as provider name plus exception class, without URLs or usernames. The provider is called outside database transactions, with the account's own validated username.
- The API does not read forwarded headers (`X-Forwarded-*`): no `server.forward-headers-strategy`, no remote-ip valve. Nothing in the API depends on the client address. The API port must never be public: compose binds it to `127.0.0.1` and production publishes only the reverse proxy. Consequence: the API sees plain HTTP from the web container, so Spring does not add HSTS there; HSTS is set by `next.config.ts` and can also be set by the reverse proxy.
- The web app proxies /api to the API (ADR 0016) with the request as it came; there is no forwarding-header handling and no `TRUST_PROXY_HEADERS`.
- Structured logs without passwords, tokens, cookies or full e-mails.
- Least-privilege database user for the app (no superuser); Flyway runs with the same or a migration user.

### AniList integration (issue #31)
- One fixed endpoint (`POST https://graphql.anilist.co`); the address is never read from configuration or user input (a package-private constructor lets tests point at a local stub). No key is needed for public data, so there is no secret to leak.
- GraphQL injection: the query texts are constants and every user value (search text, media id, username) travels only in the JSON `variables`, which the server types as `String`/`Int`/enum. Tests assert that nothing typed by the user appears in the query or the URL. Usernames also pass the platform's format rules (2 to 20 of `[a-z0-9_]`) before any request, and ids must be digits.
- Covers are accepted only as `https` URLs on `s4.anilist.co` (no user info, port or fragment); anything else becomes "no cover". Titles are kept as plain text; the UI never renders HTML from a provider.
- Limits: connect and request timeouts, no redirects, response body capped at 2 MB, at most 500 entries per sync, at most 20 search results. Rate limit of the platform (90/min, 30 degraded): one call per search or link check, two per sync, searches cached for 10 minutes; a 429 or any other failure becomes an empty result (catalog) or `PROVIDER_UNAVAILABLE` (sync), logged as provider name and kind of failure only, never the body, URL or username.
- BR-08: adult works are excluded in the query (`isAdult: false`), dropped again when mapping, and dropped by the sync for every platform.

### Open Library and Deezer catalogs (issue #22)
- Two fixed hosts (`https://openlibrary.org`, `https://api.deezer.com`), never read from configuration or user input (package-private test constructors point at a local stub). Neither needs a key, so there is no secret to leak. The search text is length-checked again inside the leaf (1 to 100 characters, on top of `SearchQuery`) and only travels URL-encoded as the `q` parameter; ids are validated before they enter a path (`OL<digits>W` for Open Library, digits for Deezer).
- Open Library asks clients to identify themselves: the `User-Agent` carries the project name and public repository URL, no personal data.
- Covers: Open Library covers are built by us from a numeric id on `covers.openlibrary.org`, so no URL from a response is used. Deezer covers come from the response and are accepted only as `https` URLs on `cdn-images.dzcdn.net`, `e-cdns-images.dzcdn.net` or `cdnt-images.dzcdn.net` (no user info, port or fragment); anything else becomes "no cover". The browser CSP already allows `https:` images (ADR 0015), so there is no frontend allowlist to change; the browser fetches these images directly from the providers (hotlinking, ADR 0006), which shows the visitor IP to them.
- Same limits as every `HttpCatalogProvider`: connect and request timeouts, no redirects, 2 MB body cap, at most 20 results, titles cut at 300 characters, failures become an empty answer plus a warning that names the provider and the kind of failure only. Deezer reports errors as HTTP 200 with an `error` object; that is also treated as a failure.
- BR-08: neither source has an adult-only signal. Deezer `explicit_lyrics` only marks strong language, so `adult` is always false and nothing is dropped for it.

### Public profile read API (issues #16 and #26)
- Three GET-only routes are open (`permitAll`): `/api/public/profiles/{slug}`, `/api/public/profiles/{slug}/items/{ref}` and `/api/public/profiles/{slug}/collection`. Any other method on `/api/public/**` needs a session (401). No session or `SESSION` cookie is created for these reads (tested).
- Built only from local data (snapshot in `media_items`, ADR 0006) and a Caffeine cache of the profile home (60 s TTL, at most 2000 profiles, evicted after commit by every use case that changes the collection or highlights, and by the account deletion, so a deleted profile answers 404 immediately). No provider is called on these paths (tested with a counting fake catalog).
- Exposed: slug, display name (the slug until #15), per item the title, year, category, cover URL, the owner's note, a `ref`, how it got into the collection (`MANUAL` or provider name and first-seen time) and links to the work's own page on each platform that has one, in the order the dialog shows them (`MediaLinks`, FR-10a): fixed https host per platform, only an id that is a plain token (`[A-Za-z0-9_-]`, at most 64 characters), the positive `idMal` integer, or an artist and album name percent-encoded (never only dots, at most 200 characters) is appended; never a stored URL and never a search. Tested with `../`, `?`, `#`, `@`, CRLF, Unicode and over-long values.
- Not exposed: e-mail, user id, profile id, hidden items (not listed, not counted, not openable), adult-flagged works (BR-08; filtered by the media module so no caller can forget), linked account ids, sync times. `ref` is the collection item id: it is only valid under the profile it belongs to (another profile answers 404 as if it did not exist) and nothing can be done with it anonymously.
- Unknown, reserved, malformed and oversized slugs, and hidden, adult or foreign items, all answer 404 with the same body shape (`PROFILE_NOT_FOUND` / `ITEM_NOT_FOUND`), so the API does not tell a reserved slug from a free one. Listing inputs are bounded: `size` at most 48, search text at most 100 characters (LIKE wildcards escaped), `sort` and `category` are enums.
- The web server renders pages by calling these routes from the web container, anonymously and with no cookie forwarded.

### Frontend
- Security headers via `next.config.ts` (CSP, HSTS, `X-Content-Type-Options`, `Referrer-Policy`, `Permissions-Policy`, `frame-ancestors 'none'`). The CSP is static with `'unsafe-inline'` for scripts and styles because a nonce would disable partial prerendering (ADR 0015); no `unsafe-eval` in production.
- No secrets in the client bundle (only `NEXT_PUBLIC_*` values that are public by design).
- External links with `rel="noopener noreferrer"`.

### Infrastructure
- HTTPS everywhere, HTTP redirects to HTTPS.
- Containers run as non-root; only the reverse proxy publishes ports.
- Production secrets in a root-only env file on the server and in GitHub environments; rotated if leaked.
- Backups encrypted and stored off the VPS.

### Privacy (LGPD)
- Collect only what is needed; account deletion removes personal data.
- Privacy policy lists data, purpose, retention and third parties (the catalog providers).

## Reporting
Security issues found during development are fixed in the current PR when small, otherwise opened as an issue labeled `security` with priority P0.
