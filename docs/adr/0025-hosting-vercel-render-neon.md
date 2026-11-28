# 0025. Hosting on Vercel, Render and Neon

- Status: Accepted
- Date: 2026-11-28
- Supersedes: the VPS plan of issues #5 and #6 (VPS, domain, Caddy, deploy over SSH)

## Context
The professor requires the project to be reachable online for the P2, which is due at the end of November 2026. The earlier plan was a VPS with a domain, a reverse proxy for HTTPS and a deploy job over SSH. That plan was never started, and it adds a server to administer (firewall, updates, backups, certificates) and more technology to explain.

The session cookie is always `Secure`, so the site must be served over HTTPS, or nobody can sign in. Since the simplification of 2026-11-27/28 the system has only three pieces: the Next.js app, the API (one Docker image) and PostgreSQL. There is no object storage and no e-mail.

## Decision
Each piece goes to a managed service with a free plan and automatic HTTPS:
- **Web** (Next.js): Vercel, from the `frontend/` folder of the repo. It reads `API_URL` at runtime, as in Docker.
- **API** (Spring Boot): Render, as a Docker web service built from `backend/Dockerfile`. The image is the same one CI builds.
- **Database** (PostgreSQL): Neon. Flyway creates the schema on the API's first start.

The browser keeps talking only to the web origin; the web app proxies `/api/*` to the API (ADR 0016), so there is no CORS and the cookies belong to the site. Secrets are typed only in each service's dashboard. The steps and variables are in `docs/deploy.md`.

## Consequences
- No server to administer, no domain to buy, HTTPS everywhere; no code change was needed.
- Three free accounts. Each service deploys from GitHub on its own.
- Render's free plan stops the API after 15 minutes without requests. The first request after that waits about a minute while the API starts, and the scheduled sync does not run while it sleeps. Open the site a few minutes before showing it; the paid plan removes the pause.
- The free API instance has 512 MB of memory, so the JVM is limited by an environment variable on Render.
- Local development is unchanged: Docker Compose (postgres, api, web).

## Alternatives considered
- VPS with Docker Compose and Caddy: the same images, but a server to administer and secure, plus HTTPS setup, in the last days before the deadline.
- Everything on Render (including its PostgreSQL): one account less, but Render's free database is deleted after 30 days.
- Plain HTTP on a server: sign-in would not work, because the session cookie is `Secure`.
