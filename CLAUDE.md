# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

MAANDHAGA is an e-commerce platform for Indian women's ethnic wear: a Spring Boot API (`backend/`, Java 21, PostgreSQL 16, Flyway) and two React 19 + TypeScript + Vite + Tailwind v4 apps, `storefront/` (port 5175) and `admin/` (port 5174).

## Commands

### Frontend (run inside `storefront/` or `admin/`; Node 20.19+ or 22.12+)

```bash
npm ci
npm run dev                                  # proxies /api, /media, /placeholders to localhost:8080
npm run dev:mock                             # no backend: msw answers the API in the browser
npm run build                                # tsc -b (the type check) + vite build
npm run lint                                 # oxlint
npm test                                     # vitest run
npm test -- src/api/client.test.ts           # one file
npm test -- src/api/client.test.ts -t "name" # one test
```

### Backend

```bash
docker compose up -d --wait   # Postgres on host port 5433 + Mailpit (inbox :8025); needs .env (copy .env.example)
```

The helper scripts in `scripts/` are PowerShell (the project was built on Windows): `backend.ps1 [run|test|build]`, `mvn.ps1 <maven args>` and `fe.ps1 <app> <npm args>`. The last two hold a lock so that concurrent runs do not corrupt `target/` or `dist/`.

Without PowerShell, load `.env` line by line (values contain spaces, so do not `source` it) and call the wrapper through `sh` (it is not executable):

```bash
while IFS='=' read -r k v; do [[ $k =~ ^[A-Za-z_] ]] && export "$k=$v"; done < .env
cd backend
sh mvnw spring-boot:run                      # API on :8080, Swagger at /swagger-ui.html
sh mvnw test
sh mvnw test -Dtest=CheckoutApiTest          # one class; CheckoutApiTest#methodName for one method
sh mvnw -q -DskipTests compile
```

Backend tests need the Postgres container. They use the `maandhaga_test` database, which Flyway **wipes** when a test context starts, so never point `TEST_DB_URL` at data you care about.

## Documentation

- `docs/PLAN.md`: shared contracts (security matrix, business settings, pricing, inventory, order state machine, API list). Read the relevant section before changing behaviour.
- `docs/api/*.md`: per-area endpoint contracts. The frontends and mocks are typed against these.
- `docs/schema.md`: migration and PostgreSQL query rules.
- `docs/common.md`: response envelope, exceptions, utilities, mail and image storage.

Parts of `PLAN.md` are out of date. Its section 0 and section 12 (locks, path ownership, "do not start servers") governed the original parallel multi-agent build. It describes Vercel deployment with `BACKEND_URL` rewrites, while the README and config files use Cloudflare Workers. It lists MapStruct and bucket4j, which are not in `pom.xml`: mappers are hand-written and rate limiting is in `security/`.

## Architecture

### API contract

Every endpoint is under `/api/v1` and returns `ApiResponse { success, data, error { code, message, fieldErrors }, timestamp }`, with paging as `PageResponse` (0-based). Services throw the exception classes in `exception/`, and `GlobalExceptionHandler` maps them to the envelope with stable UPPER_SNAKE codes that the frontends and mocks depend on.

### Backend (`backend/src/main/java/com/maandhaga`)

Layering is `controller` → `service` (+ `impl`) → `repository`; entities never leave the service layer.

- Access is decided by URL path in `config/SecurityConfig`: `/admin/cms`, `/admin/settings` and `/admin/users` need SUPER_ADMIN, the rest of `/admin` needs ADMIN, and catalog/content GETs are public. A new endpoint placed under the right path needs no security change.
- Auth is a 15-minute JWT access token plus a rotating HttpOnly refresh cookie. Reusing a rotated refresh token revokes the whole session family.
- `PricingService` is the only pricing implementation (cart, quote and checkout). Clients never send prices or totals.
- Stock changes go through `InventoryService`, which takes row locks in ascending variant id order and writes the movement ledger. Order status changes go through `OrderStatusMachine`.
- Business switches (COD limit, fees, shipping threshold, return window) are `site_settings` rows read through `SiteSettingsService`, not constants.
- Cash on delivery is the only live payment method; a gateway would be a new `PaymentGateway` implementation in `payment/`.

### Database

- Hibernate runs with `ddl-auto: validate`, so every entity change needs a matching Flyway migration.
- Never edit an applied migration. Number new ones above the highest existing version.
- Every new table needs `ENABLE ROW LEVEL SECURITY` (no policies) in its own migration, or Supabase exposes it through its REST API. It also needs an index on each FK column and, if it has `updated_at`, the `set_updated_at()` trigger.
- Do not write optional date filters as `(:p is null or col >= :p)`; use a `Specification`.
- The JVM runs in UTC. Indian business dates (order numbers, dashboard buckets) must use `ZoneId.of("Asia/Kolkata")`.
- A failed statement aborts the PostgreSQL transaction, so do not catch `DataIntegrityViolationException` and continue in the same one.

### Frontends

Both apps are organised as `src/features/<name>/` with shared `api/`, `app/`, `components/`. The axios client unwraps the envelope into `ApiError`, keeps the access token in memory only, and shares a single in-flight silent refresh.

The two apps register features differently:

- Both routers glob `features/*/routes.tsx`. Storefront route paths are absolute; admin paths are relative and carry `handle: { crumb, minRole }`.
- Admin also auto-mounts `features/*/slice.ts` and collects `features/*/nav.ts`. A SUPER_ADMIN-only area declares `minRole` on both nav item and route.
- Storefront lists its reducers by hand in `app/store.ts`.

The storefront takes brand, theme, menus and announcement text from `GET /site/config`; do not hardcode copy the CMS controls.

### Mock API and deployment

`src/mocks/` in each app is a stateful re-implementation of the API, including pricing, order rules and role checks. **A backend contract change must be mirrored there.** Mock code is loaded only when `MODE === 'mock'`.

This matters for more than local development: both `wrangler.jsonc` and `vercel.json` currently build with `--mode mock`, so those deployments serve demo data and ignore the backend. To deploy against the real backend, follow "Cloudflare deployment" in `README.md` (remove the `build` block from each `wrangler.jsonc`; `worker/index.js` then proxies `/api`, `/media` and `/placeholders` to `API_ORIGIN`). `docker-compose.prod.yml` runs the backend, plus optional nginx frontends, against Supabase.
