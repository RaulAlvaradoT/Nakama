# Nakama Web pública con PIN compartido — Plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Publicar una versión web de Nakama en Cloudflare Workers con acceso mediante PIN compartido de 8 dígitos, sin SEO, con catálogo público, perfiles/progreso locales y reproductor HTML5 directo de Pixeldrain.

**Architecture:** Un Worker de Cloudflare sirve los assets estáticos de una SPA React/Vite detrás de una puerta de PIN con cookie firmada y expone `/api/catalog` con un catálogo saneado (`public-catalog.json`) publicado en R2. La SPA nunca ve portadas personales ni requiere backend en tiempo de ejecución; el vídeo se carga directo desde Pixeldrain.

**Tech Stack:** TypeScript, React, React Router (hash), Vite, Zod, Vitest + Testing Library, ESLint; Cloudflare Workers + static assets + Wrangler; Node `node:test` para el sanitizador del servidor.

**Spec:** `docs/superpowers/specs/2026-12-30-web-publica-pin-design.md`

## Global Constraints

- Coste 0 €: sin plan de pago, sin tarjeta adicional, sin dominio propio; subdominio gratuito `*.workers.dev`.
- PIN numérico compartido de 8 dígitos; `ACCESS_PIN_HASH` y `SESSION_SECRET` viven solo como secretos de Cloudflare, nunca en Git ni en logs.
- Cookie `nakama_session`: `HttpOnly`, `Secure` (excepto HTTP en localhost), `SameSite=Lax`, `Path=/`, `Max-Age=2592000` (30 días); rotar PIN o secreto invalida sesiones.
- Rate limit de login: 5 intentos/minuto por IP con binding `LOGIN_RATE_LIMITER`.
- `X-Robots-Tag: noindex, nofollow, noarchive, nosnippet, noimageindex`, `Referrer-Policy: no-referrer`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Strict-Transport-Security`, `Permissions-Policy` cerrada y CSP estricta en todas las respuestas.
- Sin modo dueño, editor, cast, sincronización, service worker offline ni datos personales en la web.
- La web solo consume `public-catalog.json` (sin `coverKey`, `coverUrl`, `coverLargeUrl`); `catalog.json` y `version.json` no cambian para Android.
- Portadas de sagas: `public_saga_<slug>.webp` y `public_saga_<slug>_large.webp` copiadas desde Android; arcos en cuadrícula solo texto; portada de arco = portada pública de su saga.
- Español en toda la UI y documentación; sin `console.log` en producción; sin `any`; validar datos externos con Zod.
- Archivos sanos (200–400 líneas); si un archivo crece, extraer componentes/lógica.
- No hacer `git push` hasta la verificación final; commits atómicos por tarea.

## Review Focus

- **Cookie manipulada, caducada o rotada:** una cookie con firma alterada, expirada o emitida antes de rotar PIN/secreto debe tratar al visitante como no autenticado (puerta HTML para páginas, 401 JSON para `/api/*`), y `POST /api/logout` debe dejar de dar acceso.
- **Abuso del login:** PIN con formato inválido, JSON roto, cuerpo > 1 KB, `Content-Type` incorrecto o más de 5 intentos/minuto deben responder 400/413/415/429 sin emitir cookie, sin filtrar detalles internos y sin romper el Worker.
- **Fallo o ausencia de R2/catálogo:** `/api/catalog` debe devolver 502 JSON si R2 falla o no existe `public-catalog.json`; la SPA debe mostrar error con reintento, y un 401 por sesión caducada debe llevar a la puerta sin servir el catálogo cacheado.
- **`localStorage` ausente/corrupto y aislamiento de perfiles:** la app debe arrancar con estado vacío si el JSON falta o no valida, no mezclar progreso entre perfiles y borrar el progreso al eliminar un perfil.
- **Reproductor y rutas límite:** sin fuentes el episodio queda deshabilitado; un error de vídeo cambia a la siguiente fuente o muestra error; reanudar cerca del final se limita al 95 %; `ended` marca visto y ofrece siguiente; slug/episodio inexistente muestra “No encontrado”; un deep link tras el login conserva el hash.

---

### Task 1: Catálogo público saneado en R2

**Files:**
- Create: `server/src/publicCatalog.js`
- Create: `server/test/publicCatalog.test.js`
- Modify: `server/src/r2.js`
- Modify: `scripts/publish-catalog.js`
- Modify: `server/package.json` (añadir `"test": "node --test"`)

**Interfaces:**
- Consumes: catálogo actual (`catalog` objeto con `version`, `generatedAt`, `sagas`).
- Produces: `export function toPublicCatalog(catalog)` en `server/src/publicCatalog.js` (copia sin `coverKey`/`coverUrl`/`coverLargeUrl` en sagas y arcos, sin mutar el original). `publishCatalogToR2()` sube también `public-catalog.json` con `Cache-Control: public, max-age=60` y devuelve `{ version, updatedAt, bytes, publicBytes }`. `scripts/publish-catalog.js` importa `toPublicCatalog` desde `../server/src/publicCatalog.js` y sube el mismo archivo.

- [ ] **Step 1: Escribir tests que fallan** en `server/test/publicCatalog.test.js` con `node:test` y `node:assert/strict`:
  - `elimina portadas personales de sagas y arcos sin mutar el original`: catálogo de ejemplo con `coverKey`/`coverUrl`/`coverLargeUrl` en saga y arco; el resultado no contiene esas claves en ningún nivel (`JSON.stringify(result)` no incluye `coverKey`, `coverUrl` ni `coverLargeUrl`), conserva `version`, `generatedAt`, títulos, episodios y `sources` (url, quality, versionLabel); el objeto original sigue teniendo sus portadas.
  - `tolera catalogos sin sagas`: `toPublicCatalog({ version: "v1" })` devuelve `{ version: "v1", generatedAt: undefined, sagas: [] }` sin lanzar.
- [ ] **Step 2: Ejecutar y ver fallar** `cd server; npm test` → falla porque `publicCatalog.js` no existe.
- [ ] **Step 3: Implementar** `toPublicCatalog` (destructuring que omite las tres claves en saga y arco, `sagas: []` por defecto) y conectarlo:
  - `server/src/r2.js`: importar `toPublicCatalog`; `const publicCatalogText = JSON.stringify(toPublicCatalog(catalog));` `put('public-catalog.json', publicCatalogText, 'public, max-age=60')`; devolver `publicBytes: Buffer.byteLength(publicCatalogText)`.
  - `scripts/publish-catalog.js`: importar `toPublicCatalog`; calcular `publicCatalogText`; `upload('public-catalog.json', publicCatalogText, 'public, max-age=60')`; log con versión y bytes. Mantener sin cambios `catalog.json` y `version.json`.
- [ ] **Step 4: Verificar** `cd server; npm test` (todos PASS) y `node --check scripts/publish-catalog.js` (sin error).
- [ ] **Step 5: Commit** `git add server/src/publicCatalog.js server/test/publicCatalog.test.js server/src/r2.js scripts/publish-catalog.js server/package.json && git commit -m "feat: publica catalogo publico sin portadas personales"`.

---

### Task 2: Base de `web/` y autenticación del PIN (Worker)

**Files:**
- Create: `web/package.json`, `web/package-lock.json` (generado por `npm install`)
- Create: `web/tsconfig.json`, `web/vite.config.ts`, `web/vitest.config.ts`, `web/eslint.config.js`
- Create: `web/index.html`, `web/src/main.tsx` (placeholder mínimo), `web/src/vite-env.d.ts`
- Create: `web/wrangler.jsonc`
- Create: `web/worker/types.ts`, `web/worker/auth.ts`, `web/worker/http.ts`, `web/worker/gate.ts`
- Create: `web/worker/auth.test.ts`, `web/worker/gate.test.ts`
- Modify: `.gitignore` (añadir `web/node_modules/`, `web/dist/`, `web/.dev.vars`, `web/public/covers/`, `web/public/avatars/`, `web/public/fonts/`, `web/public/icons/`)

**Interfaces:**
- `web/worker/types.ts`: `Env { ASSETS: Fetcher; ACCESS_PIN_HASH: string; SESSION_SECRET: string; R2_PUBLIC_BASE: string; LOGIN_RATE_LIMITER: RateLimit }`, `Fetcher { fetch(request: Request): Promise<Response> }`, `RateLimit { limit(options: { key: string }): Promise<{ success: boolean }> }`.
- `web/worker/auth.ts`: `SESSION_COOKIE = "nakama_session"`, `SESSION_TTL_SECONDS = 2592000`, `AuthSecrets { pinHash; sessionSecret }`, `sha256Hex(value: string): Promise<string>`, `timingSafeEqualHex(a: string, b: string): boolean`, `checkPin(pin: unknown, pinHash: string): Promise<boolean>` (solo exactamente 8 dígitos), `createSessionToken(nowSeconds: number, secrets: AuthSecrets): Promise<string>` (formato `"<exp>.<firma>"`, firma HMAC-SHA-256 con clave derivada de `SESSION_SECRET` + `ACCESS_PIN_HASH`), `verifySessionToken(token: string | null | undefined, secrets: AuthSecrets, nowSeconds: number): Promise<boolean>`, `parseCookie(header: string | null, name: string): string | null`, `sessionCookie(token: string, secure: boolean): string`, `clearSessionCookie(secure: boolean): string`.
- `web/worker/http.ts`: `NOINDEX_VALUE = "noindex, nofollow, noarchive, nosnippet, noimageindex"`, `APP_CSP` (constante según spec), `gateCsp(nonce: string): string`, `applySecurityHeaders(headers: Headers, csp?: string): Headers`, `jsonResponse(body: unknown, status: number, extra?: HeadersInit): Response`.
- `web/worker/gate.ts`: `renderGatePage(nonce: string): string` (HTML completo con CSS/JS inline, `meta robots noindex`, input de 8 dígitos, teclado numérico, `nonce` en etiquetas, POST a `/api/login` y `location.reload()` al acertar, sin recursos externos), `renderRobotsTxt(): string` devuelve `"User-agent: *\nDisallow: /\n"`.

- [ ] **Step 1: Scaffold mínimo y dependencias** en `web/`: `package.json` con scripts `dev` (`npm run sync-assets && vite`), `build` (`npm run sync-assets && tsc --noEmit && vite build`), `typecheck` (`tsc --noEmit`), `lint` (`eslint .`), `test` (`vitest run`), `preview:worker` (`npm run build && wrangler dev`), `sync-assets` (`node scripts/sync-assets.mjs`, se implementa en Task 4). Dependencias: `react`, `react-dom`, `react-router-dom`, `zod`; dev: `vite`, `@vitejs/plugin-react`, `typescript`, `@types/react`, `@types/react-dom`, `vitest`, `jsdom`, `@testing-library/react`, `@testing-library/jest-dom`, `@testing-library/user-event`, `eslint`, `@eslint/js`, `typescript-eslint`, `eslint-plugin-react-hooks`, `eslint-plugin-react-refresh`, `globals`, `wrangler`. `vite.config.ts` con proxy `/api` → `http://127.0.0.1:8787`; `vitest.config.ts` con `environment: "jsdom"` y `setupFiles: ["src/test/setup.ts"]`; `eslint.config.js` flat config para TS/React; `tsconfig.json` estricto con `lib: ["ES2022", "DOM", "DOM.Iterable"]` y sin `@cloudflare/workers-types` (interfaces propias). `index.html` mínimo con `<div id="root">` y `/src/main.tsx`.
- [ ] **Step 2: Configurar `wrangler.jsonc`** con `name: "nakama-web"`, `main: "worker/index.ts"`, `compatibility_date: "2026-12-30"`, `workers_dev: true`, `preview_urls: false`, `assets: { directory: "./dist", binding: "ASSETS", not_found_handling: "single-page-application", run_worker_first: true }`, `vars: { R2_PUBLIC_BASE: "https://pub-cd22568b56a4438d91ef9f95dc204349.r2.dev" }`, `ratelimits: [{ name: "LOGIN_RATE_LIMITER", namespace_id: "1001", simple: { limit: 5, period: 60 } }]`.
- [ ] **Step 3: Escribir tests que fallan** (`// @vitest-environment node`):
  - `auth.test.ts`: `sha256Hex` coincide con `createHash("sha256")` de `node:crypto`; `checkPin` acepta solo `"12345678"` contra su hash y rechaza PIN incorrecto, 7 dígitos, 9 dígitos, letras, vacío y `undefined`; token válido antes de expirar y falso en `exp` o después; firma/payload manipulados → false; cambiar `pinHash` o `sessionSecret` → false; cookie con `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, `Max-Age=2592000` y sin `Secure` cuando `secure=false`; cookie de borrado con `Max-Age=0`; `parseCookie` extrae la cookie entre varias.
  - `gate.test.ts`: el HTML contiene `noindex`, `maxlength="8"`, `inputmode="numeric"`, `nonce="<nonce>"`, `/api/login`, `location.reload()`, no contiene `http://` ni `https://` externos; dos nonces distintos producen HTML distinto; `renderRobotsTxt()` exacto.
- [ ] **Step 4: Ejecutar y ver fallar** `cd web; npm test` (módulos inexistentes).
- [ ] **Step 5: Implementar** `types.ts`, `auth.ts` (WebCrypto `crypto.subtle.digest`/`importKey`/`sign`/`verify`; comparación en tiempo constante por XOR de bytes), `http.ts`, `gate.ts` (diseño oscuro Nakama, teclado 0–9 + Borrar + Entrar con `disabled` hasta 8 dígitos, mensajes “PIN incorrecto” / “Demasiados intentos. Espera un minuto.” / error de red, `role="alert"`, botones ≥ 44 px, foco visible, `<link rel="icon" href="data:,">`).
- [ ] **Step 6: Verificar** `cd web; npm test; npm run lint; npm run typecheck; npm run build` → todo PASS.
- [ ] **Step 7: Commit** `git add web .gitignore && git commit -m "feat: base web y autenticacion con PIN"`.

---

### Task 3: Worker completo: puerta, login/logout, rate limit y proxy de catálogo

**Files:**
- Create: `web/worker/catalog.ts`, `web/worker/index.ts`
- Create: `web/worker/worker.test.ts`
- Modify: `web/wrangler.jsonc` solo si el esquema de Wrangler exige ajustes

**Interfaces:**
- Consumes: `worker/auth.ts`, `worker/http.ts`, `worker/gate.ts`, `worker/types.ts` de Task 2.
- Produce: `export default { fetch(request: Request, env: Env): Promise<Response> }` en `worker/index.ts`; `export async function fetchPublicCatalog(env: Pick<Env, "R2_PUBLIC_BASE">): Promise<Response>` en `worker/catalog.ts` (GET a `${R2_PUBLIC_BASE}/public-catalog.json`).

Comportamiento exacto:
- `GET /robots.txt` público → `200 text/plain` con `renderRobotsTxt()`.
- `POST /api/login`: exige `Content-Type: application/json` (si no, 415), cuerpo ≤ 1024 bytes (si más, 413), JSON `{ pin }` válido (si JSON roto, 400); aplica `LOGIN_RATE_LIMITER.limit({ key: CF-Connecting-IP })` antes de validar (si `success:false` → 429 JSON `{ "error": "rate_limited" }` con `Retry-After: "60"`). PIN con formato distinto de 8 dígitos → 400 `{ "error": "invalid_request" }`; PIN incorrecto → 401 `{ "error": "invalid_pin" }`; correcto → 200 `{ "ok": true }` con `Set-Cookie` de sesión, `Cache-Control: no-store`. `secure` es `true` salvo `request.url` empiece por `http://localhost` o `http://127.0.0.1`.
- `POST /api/logout` público → 204 con cookie de borrado y `Cache-Control: no-store`.
- Cualquier otro método en esas rutas → 405 con `Allow`.
- Sin cookie válida: `/api/*` → 401 JSON `{ "error": "unauthorized" }`; el resto (incluidos `/`, JS, portadas, manifest) → 200 HTML de `renderGatePage(nonce)` con `Cache-Control: no-store` y CSP de puerta; nunca llama a `env.ASSETS.fetch` ni a R2.
- Con cookie válida:
  - `GET /api/catalog` → llama a `fetchPublicCatalog(env)`; si OK devuelve el cuerpo con `Content-Type: application/json`, `Cache-Control: no-store` y cabeceras de seguridad; si falla/red/!ok → 502 JSON `{ "error": "catalog_unavailable" }`.
  - Otro `/api/*` → 404 JSON `{ "error": "not_found" }`.
  - Resto (`GET`/`HEAD`) → `env.ASSETS.fetch(request)` reenviando estado, cuerpo y cabeceras y añadiendo las cabeceras de seguridad; para `/` o `.html` fuerza `Cache-Control: no-store` (el resto conserva su caché). Otros métodos → 405.
- Todas las respuestas llevan `applySecurityHeaders` (incluida puerta, robots, errores, 204 y respuestas de assets); la puerta usa `gateCsp(nonce)`, el resto `APP_CSP`.

- [ ] **Step 1: Escribir tests que fallan** en `worker/worker.test.ts` con un `makeEnv()` que simula `ASSETS.fetch` (respuesta 200 con header `Content-Type: text/html`), `LOGIN_RATE_LIMITER.limit` configurable y mock de `globalThis.fetch` para R2:
  - `GET / sin cookie devuelve puerta y no toca ASSETS ni R2` (200, HTML con nonce, `X-Robots-Tag`, `Content-Security-Policy` con `nonce-`, `Cache-Control: no-store`).
  - `GET /assets/app.js sin cookie devuelve puerta` y `GET /api/catalog sin cookie devuelve 401 JSON` (R2 y ASSETS no llamados).
  - `GET /robots.txt es público y responde Disallow: /`.
  - `POST /api/logout limpia la cookie y responde 204` (con y sin cookie).
  - `POST /api/login con PIN incorrecto responde 401 sin cookie`; `con JSON roto 400`; `con Content-Type text/plain 415`; `con cuerpo de 1025 bytes 413`; `con PIN de 7 dígitos 400`; `con rate limit agotado 429 y Retry-After 60 incluso con PIN correcto`.
  - `POST /api/login con PIN correcto crea cookie válida y no-store` (200, `Set-Cookie` contiene `nakama_session`, `HttpOnly`, `SameSite=Lax`, `Max-Age=2592000`; verifica con `verifySessionToken`).
  - `GET / con cookie válida sirve ASSETS y añade cabeceras de seguridad y no-store en HTML`; `GET /assets/app.js con cookie conserva Cache-Control de ASSETS y añade X-Robots-Tag`.
  - `cookie manipulada equivale a no autenticado` (mismo HTML de puerta / 401 en API).
  - `GET /api/catalog con cookie llama a R2 public-catalog.json y devuelve JSON no-store`; `sin cookie 401`; `R2 500 o fetch rechazado devuelve 502 catalog_unavailable`.
  - `GET /api/desconocido con cookie devuelve 404 JSON`.
  - `métodos incorrectos devuelven 405 con Allow`.
  - `expirado el token` (usar token con `now` futuro) → puerta/401.
- [ ] **Step 2: Ejecutar y ver fallar** `cd web; npx vitest run worker/worker.test.ts`.
- [ ] **Step 3: Implementar** `catalog.ts` (fetch a R2 con `cf: { cacheTtl: 60, cacheEverything: true }` tipado como `RequestInit & { cf: { cacheTtl: number; cacheEverything: boolean } }`) e `index.ts` siguiendo el orden y comportamiento exactos; usar `request.headers.get("CF-Connecting-IP") ?? "unknown"` para la clave del rate limit; para respuestas de ASSETS construir `new Response(response.body, { status, statusText, headers })` con cabeceras copiadas + `applySecurityHeaders`.
- [ ] **Step 4: Verificar** `cd web; npm test; npm run lint; npm run typecheck; npm run build` → PASS.
- [ ] **Step 5: Commit** `git add web/worker && git commit -m "feat: worker con puerta de PIN y proxy de catalogo"`.

---

### Task 4: Capa de datos web: schema, selectores, progreso, estado local y assets

**Files:**
- Create: `web/scripts/sync-assets.mjs`, `web/scripts/set-pin.mjs`
- Create: `web/src/types/catalog.ts`
- Create: `web/src/lib/catalog.ts`, `web/src/lib/progress.ts`, `web/src/lib/state.ts`, `web/src/lib/storage.ts`, `web/src/lib/assets.ts`, `web/src/lib/api.ts`
- Create: `web/src/test/setup.ts`, `web/src/test/fixtures.ts`
- Create: `web/src/lib/catalog.test.ts`, `progress.test.ts`, `state.test.ts`, `storage.test.ts`, `assets.test.ts`, `api.test.ts`
- Modify: `web/package.json` (script `sync-assets` real)

**Interfaces:**
- `types/catalog.ts`: schemas Zod `sourceSchema`, `episodeSchema`, `arcSchema`, `sagaSchema`, `catalogSchema` (campos del spec; `url: z.string().url()`, defaults como Android: `available=false`, `sources=[]`, `description=""`, `status="available"`, `version="sub"`, `versionLabel="Sub ES"`, `order=0`, `episodeCount=0`, `sourceCount=0`, `arcCount=0`; objetos desconocidos se ignoran) y tipos derivados `Catalog`, `Saga`, `Arc`, `Episode`, `Source`, `EpisodeRef { saga; arc; episode }`, `ArcRef { saga; arc }`.
- `lib/catalog.ts`: `flatEpisodes(catalog)`, `findSaga(catalog, slug): Saga | null`, `findArc(catalog, slug): ArcRef | null`, `findEpisode(catalog, episodeKey): EpisodeRef | null`, `isPlayable(episode): boolean` (`sources.length > 0`), `bestSource(episode): Source | null` (orden: `version === "sub"` primero, luego `1080p`→`720p`→`480p`→otras), `sourceLabel(source): string` (`"${versionLabel} · ${quality}"` omitiendo partes vacías), `nextAvailableEpisode(catalog, episodeKey): EpisodeRef | null` (siguiente en orden plano con `isPlayable`), `statusLabel(status)`, `arcCountLabel(n)`, `episodeCountLabel(n)`, `formatDuration(seconds)` (`<=0` → `"--:--"`, `>=3600` → `H:MM:SS`, resto `M:SS`), `formatClock(ms)` (igual pero desde ms), `searchCatalog(catalog, query, filter, progress): { sagas: Saga[]; arcs: ArcRef[]; episodes: EpisodeRef[] }` con `filter: "all" | "pending" | "watched" | "available"`; query vacía → listas vacías; sagas por título, arcos por título, episodios por título/arco/número exacto; sagas/arcos solo con `all`; filtros de episodio como Android (pending = no visto, watched = visto, available = `isPlayable`).
- `lib/progress.ts`: `resumePositionMs(item): number` (`!watched && positionMs > 5000 ? positionMs : 0`), `continueWatching(catalog, progress): (EpisodeRef & { progress: ProgressItem; positionMs: number }) | null` (el `updatedAt` más reciente entre `!watched && positionMs > 5000 && durationMs > 0`, ignorando episodios inexistentes), `watchedCount(arc, progress): number`, `isEpisodeWatched(episodeKey, progress): boolean`.
- `lib/state.ts`: `STORAGE_KEY = "nakama.web.v1"`, `ProgressItem { positionMs; durationMs; watched; updatedAt }` (epoch ms), `Profile { id; displayName; avatarKey; color }`, `ProfileInput { displayName; avatarKey; color }`, `WebState { profiles: Profile[]; activeProfileId: string | null; progress: Record<string, Record<string, ProgressItem>> }`; `emptyWebState()`, `activeProfile(state): Profile | null`, `createProfile(state, input, id = crypto.randomUUID()): WebState` (nombre trim 1–24, color hex por defecto `#E11D2E`, avatar por defecto `initial`; activa el nuevo perfil), `updateProfile(state, id, input): WebState`, `deleteProfile(state, id): WebState` (borra progreso y reasigna `activeProfileId` al primer perfil restante o `null`), `selectProfile(state, id): WebState` (solo si existe), `recordProgress(state, episodeKey, positionMs, durationMs, watched, now = Date.now()): WebState` (usa perfil activo; si no hay, devuelve state; conserva `watched` si ya era true), `clearProfileProgress(state): WebState`.
- `lib/storage.ts`: `webStateSchema` Zod, `loadWebState(storage: Storage | null): WebState` (JSON ausente/corrupto/no válido → `emptyWebState()`, captura excepciones), `saveWebState(storage: Storage | null, state: WebState): boolean` (no lanza; false si falla), `getBrowserStorage(): Storage | null`.
- `lib/assets.ts`: `SAGA_COVER_FILES` (slug→archivo: `east-blue`→`east_blue`, `arabasta`→`arabasta`, `skypiea`→`skypiea`, `water-seven`→`water_seven`, `thriller-bark`→`thriller_bark`, `summit-war`→`summit_war`, `fishman-island`→`fishman_island`, `dressrosa`→`dressrosa`, `four-emperors`→`four_emperors`, `final-saga`→`final_saga`, `especiales`→`especiales`), `sagaCoverUrl(slug, large): string | null` (`/covers/public_saga_<file>[_large].webp`), `AVATAR_KEYS`, `avatarLabel(key)`, `avatarUrl(key): string | null`, `PROFILE_COLORS = ["#E11D2E", "#F6C453", "#6EE7F9", "#8B5CF6", "#10B981", "#F97316"]`, `DEFAULT_PROFILE_COLOR`.
- `lib/api.ts`: `UnauthorizedError`, `CatalogError`, `fetchCatalog(): Promise<Catalog>` hace `fetch("/api/catalog", { credentials: "same-origin", cache: "no-store" })`; 401 → `UnauthorizedError`; !ok o schema inválido → `CatalogError`; devuelve catálogo validado.
- `scripts/sync-assets.mjs`: copia `android/app/src/main/res/drawable-nodpi/public_saga_*.webp` → `web/public/covers/`, `avatar_*.webp` → `web/public/avatars/`, `bebas_neue.ttf` → `web/public/fonts/bebas-neue.ttf`, `assets/source/brand/icon-192.png` y `icon-512.png` → `web/public/icons/`; crea directorios; falla con mensaje claro si falta algún origen.
- `scripts/set-pin.mjs`: CLI `node scripts/set-pin.mjs --pin 12345678` (o prompt si no se pasa) imprime `ACCESS_PIN_HASH=<sha256 hex>` y `SESSION_SECRET=<64 hex aleatorios>`; no guarda nada.

- [ ] **Step 1: Escribir tests que fallan**:
  - `catalog.test.ts`: `catalogSchema.parse` del archivo real `../../../data/catalog.seed.json` produce 11 sagas y ninguna propiedad `coverKey`/`coverUrl` en sagas/arcos; `findArc("romance-dawn")` pertenece a `East Blue`; `findEpisode("romance-dawn-01")`; `flatEpisodes` cuenta todos los episodios; `bestSource` prefiere sub 1080p sobre dub 1080p y sub 720p; `nextAvailableEpisode` salta episodios sin fuentes; `isPlayable` false sin fuentes; `formatDuration(0) === "--:--"`, `formatDuration(59) === "0:59"`, `formatDuration(3600) === "1:00:00"`; `searchCatalog("romance", "all", {})` devuelve Romance Dawn y episodios; filtros `pending`/`watched`/`available` se comportan según progreso; `statusLabel` devuelve “En producción”, “En revisión”, “Disponible”.
  - `progress.test.ts`: `continueWatching` null sin progreso; ignora vistos, ≤5000 ms, duración 0 y episodios inexistentes; elige el `updatedAt` más reciente; `resumePositionMs` 0 si visto o ≤5000.
  - `state.test.ts`: crear perfil lo activa y normaliza nombre; nombre vacío lanza o devuelve estado sin cambios (definir: `createProfile` lanza `Error` si nombre trim vacío o >24, test lo verifica); `updateProfile`; `deleteProfile` elimina perfil y su progreso y reasigna activo; `recordProgress` no mezcla perfiles y conserva `watched=true`; `clearProfileProgress` solo afecta al activo.
  - `storage.test.ts`: `loadWebState(null)` y JSON corrupto/schema inválido → estado vacío; round-trip `saveWebState`/`loadWebState`; storage que lanza en `setItem` devuelve false sin lanzar.
  - `assets.test.ts`: los 11 slugs tienen archivo y URL normal/large; slug desconocido → null; `avatarUrl("initial")` null y `"luffy"` → `/avatars/avatar_luffy.webp`.
  - `api.test.ts`: `fetchCatalog` con 200 y catálogo válido lo devuelve; con 401 lanza `UnauthorizedError`; con 500 lanza `CatalogError`; con JSON que no valida lanza `CatalogError`; verifica `credentials: "same-origin"` y `cache: "no-store"`.
- [ ] **Step 2: Ejecutar y ver fallar** `cd web; npx vitest run src/lib`.
- [ ] **Step 3: Implementar** los módulos y scripts. `create/updateProfile` lanzan `Error("Nombre de perfil inválido")` si el nombre trim queda fuera de 1–24; colores validados con `/^#[0-9A-Fa-f]{6}$/`. `sync-assets.mjs` debe funcionar desde `web/` (`process.cwd()` o URL del script para localizar la raíz del repo `..`).
- [ ] **Step 4: Verificar** `cd web; npm test; npm run lint; npm run typecheck; npm run build`; ejecutar `node scripts/sync-assets.mjs` y comprobar que `web/public/covers` tiene 22 archivos, `web/public/avatars` 20, `web/public/fonts/bebas-neue.ttf` y `web/public/icons/icon-192.png` + `icon-512.png`; `node scripts/set-pin.mjs --pin 12345678` imprime hash SHA-256 correcto y secreto de 64 hex.
- [ ] **Step 5: Commit** `git add web && git commit -m "feat: datos, perfiles y progreso local de la web"`.

---

### Task 5: Shell de la app, proveedor de estado, perfiles, inicio y ajustes

**Files:**
- Create: `web/src/app/AppStore.tsx`, `web/src/app/useApp.ts` (re-export del hook; o solo `AppStore.tsx` exportando `AppProvider` y `useApp`)
- Create: `web/src/App.tsx`, `web/src/styles.css` (y hojas parciales en `web/src/styles/` si crece)
- Create: `web/src/components/AppShell.tsx`, `ProfileAvatar.tsx`, `ProfileEditorDialog.tsx`, `SagaCard.tsx`
- Create: `web/src/screens/ProfilesScreen.tsx`, `HomeScreen.tsx`, `SettingsScreen.tsx`, `NotFoundScreen.tsx`
- Create: `web/src/test/render.tsx` (harness RTL con `AppProvider` + `MemoryRouter` o router de prueba)
- Create: `web/src/app/AppStore.test.tsx`, `web/src/screens/ProfilesScreen.test.tsx`, `HomeScreen.test.tsx`, `SettingsScreen.test.tsx`
- Modify: `web/src/main.tsx` (montar `<AppProvider><App /></AppProvider>`)
- Modify: `web/package.json` solo si hace falta

**Interfaces:**
- `AppProvider` / `useApp(): AppContextValue`: `{ catalogStatus: "loading" | "ready" | "error"; catalogError: string | null; catalog: Catalog | null; retryCatalog(): void; state: WebState; activeProfile: Profile | null; createProfile(input: ProfileInput): void; updateProfile(id: string, input: ProfileInput): void; deleteProfile(id: string): void; selectProfile(id: string): void; recordProgress(episodeKey: string, positionMs: number, durationMs: number, watched: boolean): void; clearProgress(): void; logout(): Promise<void> }`.
- `App` exporta `routes: RouteObject[]` y el componente por defecto con `createHashRouter(routes)`; rutas: `/perfiles`, `/`, `/saga/:slug`, `/arco/:slug`, `/ver/:episodeKey`, `/buscar`, `/ajustes`, `*`. Las rutas dentro de `AppShell` exigen perfil activo (`<Navigate to="/perfiles" replace />` si no hay) y catálogo listo (si `loading`: pantalla de carga con marca; si `error`: mensaje + botón “Reintentar” llamando `retryCatalog`).
- `AppProvider` carga `loadWebState(getBrowserStorage())` al iniciar, guarda cambios con `saveWebState` (si falla, aviso discreto una vez), llama `fetchCatalog()` al montar; si captura `UnauthorizedError` hace `window.location.assign("/")`; `retryCatalog` repite la carga. `createProfile/updateProfile/deleteProfile/selectProfile/recordProgress/clearProgress` aplican funciones puras de `state.ts` y persisten. `logout` hace `POST /api/logout` con `credentials: "same-origin"` y luego `window.location.assign("/")`.

- [ ] **Step 1: Escribir tests que fallan**:
  - `AppStore.test.tsx`: catálogo OK → `catalogStatus === "ready"`; fetch falla → `catalogStatus === "error"` y `retryCatalog` vuelve a intentar y pasa a ready; estado inicial desde `localStorage`; `createProfile` activa y persiste; `recordProgress` guarda por perfil; `clearProgress` borra solo el activo.
  - `ProfilesScreen.test.tsx`: sin perfiles muestra “¿Quién está viendo?” y “Añadir perfil”; con perfiles muestra nombre/inicial; abrir “Añadir perfil”, nombre vacío deshabilita guardar, escribir “Amigo” y guardar crea y navega a Inicio (`/`); “Editar perfil” permite renombrar; “Eliminar este perfil” pide confirmación (“Sí, eliminar”) y elimina.
  - `HomeScreen.test.tsx`: sin progreso muestra saga destacada “East Blue” y botón “Ver saga”; con progreso reanudable muestra “CONTINUAR VIENDO”, episodio y enlaces `#/ver/<key>` y `#/arco/<slug>`; las tarjetas de saga usan `/covers/public_saga_east_blue.webp` (y large en hero/detalle), tienen `width`/`height` y las tarjetas `loading="lazy"`.
  - `SettingsScreen.test.tsx`: muestra perfil activo, versión del catálogo, “Borrar progreso” con confirmación llamando `clearProgress`, y “Cerrar sesión” llamando `logout`.
- [ ] **Step 2: Ejecutar y ver fallar** `cd web; npx vitest run src/app src/screens/ProfilesScreen.test.tsx src/screens/HomeScreen.test.tsx src/screens/SettingsScreen.test.tsx`.
- [ ] **Step 3: Implementar** estilos con tokens Nakama (fondo `#07080A`, superficies `#11151B`/`#171C24`, rojo `#E11D2E`, cian `#6EE7F9`, dorado `#F6C453`, texto `#F4F0E8`, muted `#9AA3AF`), Bebas Neue vía `@font-face` desde `/fonts/bebas-neue.ttf` y sans del sistema; sin atributos `style` inline (CSP estricta), foco visible (`:focus-visible`), responsive, `prefers-reduced-motion`. Perfiles: selector/gestor con avatar circular (imagen o inicial con color), diálogo de edición con campos nombre, galería de avatares y paleta de colores, botones Guardar/Cancelar/Eliminar con confirmación. Inicio: barra superior (`NAKAMA`, Buscar, avatar, Ajustes), hero con portada pública grande (si no hay cover, degradado oscuro), sección “Sagas” en grid responsive. Ajustes: perfil actual, borrar progreso, versión/fecha del catálogo, cerrar sesión, nota de datos locales. `NotFoundScreen`: “No encontrado” + enlace a Inicio.
- [ ] **Step 4: Verificar** `cd web; npm test; npm run lint; npm run typecheck; npm run build` → PASS.
- [ ] **Step 5: Commit** `git add web && git commit -m "feat: shell web, perfiles, inicio y ajustes"`.

---

### Task 6: Pantallas de saga, arco y búsqueda

**Files:**
- Create: `web/src/screens/SagaScreen.tsx`, `ArcScreen.tsx`, `SearchScreen.tsx`
- Create: `web/src/components/ArcCard.tsx`, `EpisodeRow.tsx`, `Cover.tsx` (imagen con fallback y srcset)
- Create: `web/src/screens/SagaScreen.test.tsx`, `ArcScreen.test.tsx`, `SearchScreen.test.tsx`
- Modify: `web/src/App.tsx` (registrar rutas `/saga/:slug`, `/arco/:slug`, `/buscar`)

**Interfaces:**
- `SagaScreen`: usa `useParams`, `useApp`; `findSaga`; si no existe `<NotFoundScreen />`; hero con `sagaCoverUrl(slug, true)`/normal, título, descripción, conteos; grid de `ArcCard` (`<Link to={`/arco/${arc.slug}`}>`, título, `${episodeCountLabel} · ${statusLabel}`, sin `<img>`).
- `ArcScreen`: `findArc`; si no existe NotFound; cover = `sagaCoverUrl(saga.slug, true)`; título, saga, estado, conteos, sinopsis; botón principal “Reanudar” (si hay progreso reanudable en el arco, el más reciente) o “Reproducir” (primer episodio `isPlayable`) que enlaza a `#/ver/<episodeKey>`, deshabilitado si no hay episodios reproducibles; lista de `EpisodeRow` (número `01`, título, duración, etiqueta Visto si `watched`, En curso si hay progreso con `positionMs > 0` y no visto, Próximamente si `!isPlayable`; `Próximamente` no enlaza; el resto enlaza a `#/ver/<episodeKey>`).
- `SearchScreen`: input controlado con placeholder “Saga, arco o episodio…”, chips Todo/Pendientes/Vistos/Disponibles, `searchCatalog`; secciones “Sagas”, “Arcos”, “Episodios”; arcos/episodios muestran miniatura de la portada pública de su saga; query vacía muestra texto de ayuda; sin resultados “Sin resultados” + “Prueba con otro arco, episodio o número.”; enlaces de navegación.

- [ ] **Step 1: Escribir tests que fallan**:
  - `SagaScreen.test.tsx`: con `east-blue` muestra hero con `/covers/public_saga_east_blue_large.webp` (o srcset) y 8 tarjetas de arco; cada tarjeta contiene título, conteo y estado pero **ningún `<img>`** (solo texto); clic en “Romance Dawn” navega a `#/arco/romance-dawn`; slug inexistente muestra “No encontrado”.
  - `ArcScreen.test.tsx`: `romance-dawn` usa `/covers/public_saga_east_blue_large.webp` como imagen (no URL de R2), muestra saga “East Blue”, sinopsis y 4 episodios con duración; “Reproducir” enlaza al primer episodio reproducible; con progreso no visto >5 s muestra “Reanudar” al episodio correcto; episodio sin fuentes queda “Próximamente” sin enlace; slug inexistente → “No encontrado”.
  - `SearchScreen.test.tsx`: escribir “romance” muestra “Arcos” con Romance Dawn y “Episodios”; chip “Disponibles” oculta episodios sin fuentes; “Vistos”/“Pendientes” filtran con progreso; query sin coincidencias muestra “Sin resultados”; limpiar input vuelve al texto de ayuda.
- [ ] **Step 2: Ejecutar y ver fallar** `cd web; npx vitest run src/screens/SagaScreen.test.tsx src/screens/ArcScreen.test.tsx src/screens/SearchScreen.test.tsx`.
- [ ] **Step 3: Implementar** las pantallas y componentes; `Cover` renderiza `<img src={normal} srcSet={`${normal} 800w, ${large} 1600w`} sizes=... width={1600} height={900} loading="lazy" decoding="async" alt={...}>` o `fetchPriority="high"` cuando se indique `priority`; si `url` es null pinta un bloque degradado con el título (sin `<img>` roto). Mantener layout de arco en dos columnas escritorio y una móvil.
- [ ] **Step 4: Verificar** `cd web; npm test; npm run lint; npm run typecheck; npm run build` → PASS.
- [ ] **Step 5: Commit** `git add web && git commit -m "feat: pantallas de saga, arco y busqueda web"`.

---

### Task 7: Reproductor HTML5 con fuentes, reanudar, progreso y siguiente

**Files:**
- Create: `web/src/screens/PlayerScreen.tsx`
- Create: `web/src/components/SourcePicker.tsx`
- Create: `web/src/screens/PlayerScreen.test.tsx`
- Modify: `web/src/App.tsx` (registrar ruta `/ver/:episodeKey`)

**Interfaces:**
- `PlayerScreen`: `findEpisode(catalog, episodeKey)`; si no existe `NotFoundScreen`; si `!isPlayable(episode)` mensaje “Próximamente” y enlace al arco; si hay fuentes:
  - Estado `source` inicial `bestSource(episode)`; `SourcePicker` con botones `sourceLabel(source)` y `aria-pressed` en el seleccionado; al cambiar fuente, actualizar `video.src` y conservar la posición actual (aplicar en `loadedmetadata`).
  - `<video ref={...} controls playsInline preload="metadata" poster={sagaCoverUrl(saga.slug, true) ?? undefined} src={source.url} aria-label={`Episodio ${episode.number}: ${episode.title}`}>` con evento `loadedmetadata`: si `progress = activeProfileProgress[episode.episodeKey]` existe, `!progress.watched && progress.positionMs > 5000` y duración finita, fijar `currentTime = Math.min(positionMs/1000, duration * 0.95)`.
  - `timeupdate`: guardar cuando `Math.abs(currentTime - lastSavedSeconds) >= 5` con `recordProgress(key, Math.round(currentTime*1000), Math.round(duration*1000 || 0), false)` y actualizar `lastSavedSeconds`.
  - `pause`, `pagehide`/`visibilitychange` oculto y desmontaje: guardar posición actual con estado `watched` actual (`endedRef.current || progress?.watched === true`).
  - `ended`: marcar `endedRef.current = true`, guardar con `watched = true`, mostrar overlay “Siguiente episodio” (enlace a `#/ver/<nextKey>` si `nextAvailableEpisode` existe) y “Volver al arco” (`#/arco/<arc.slug>`).
  - `error`: si hay siguiente fuente distinta, cambiar a la siguiente y mostrar aviso “Calidad no disponible. Probando <label>…”; si no quedan, mostrar “No se pudo reproducir el episodio.” con enlace al arco.
  - Barra superior: enlace volver al arco, título del episodio, arco/saga, `SourcePicker`, enlace “Siguiente episodio” si existe y no es el último.
- Guardado con `recordProgress` del perfil activo; sin perfil activo la ruta redirige a `/perfiles` (ya cubierto por `AppShell`).

- [ ] **Step 1: Escribir tests que fallan** en `PlayerScreen.test.tsx` (jsdom; mock de `HTMLMediaElement` definiendo `duration`, `currentTime` y `play`/`pause` con `Object.defineProperty`/`vi.spyOn` cuando haga falta):
  - `usa la mejor fuente y muestra el póster de la saga`: `romance-dawn-01` muestra `<video>` con `poster` `/covers/public_saga_east_blue_large.webp` y `src` de la fuente sub 1080p; botones de fuentes con etiquetas Sub ES/Dub ES/calidades y `aria-pressed`.
  - `cambiar de fuente actualiza el src`: click en “Dub ES · 1080p” cambia `video.src`.
  - `reanuda desde el progreso guardado`: con progreso no visto de 60 000 ms y duración 100 s, al disparar `loadedmetadata` `currentTime` queda en 60; con progreso de 99 s se limita a 95.
  - `no reanuda episodios vistos o con menos de 5 s`: `loadedmetadata` mantiene `currentTime` en 0.
  - `guarda progreso cada 5 s y al pausar`: con duración 100, `timeupdate` en 0 → 4.9 no guarda; en 5.1 guarda 5100 ms; `pause` guarda la posición actual.
  - `al terminar marca visto y ofrece siguiente episodio`: `ended` llama `recordProgress(..., true)` y muestra enlace al siguiente episodio (`romance-dawn-02`); si no hay siguiente muestra solo “Volver al arco”.
  - `error de vídeo cambia a la siguiente fuente`: disparar `error` cambia `src` a la siguiente y muestra aviso; si se dispara error en la última fuente muestra “No se pudo reproducir el episodio.” y enlace al arco.
  - `episodio sin fuentes se muestra como Próximamente` (usa un fixture con episodio `available=true, sources=[]`; no hay `<video>`, enlace al arco).
  - `episodio inexistente muestra No encontrado`.
- [ ] **Step 2: Ejecutar y ver fallar** `cd web; npx vitest run src/screens/PlayerScreen.test.tsx`.
- [ ] **Step 3: Implementar** `PlayerScreen` y `SourcePicker`; limpiar listeners en `useEffect`; usar `useRef` para `video`, `lastSavedSeconds`, `endedRef`, `switchingSourceRef`; temporizador de aviso con `setTimeout` limpiado al desmontar; overlay de fin centrado sobre el vídeo con botones/enlaces; estilos del reproductor coherentes con Nakama.
- [ ] **Step 4: Verificar** `cd web; npm test; npm run lint; npm run typecheck; npm run build` → PASS.
- [ ] **Step 5: Commit** `git add web && git commit -m "feat: reproductor web con fuentes, reanudar y siguiente"`.

---

### Task 8: Manifest PWA, HTML sin SEO, documentación y verificación final

**Files:**
- Create: `web/public/manifest.webmanifest`
- Create: `web/README.md`
- Create: `web/src/test/indexHtml.test.ts`
- Modify: `web/index.html` (meta robots, manifest, iconos, theme-color; sin description/OG/Twitter)
- Modify: `README.md`, `docs/ARCHITECTURE.md`, `docs/SETUP.md`, `docs/TESTING.md`, `docs/CHANGELOG.md`, `docs/MEDIA_ASSETS.md`

**Interfaces:**
- `manifest.webmanifest`: `{ "name": "Nakama", "short_name": "Nakama", "start_url": "/", "scope": "/", "display": "standalone", "background_color": "#07080A", "theme_color": "#07080A", "icons": [{ "src": "/icons/icon-192.png", "sizes": "192x192", "type": "image/png" }, { "src": "/icons/icon-512.png", "sizes": "512x512", "type": "image/png" }] }`.
- `index.html`: `<html lang="es">`, `meta robots noindex,nofollow,noarchive`, `theme-color`, `title` Nakama, `manifest`, icono; sin `description`, `keywords`, `og:*`, `twitter:*`, sin service worker.

- [ ] **Step 1: Escribir tests que fallan** `web/src/test/indexHtml.test.ts` (`// @vitest-environment node`): leer `index.html` y `public/manifest.webmanifest`; afirmar que `index.html` incluye `name="robots"` con `noindex`, `manifest.webmanifest`, no incluye `og:`, `twitter:`, `name="description"`, `keywords`, `serviceWorker`; el manifest tiene `name: "Nakama"`, `display: "standalone"`, `start_url: "/"`, iconos 192 y 512.
- [ ] **Step 2: Ejecutar y ver fallar** `cd web; npx vitest run src/test/indexHtml.test.ts`.
- [ ] **Step 3: Implementar** `index.html`, `manifest.webmanifest` y documentación:
  - `web/README.md`: requisitos (Node 20+), `npm install`, `npm run dev` + `wrangler dev` para API local, `npm test`, `npm run lint`, `npm run typecheck`, `npm run build`, `npm run preview:worker`; generar PIN con `node scripts/set-pin.mjs`; configurar secretos con `npx wrangler secret put ACCESS_PIN_HASH` y `SESSION_SECRET`; rotar PIN (nuevo hash + redesplegar; invalida sesiones); desplegar con `npx wrangler deploy` o Workers Builds (root `web`, build `npm ci && npm run build`, deploy `npx wrangler deploy`); límites gratuitos (100k req/día, sin cargos, fallo hasta 00:00 UTC si se supera), noindex y alcance del PIN (no oculta R2/enlaces públicos); mantener `public-catalog.json` publicado en R2 (editor Android o `scripts/publish-catalog.js`).
  - `README.md`: añadir bullet/sección de versión web con PIN y enlace a `web/README.md`.
  - `docs/ARCHITECTURE.md`: sección “Versión web” (Worker, cookie/PIN, rate limit, `/api/catalog`, `public-catalog.json`, SPA y storage, sin service worker).
  - `docs/SETUP.md`: sección “Web (Cloudflare Workers)” con secretos, PIN, despliegue, publicación de `public-catalog.json` y rotación.
  - `docs/TESTING.md`: sección “Web” con checklist (sin cookie no se sirve app/catálogo; PIN incorrecto/429/cookie 30 días; rotar PIN invalida sesión; logout; cabeceras noindex/robots; deep link tras login; catálogo y portadas públicas; arcos solo texto; reproductor, reanudar, siguiente, error de fuente; progreso por perfil; localStorage corrupto; responsive/teclado).
  - `docs/CHANGELOG.md`: sección “Web 1.0.0” con el resumen de la versión web y el catálogo público saneado.
  - `docs/MEDIA_ASSETS.md`: nota de que `web/scripts/sync-assets.mjs` copia portadas públicas, avatares, fuente e iconos desde Android/marca a `web/public/`.
- [ ] **Step 4: Verificación final completa**:
  - `cd server; npm test` → PASS.
  - `node --check scripts/publish-catalog.js` → sin error.
  - `cd web; npm run lint; npm run typecheck; npm test; npm run build` → PASS.
  - `cd web; npm run preview:worker` (o `wrangler dev`) y comprobar con `curl -I` que `X-Robots-Tag` y CSP están presentes, que sin cookie `/` devuelve la puerta, que `POST /api/login` con un PIN de prueba local (usando `web/.dev.vars` temporal, ignorado por Git, con hash de prueba) crea cookie y que `/api/catalog` responde 200 con el catálogo público; detener el proceso y borrar `.dev.vars` de prueba (nunca commitear secretos reales).
  - `git diff --check` y `git status` limpios (sin `.dev.vars`, `dist` ni `node_modules`).
- [ ] **Step 5: Commit** `git add docs web README.md && git commit -m "docs: documenta la version web con PIN y manifiesto PWA"`.

---

### Task 9: Despliegue real y verificación en producción (requiere autorización del usuario)

**Files:**
- No crea archivos de código; usa `web/`, Cloudflare y R2.

**Interfaces:**
- Consumes: `web/wrangler.jsonc`, secretos de Cloudflare, `public-catalog.json` en R2.

- [ ] **Step 1: Publicar `public-catalog.json` en R2** tras desplegar el servidor actualizado (o ejecutar `scripts/publish-catalog.js` con `.env` de R2): verificar `curl -s https://pub-cd22568b56a4438d91ef9f95dc204349.r2.dev/public-catalog.json` devuelve JSON y no contiene `coverKey`/`coverUrl`/`coverLargeUrl`.
- [ ] **Step 2: Autorizar Cloudflare**: pedir al usuario que ejecute `npx wrangler login` (o proporcione `CLOUDFLARE_API_TOKEN` por canal seguro) y que elija el PIN de 8 dígitos (no escribirlo en el chat ni en Git; generarlo con `node scripts/set-pin.mjs` localmente).
- [ ] **Step 3: Configurar secretos** con `npx wrangler secret put ACCESS_PIN_HASH` y `npx wrangler secret put SESSION_SECRET` (sin imprimir valores), y desplegar con `cd web; npm run build; npx wrangler deploy`. Opcional: conectar Workers Builds en el dashboard para despliegues automáticos en push (root `web`).
- [ ] **Step 4: Verificar en producción** con `curl`/navegador: URL `https://nakama-web.<subdominio>.workers.dev`; sin cookie `/` muestra solo la pantalla de PIN; `/api/catalog` sin cookie 401; PIN correcto entra y conserva deep link; PIN incorrecto/429; `X-Robots-Tag: noindex...` y CSP en `/` y `/api/catalog`; `/robots.txt` `Disallow: /`; app carga catálogo real; sagas con portadas públicas; arcos solo texto; detalle de arco con portada de saga; reproducción real de un episodio; progreso y reanudar; siguiente episodio; cerrar sesión vuelve a la puerta y bloquea `/api/catalog`; rotar PIN (si se prueba) invalida cookie anterior.
- [ ] **Step 5: Cierre**: confirmar que no hay secretos en `git status`/`git diff`; hacer push a `main` (`git push origin main`) con todos los commits; informar URL, alcance del PIN, límite de 100k/día y cómo rotar el PIN.

## Self-review del plan

- Cobertura de la spec: catálogo público (Task 1), puerta/sesión/rate limit/headers/noindex/catálogo proxy (Tasks 2–3), datos y assets (Task 4), UI perfiles/inicio/ajustes (Task 5), saga/arco/búsqueda (Task 6), reproductor (Task 7), PWA/manifest/docs/verificación (Task 8), despliegue (Task 9).
- Review Focus: cookie/rotación → Tests Task 2/3; abuso login → Task 3; fallo R2/401 → Tasks 3/4/5; localStorage/perfiles → Tasks 4/5; reproductor/rutas → Tasks 6/7.
- Sin dependencias circulares: Tasks 2→3→4→5→6→7→8→9; cada una deja build y tests pasando.
- Nombres consistentes: `publicCatalog.js`/`public-catalog.json`, `ACCESS_PIN_HASH`, `SESSION_SECRET`, `LOGIN_RATE_LIMITER`, `R2_PUBLIC_BASE`, `nakama.web.v1`, `nakama_session`, `recordProgress`, `sagaCoverUrl`.
