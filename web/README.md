# Nakama Web

Versión web pública de Nakama para ver One Pace desde el navegador (móvil, escritorio o navegador de TV). Replica el modo amigos de Android: portadas públicas de sagas, arcos como tarjetas solo texto, portada de arco = portada de su saga, perfiles y progreso guardados solo en el dispositivo.

El acceso está protegido con un **PIN compartido de 8 dígitos** validado en un Cloudflare Worker. La web no aparece en buscadores (`noindex` + `robots.txt`) y no incluye modo dueño, editor, sincronización ni service worker offline.

## Requisitos

- Node.js 20 o superior y npm.
- Cuenta de Cloudflare con Workers activados (el plan Free es suficiente; no requiere plan de pago).
- Acceso a publicación en R2 para `public-catalog.json` (editor Android o `scripts/publish-catalog.js`).
- Wrangler se instala como dependencia de desarrollo (`npx wrangler ...`).

## Desarrollo

```bash
cd web
npm install
```

Para desarrollo con recarga:

```bash
# Terminal 1: Worker local (API/puerta) en http://127.0.0.1:8787
npx wrangler dev --port 8787

# Terminal 2: Vite en http://localhost:5173 con proxy /api al Worker
npm run dev
```

`npm run dev` ejecuta antes `sync-assets`, que copia a `web/public/` las portadas públicas, avatares, la fuente Bebas Neue y los iconos desde Android/marca. Esas carpetas se ignoran en Git.

Para probar la puerta completa (Worker sirviendo `dist/`):

```bash
npm run preview:worker
# abrir http://127.0.0.1:8787
```

Secretos locales para `wrangler dev`: crea `web/.dev.vars` (ignorado por Git, **nunca lo commitees**) con:

```env
ACCESS_PIN_HASH=<sha256 hex del PIN>
SESSION_SECRET=<64 hex aleatorios>
```

Genera ambos valores con:

```bash
node scripts/set-pin.mjs
# o, solo para pruebas locales:
node scripts/set-pin.mjs --pin 12345678
```

No uses el PIN real en el historial de shell ni en archivos versionados.

## Verificación

```bash
npm run lint
npm run typecheck
npm test
npm run build
```

El build queda en `web/dist/` (ignorado por Git).

## Secretos y PIN

- `ACCESS_PIN_HASH`: SHA-256 en hexadecimal del PIN numérico de 8 dígitos. Se configura como secreto de Cloudflare.
- `SESSION_SECRET`: secreto aleatorio largo para firmar las cookies de sesión.
- `R2_PUBLIC_BASE`: variable pública en `wrangler.jsonc` (URL pública del bucket R2).

Configuración de secretos en Cloudflare (desde `web/`):

```bash
npx wrangler secret put ACCESS_PIN_HASH
npx wrangler secret put SESSION_SECRET
```

También pueden fijarse desde el dashboard del Worker. Si faltan o son inválidos (`ACCESS_PIN_HASH` no es SHA-256 hex de 64 caracteres o `SESSION_SECRET` tiene menos de 32 caracteres), el Worker falla cerrado: responde `500` JSON `{"error":"server_misconfigured"}` con cabeceras de seguridad en todas las rutas, sin servir la app, el catálogo ni la puerta.

**Rotar el PIN:** genera un hash nuevo y un `SESSION_SECRET` nuevo, actualiza ambos secretos y vuelve a desplegar (o reinicia el Worker). Cambiar cualquiera de los dos invalida todas las cookies de sesión existentes; los amigos tendrán que introducir el PIN nuevo.

**Qué protege el PIN:** la puerta bloquea la app, el catálogo web y las portadas públicas antes de servirlos. No oculta `catalog.json` ni los enlaces de vídeo de Pixeldrain, que ya son públicos en R2/GitHub si alguien conoce la URL. Es un PIN compartido: si se filtra, se rota y se reenvía a los amigos.

**Sesión:** cookie `nakama_session` `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, `Max-Age=2592000` (30 días). En HTTP local (`localhost`/`127.0.0.1`) se omite `Secure`. El login limita a 5 intentos por minuto por IP con el binding `LOGIN_RATE_LIMITER`.

**Cabeceras:** todas las respuestas llevan `X-Robots-Tag: noindex, nofollow, noarchive, nosnippet, noimageindex`, `Referrer-Policy: no-referrer`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, HSTS, `Permissions-Policy` cerrada y CSP estricta. `/robots.txt` responde `Disallow: /`. Los previews de Workers están desactivados (`preview_urls: false`).

## Catálogo público

La web consume `/api/catalog` (solo con sesión válida). El Worker descarga `${R2_PUBLIC_BASE}/public-catalog.json` y lo devuelve con `Cache-Control: no-store`.

`public-catalog.json` se genera al publicar el catálogo desde el editor Android (**Publicar catálogo en R2**) o ejecutando:

```bash
cd scripts
npm run publish-catalog
```

El archivo se sube a R2 con `Cache-Control: public, max-age=60` y **sin** `coverKey`, `coverUrl` ni `coverLargeUrl` en sagas/arcos. `catalog.json` y `version.json` no cambian para Android. Si `public-catalog.json` falta o R2 falla, `/api/catalog` responde 502 y la web muestra error con reintento.

## Despliegue

Compilación y despliegue manual:

```bash
cd web
npm run build
npx wrangler deploy
```

El dominio de producción es **https://nakama.raulalvaradot.com**; `wrangler.jsonc` lo declara como `custom_domain` en la zona `raulalvaradot.com` (Cloudflare crea el registro DNS y el certificado). También sigue disponible la URL gratuita `https://nakama-web.<subdominio-cuenta>.workers.dev`. No se requiere dominio propio adicional.

Despliegue automático con **Workers Builds**: conecta el repositorio `RaulAlvaradoT/Nakama` en Cloudflare, define:

- Root directory: `web`
- Build command: `npm ci && npm run build`
- Deploy command: `npx wrangler deploy`

Después configura los secretos `ACCESS_PIN_HASH` y `SESSION_SECRET` en el Worker. No se guardan tokens de Cloudflare en el repositorio.

### Límites gratuitos

- Workers Free: 100.000 peticiones al día por cuenta. Como la puerta usa `run_worker_first: true`, **todas** las peticiones a la web (HTML, JS, CSS, portadas y `/api/catalog`) cuentan para ese límite.
- El vídeo se carga directo desde Pixeldrain y no pasa por Cloudflare, así que no cuenta.
- Si se supera el límite diario, las peticiones fallan hasta el reinicio diario (00:00 UTC); no hay cargos automáticos.
- R2: el catálogo y las portadas personales existentes siguen en el plan gratuito de R2; la web no usa portadas personales.

## Estructura

```text
web/
  worker/          Worker: puerta PIN, sesión, login/logout, rate limit, /api/catalog
  src/             SPA React + TypeScript + Vite
    types/         Schema Zod del catálogo
    lib/           Selectores, progreso, perfiles, storage, assets, API
    app/           AppProvider, contexto y rutas
    components/    UI reutilizable
    screens/       Perfiles, Inicio, Saga, Arco, Buscar, Reproductor, Ajustes
    styles/        Tokens y estilos
  scripts/         sync-assets.mjs y set-pin.mjs
  public/          manifest.webmanifest + copias generadas (ignoradas en Git)
  wrangler.jsonc   Configuración de Cloudflare Workers
```

## Pruebas automáticas

- `src/lib/*.test.ts`: schema, selectores, fuente preferida, búsqueda, progreso, perfiles, storage y assets.
- `worker/*.test.ts`: PIN, cookies firmadas, caducidad, rotación, login/logout, rate limit, puerta, cabeceras, proxy de catálogo y R2 caído.
- `src/**/*.test.tsx`: proveedor, perfiles, inicio, ajustes, saga, arco, búsqueda y reproductor (reanudar, progreso, fin, fallback de fuentes).
- `src/test/indexHtml.test.ts`: `index.html` sin SEO y manifest PWA.

Los checklist manuales completos están en `docs/TESTING.md`.
