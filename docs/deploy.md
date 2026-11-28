# Deploy (ADR 0025)

The site runs on three managed services, each with a free plan and HTTPS:

| Piece | Service | Built from |
|---|---|---|
| Web (Next.js) | Vercel | `frontend/` |
| API (Spring Boot) | Render, Docker web service | `backend/Dockerfile` |
| Database (PostgreSQL) | Neon | migrations run by the API (Flyway) |

The browser only talks to the Vercel address. The web app sends `/api/*` to the API (`src/proxy.ts`, ADR 0016).

Secrets are typed only in each dashboard, never in the repo or a chat. Do it in the order below: each step needs an address from the one before.

## 1. Database: Neon

1. Create a project (PostgreSQL 17, region **AWS US East (N. Virginia)**, close to Render's Virginia region).
2. Open **Connect**, turn **Connection pooling off** (the direct address: Flyway and the session tables work best without the pooler) and copy the parts of the connection string `postgresql://USER:PASSWORD@HOST/DBNAME?sslmode=require&...`. Keep only `sslmode=require` from the options.
3. The API takes them as three variables (next step):
   - `DB_URL` = `jdbc:postgresql://HOST/DBNAME?sslmode=require`
   - `DB_USER` = `USER`
   - `DB_PASSWORD` = `PASSWORD`

## 2. API: Render

New **Web Service** → connect the GitHub repo:

| Setting | Value |
|---|---|
| Language | Docker |
| Branch | `main` |
| Root directory | `backend` |
| Dockerfile path | `./Dockerfile` |
| Region | Virginia (US East) |
| Instance type | Free |
| Health check path | `/api/health` |

Environment variables:

| Name | Value |
|---|---|
| `PORT` | `8080` (the port the API listens on) |
| `JAVA_TOOL_OPTIONS` | `-Xmx256m -XX:+UseSerialGC` (keeps the JVM inside the free plan's 512 MB; an explicit `-Xmx` wins over the Dockerfile's `MaxRAMPercentage`) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | from Neon |
| `TMDB_API_KEY`, `LASTFM_API_KEY`, `TWITCH_CLIENT_ID`, `TWITCH_CLIENT_SECRET`, `MAL_CLIENT_ID` | the same as in the local `.env`; an empty one only turns that platform off |

The first deploy builds the image (a few minutes), then the API starts, Flyway creates the tables in Neon, and `https://<service>.onrender.com/api/health` answers `{"status":"UP"}`.

## 3. Web: Vercel

**Add New → Project** → import the GitHub repo:

| Setting | Value |
|---|---|
| Framework | Next.js (detected) |
| Root directory | `frontend` |
| Build and install commands | defaults |

Environment variables (Production):

| Name | Value |
|---|---|
| `API_URL` | `https://<service>.onrender.com` (no trailing slash) |
| `SITE_URL` | the Vercel address, e.g. `https://meuquarto.vercel.app` (used for Open Graph links) |

In **Settings → Functions**, set the region to Washington, D.C. (`iad1`), next to Render and Neon.

## 4. Check

- `https://<site>.vercel.app` opens the landing page.
- Sign up, sign in, link an account, highlight a work, open the public profile.
- After 15 minutes without requests Render stops the API; the next request takes about a minute. Open the site a few minutes before a presentation.

## Updating

A merge to `main` makes Render and Vercel deploy again on their own. A new Flyway migration runs when the API restarts.
