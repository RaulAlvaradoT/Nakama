# Nakama Web pública con PIN compartido — diseño

- Fecha: 2026-12-30
- Estado: propuesta para aprobación
- Ámbito: nueva app web en `web/`, publicación de catálogo público en R2 y documentación. No modifica la app Android.

## Intención y por qué

Se quiere una versión web de Nakama para compartir con amigos, sin coste mensual y sin depender de un servidor propio encendido. La web debe ser pública por URL pero **no abierta a cualquiera**: se entra con un PIN numérico compartido de 8 dígitos, y no debe aparecer en buscadores ni tener SEO.

La web replica el **modo amigos** de Android: catálogo público, portadas públicas de sagas empaquetadas, arcos como tarjetas solo texto y portada de arco = portada de su saga. Perfiles y progreso viven solo en el navegador de cada persona.

El vídeo se reproduce directo desde Pixeldrain (los 705 enlaces actuales son MP4 H.264/AAC con CORS `*` y soporte de rangos), así que el hosting solo sirve archivos estáticos pequeños y la puerta de acceso.

## Objetivos

- Web responsive (móvil, escritorio y navegador de TV) con catálogo, búsqueda, sagas, arcos, reproductor, perfiles locales y progreso local.
- Acceso real con PIN compartido de 8 dígitos validado en el borde (Cloudflare), no en el cliente.
- Coste 0 €: sin plan de pago, sin tarjeta adicional y sin servidor 24/7.
- Sin indexación: cabeceras `noindex`, `robots.txt`, sin sitemap/Open Graph y sin exponer la app sin sesión.
- Catálogo web actualizado al publicar desde el editor Android, sin incluir `coverKey`/`coverUrl`/`coverLargeUrl` personales.
- Poder rotar el PIN invalidando las sesiones existentes.

## No objetivos

- Modo dueño, portadas personales, editor de enlaces, administración o sincronización de perfiles/progreso con la nube.
- Login individual por amigo, cuentas de usuario o revocación por persona (el PIN es compartido).
- Cast local/Google Cast desde la web, descargas offline, notificaciones o apps nativas.
- Dominio propio (se usa subdominio gratuito `*.workers.dev`) ni analítica de terceros.
- Service worker con caché offline en la v1 (dejaría copias de la app accesibles tras cerrar sesión).

## Anti-objetivos

- PIN solo en JavaScript/HTML: se saltaría mirando el código.
- Usar Cloudflare Access/Zero Trust: aunque es gratis hasta 50 usuarios, exige tarjeta en el alta y no ofrece PIN compartido.
- Publicar el catálogo con portadas personales en la web.
- Guardar el PIN, su hash o el secreto de sesión en el repositorio.
- Depender de Railway en tiempo de ejecución de la web.

## Restricciones y datos de partida

- Repo público `RaulAlvaradoT/Nakama`; la app Android ya usa Cloudflare R2 (`onepace-portadas`) y publica `catalog.json` y `version.json`.
- El bucket R2 es público por URL directa; el catálogo actual contiene `coverKey`/`coverUrl`/`coverLargeUrl`. La web no debe usarlos.
- Portadas públicas actuales: 22 WebP en `android/app/src/main/res/drawable-nodpi/public_saga_*.webp` y `public_saga_*_large.webp`.
- Avatares de perfil: WebP en `drawable-nodpi/avatar_*.webp`; iconos de marca: `assets/source/brand/icon-192.png` y `icon-512.png`; fuente de títulos: `android/app/src/main/res/font/bebas_neue.ttf`.
- Cloudflare Workers Free: 100.000 peticiones/día, 10 ms de CPU por invocación, sin coste ni plan de pago. Los recursos estáticos servidos sin invocar Worker son gratuitos e ilimitados, pero al poner la puerta delante con `run_worker_first: true` **todas** las peticiones a la web cuentan para las 100.000 diarias. El vídeo no pasa por Cloudflare.
- El límite diario compartido con Pages Functions/Workers es por cuenta; si se supera, las peticiones fallan hasta el reinicio diario (00:00 UTC) sin generar cargos.

## Enfoques considerados

| Enfoque | Ventajas | Inconvenientes | Decisión |
| --- | --- | --- | --- |
| PIN solo cliente en hosting estático (GitHub Pages/Pages) | Trivial, sin Functions | Cualquiera lee el catálogo/enlaces y salta el PIN; cabeceras `noindex` menos fiables | Descartado |
| Cloudflare Access (Zero Trust) + email OTP | Acceso individual real, 50 usuarios gratis | Pide tarjeta aunque no cobre; no es PIN compartido; más configuración | Descartado para esta petición |
| **Cloudflare Workers con static assets + Worker de puerta** | $0, PIN compartido, bloqueo real de assets y catálogo, cabeceras noindex, sin tarjeta, un solo despliegue | 100.000 peticiones/día compartidas; rate limit aproximado por ubicación | **Elegido** |

Cloudflare Pages con `_middleware` sería equivalente en coste, pero la documentación actual de Cloudflare recomienda Workers para sitios estáticos nuevos; se usa Workers con `assets` y `run_worker_first: true`.

## Arquitectura

```text
Navegador
  ├─ GET / (y assets, catálogo) ──► Worker Nakama (Cloudflare)
  │                                   ├─ sin cookie válida → pantalla PIN (HTML propio, noindex)
  │                                   ├─ /api/login, /api/logout, /robots.txt (públicos)
  │                                   ├─ con cookie → env.ASSETS.fetch() (app React estática)
  │                                   └─ /api/catalog → R2 public-catalog.json (sanitizado)
  └─ <video src="https://pixeldrain.com/api/file/..."> ──► Pixeldrain (directo, sin pasar por Cloudflare)
```

Componentes nuevos:

1. `web/` — SPA React + TypeScript + Vite, con Worker en `web/worker/` y configuración `wrangler.jsonc`.
2. `server/src/r2.js` y `scripts/publish-catalog.js` — publican además `public-catalog.json` sin campos de portadas personales.
3. Documentación en `docs/` y README.

## Puerta de acceso (Worker)

### Secretos y configuración

- `ACCESS_PIN_HASH`: SHA-256 en hexadecimal del PIN de 8 dígitos, guardado como secreto de Cloudflare (`wrangler secret put`). Nunca en Git.
- `SESSION_SECRET`: cadena aleatoria larga (mínimo 32 bytes) para firmar cookies.
- `R2_PUBLIC_BASE`: variable pública en `wrangler.jsonc` (URL pública del bucket R2).
- Helper local `web/scripts/set-pin.mjs` para generar `ACCESS_PIN_HASH` y `SESSION_SECRET`; instrucciones de rotación en `web/README.md` y `docs/SETUP.md`.

### Sesión

- `POST /api/login` con JSON `{ pin }`, cuerpo máximo 1 KB, solo `application/json`.
- Comparación en tiempo constante del SHA-256 del PIN recibido contra `ACCESS_PIN_HASH` (WebCrypto; sin dependencias).
- Si es correcto, `Set-Cookie: nakama_session=<payload>.<firma>; HttpOnly; Secure; SameSite=Lax; Path=/; Max-Age=2592000` (30 días). En desarrollo local por HTTP en `localhost` se omite `Secure`.
- Payload: `{ exp }` con caducidad; firma HMAC-SHA-256 con clave derivada de `SESSION_SECRET` y `ACCESS_PIN_HASH`. Rotar cualquiera de los dos invalida todas las sesiones.
- Verificación: firma válida + `exp` futuro + tiempo constante. Cookie inválida/caducada se trata como no autenticado.
- `POST /api/logout` borra la cookie (`Max-Age=0`) y responde 204.
- `GET /api/session` opcional no necesario; la SPA se apoya en `/api/catalog` para detectar 401.

### Rate limiting

- Binding `RateLimit` de Workers (`ratelimits` en `wrangler.jsonc`) aplicado solo al POST de login, clave por IP (`CF-Connecting-IP`) con límite aproximado de 5 intentos por minuto por ubicación.
- Respuesta 429 con `Retry-After` y mensaje genérico en la pantalla de PIN.
- Suficiente para un PIN de 8 dígitos (10^8 combinaciones) con un grupo pequeño de amigos; es limitación conocida que el binding es aproximado y por ubicación.

### Flujo de peticiones

Orden del Worker (con `run_worker_first: true`):

1. `GET /robots.txt` → `User-agent: *\nDisallow: /\n` (público).
2. `POST /api/login` y `POST /api/logout` → públicos con sus reglas.
3. Cualquier otra petición sin cookie válida:
   - Si es `/api/*` → `401` JSON `{ "error": "unauthorized" }`.
   - Si no es API → `200` con la pantalla de PIN en HTML (cabeceras `no-store` y `noindex`). No se sirve nada de la app ni del catálogo.
4. Con cookie válida:
   - `GET /api/catalog` → descarga `public-catalog.json` de `${R2_PUBLIC_BASE}/public-catalog.json` y lo devuelve con `Cache-Control: no-store`. Si R2 falla → `502` JSON y la app muestra reintento. Subpetición con caché de borde corta (60 s) para no golpear R2 en cada carga.
   - Resto → `env.ASSETS.fetch(request)`.
5. Métodos no permitidos → `405`.

### Pantalla de PIN

- HTML/CSS/JS servido por el Worker con **nonce por request** en CSP (`script-src 'nonce-…'`, `style-src 'nonce-…'`), sin cargar el bundle de la app.
- Estética Nakama: fondo marino oscuro, tipografía Bebas Neue (o fallback si no se incorpora al HTML inline), panel central con título NAKAMA, 8 indicadores de dígito, teclado numérico 0–9 + Borrar + Entrar, foco visible para mando/teclado, botones ≥ 44 px, `inputmode="numeric"`, error con `role="alert"` y bloqueo temporal si 429.
- Al acertar: `location.reload()` conservando la URL original (incluido el hash), de modo que un enlace profundo `#/arco/...` sigue funcionando tras entrar.
- Enlace discreto de ayuda solo si se necesita (“Pide el PIN a quien te compartió el enlace”); sin registro, sin mostrar el PIN ni pistas.
- Accesible por teclado físico, teclado en pantalla móvil y D-pad (los botones son enfocables).

## Sin SEO

Cabeceras aplicadas por el Worker a **todas** las respuestas (incluida la pantalla de PIN y `/robots.txt`):

- `X-Robots-Tag: noindex, nofollow, noarchive, nosnippet, noimageindex`
- `Referrer-Policy: no-referrer`
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `Strict-Transport-Security: max-age=31536000`
- `Permissions-Policy: camera=(), microphone=(), geolocation=(), payment=(), usb=()`
- `Content-Security-Policy` estricta para la app: `default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; media-src https://pixeldrain.com; font-src 'self'; connect-src 'self'; manifest-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'; upgrade-insecure-requests`. La pantalla de PIN usa nonce en `script-src`/`style-src`. La app evita atributos `style` inline (progreso con `<progress>` o clases) para no necesitar `unsafe-inline`.
- `index.html`: `<meta name="robots" content="noindex, nofollow, noarchive">`, sin `description`, `keywords`, Open Graph ni Twitter cards; título `Nakama`.
- `robots.txt` público con `Disallow: /`; sin `sitemap.xml`.
- Previews de Workers desactivados (`preview_urls: false`) y sin enlaces públicos a la URL; el nombre del Worker/subdominio es discreto pero no se considera seguridad.

## Catálogo público

- `toPublicCatalog(catalog)` en `server/src/r2.js` y `scripts/publish-catalog.js`: copia el catálogo eliminando `coverKey`, `coverUrl` y `coverLargeUrl` de sagas y arcos. Conserva `version`, `generatedAt` y todos los campos necesarios para navegar y reproducir (incluidas `sources`).
- Se sube `public-catalog.json` a R2 con `Cache-Control: public, max-age=60`. `catalog.json` y `version.json` no cambian para Android.
- La respuesta de `POST /api/v1/admin/publish-catalog` mantiene su forma actual; puede añadir `publicBytes` opcional.
- Migración: tras desplegar el servidor actualizado, publicar una vez desde el editor Android o ejecutar `scripts/publish-catalog.js` para crear `public-catalog.json` antes de abrir la web.
- El catálogo de la web se valida con Zod al recibirlo; los tipos TS se derivan del schema.

## App web (`web/`)

### Stack y estructura

- Vite + React + TypeScript estricto; React Router con `createHashRouter` (rutas hash para no depender de rewrites del servidor y conservar enlaces profundos tras el login).
- Zod para validar catálogo y datos de `localStorage`.
- Sin librería de UI pesada; CSS propio con tokens de diseño inspirados en Android (paleta `#07080A`, `#11151B`, `#E11D2E`, `#6EE7F9`, `#F6C453`, `#F4F0E8`; Bebas Neue para títulos y sans del sistema para cuerpo, máximo dos familias, `font-display: swap`).
- `web/scripts/sync-assets.mjs` copia al build desde Android los `public_saga_*.webp`, `avatar_*.webp` y `bebas_neue.ttf` a `web/public/` (carpeta generada e ignorada por Git), para no duplicar binarios en el repo.
- Iconos PWA: copiar `assets/source/brand/icon-192.png` y `icon-512.png` a `web/public/icons/`.
- Manifest PWA (`manifest.webmanifest`) con nombre Nakama, `theme_color` `#07080A`, `display: standalone`, iconos; **sin service worker** en v1.

### Rutas

| Ruta hash | Pantalla |
| --- | --- |
| `#/` | Inicio |
| `#/perfiles` | Selector/gestor de perfiles locales |
| `#/saga/:slug` | Detalle de saga y cuadrícula de arcos |
| `#/arco/:slug` | Detalle de arco y lista de episodios |
| `#/ver/:episodeKey` | Reproductor |
| `#/buscar` | Búsqueda y filtros |
| `#/ajustes` | Perfil actual, borrar progreso, versión de catálogo, cerrar sesión, créditos simples |

Ruta desconocida o slug inexistente: estado “No encontrado” con enlace a Inicio.

### Pantallas y comportamiento

- **Entrada**: tras validar cookie, si no hay perfil activo se muestra selector “¿Quién está viendo?” con perfiles locales y “Añadir perfil” (nombre, avatar de la galería o inicial con color). Crear, editar y eliminar con confirmación.
- **Inicio**: barra superior con marca, Buscar, avatar (cambiar perfil) y Ajustes. Hero a sangre: si hay progreso reanudable muestra episodio/arco y botones “Reanudar” y “Ver arco”; si no, saga destacada con “Ver saga”. Debajo, sección de sagas en cuadrícula responsive (3 columnas escritorio/TV, 2 tablet, 1 móvil) con portada pública, título y conteos.
- **Saga**: hero con `public_saga_<slug>_large.webp` (srcset con la normal), botón volver, título, descripción y conteos. Arcos como **tarjetas solo texto** (título, “N episodios”, estado) con hover/focus/active claros; sin imagen ni hueco. La tarjeta navega al arco.
- **Arco**: layout de dos columnas en escritorio/TV (imagen + detalle a la derecha, episodios debajo o al lado) y una columna en móvil. La imagen es la portada pública de la saga del arco. Muestra saga, título, estado, conteos, sinopsis, botón “Reproducir”/“Reanudar” y lista de episodios con número, título, duración, estado (Visto / En curso / Próximamente). Episodios sin fuentes: deshabilitados con “Próximamente”.
- **Búsqueda**: campo de texto y filtros Todo / Pendientes / Vistos / Disponibles; resultados agrupados en Sagas, Arcos y Episodios; estados vacíos claros. Los arcos en resultados usan la portada de su saga como miniatura.
- **Reproductor**:
  - `<video controls playsinline preload="metadata">` con `poster` = portada pública de la saga en grande; barra superior propia con volver, título del episodio, arco/saga, selector de fuente y botón “Siguiente episodio”.
  - Selección de fuente: opciones `versionLabel · quality` agrupadas (Sub ES / Dub ES, 1080p/720p/480p); por defecto la mejor según Android (sub preferido, luego 1080p → 720p → 480p).
  - Reanudar: si hay progreso no visto y `positionMs > 5000`, buscar en `loadedmetadata` (sin superar el 95 % de la duración). Guardar progreso cada 5 s durante `timeupdate`, al pausar, al terminar y en `pagehide`/`visibilitychange`.
  - `ended` marca `watched = true`; si ya estaba visto y se repite, sigue visto. Al terminar muestra overlay con “Siguiente episodio” y “Volver al arco” (sin avance automático).
  - Error de vídeo: si hay otra fuente, cambiar automáticamente a la siguiente y avisar; si no, mensaje claro con enlace al arco.
  - Episodio inexistente o sin fuentes: mensaje y enlace de vuelta.
- **Ajustes**: perfil actual/cambiar, borrar progreso del perfil (con confirmación), versión y fecha del catálogo, cerrar sesión (`POST /api/logout` → `/`), nota de que los datos se guardan solo en este dispositivo.

### Datos locales

- Clave versionada `nakama.web.v1` en `localStorage`: `{ profiles: Profile[], activeProfileId, progress: Record<profileId, Record<episodeKey, ProgressItem>> }`.
- Perfil: `id`, `displayName`, `avatarKey` (inicial o clave de avatar existente), `color`.
- Progreso: `positionMs`, `durationMs`, `watched`, `updatedAt`.
- Toda lectura de `localStorage` se valida con Zod; si está corrupta o no hay almacenamiento, se usa estado en memoria y se avisa una vez, sin romper la app.
- “Continuar viendo”: el progreso más reciente con `!watched && positionMs > 5000 && durationMs > 0` (misma regla que Android).
- Eliminar perfil elimina también su progreso.

### Accesibilidad y rendimiento

- HTML semántico, foco visible, navegación completa por teclado/D-pad, etiquetas en formularios, contraste AA, `prefers-reduced-motion`.
- Imágenes con `width`/`height`, hero con `fetchpriority="high"`, tarjetas con `loading="lazy"`, `decoding="async"`, srcset para portadas.
- Objetivos CWV: LCP < 2.5 s, INP < 200 ms, CLS < 0.1; JS mínimo; fuentes locales con `font-display: swap` y preload solo de Bebas Neue.

## Despliegue y operación

- Proyecto Cloudflare Worker `nakama-web` con `assets.directory = "./dist"`, `run_worker_first = true`, `not_found_handling = "single-page-application"`, `workers_dev = true`, `preview_urls = false`.
- Despliegue desde Git (Workers Builds: root `web`, build `npm ci && npm run build`, deploy `npx wrangler deploy`) o manual con `wrangler deploy`. La cuenta de Cloudflare la autoriza el usuario; no se guardan tokens en el repo.
- Secretos con `wrangler secret put ACCESS_PIN_HASH` y `wrangler secret put SESSION_SECRET` (o dashboard).
- URL gratuita `https://nakama-web.<subdominio-cuenta>.workers.dev`; no se compra dominio.
- Scripts de `web/package.json`: `dev` (Vite con proxy `/api` al Worker local), `build`, `preview:worker` (build + `wrangler dev` para probar la puerta completa), `test`, `lint`, `typecheck`.
- Coste: $0 (Workers Free 100k req/día, R2 free tier existente, vídeo directo de Pixeldrain). Sin cargos automáticos; al superar 100k/día el Worker devuelve error hasta el reinicio diario.

## Seguridad, privacidad y riesgos

- La puerta protege la app, el catálogo web y las portadas públicas. **No oculta** el `catalog.json` ni los enlaces de vídeo que ya son públicos en R2/GitHub; eso queda fuera de alcance.
- El PIN compartido no identifica personas ni permite revocar a un amigo concreto; si se filtra, se rota el PIN y se invalidan todas las sesiones.
- Sin service worker no quedan copias offline de la app; el catálogo se pide con `no-store` y no se cachea en el navegador.
- Riesgos aceptados: dependencia de Pixeldrain y de sus límites; límite diario de Workers; rate limit aproximado; navegadores móviles pueden requerir toque para iniciar reproducción; iOS usa su reproductor nativo a pantalla completa.

## Pruebas previstas

- Unitarias (Vitest) de lógica pura: selectores de catálogo, mejor fuente, siguiente episodio, búsqueda/filtros, continuar viendo, storage con Zod y datos corruptos.
- Unitarias del Worker (sin red): firma/verificación de cookie y caducidad, PIN correcto/incorrecto, cabeceras de seguridad y `X-Robots-Tag`, bloqueo de assets y API sin cookie, `/robots.txt` y pantalla PIN públicas, rate limit 429, logout, `/api/catalog` con R2 simulado (200/401/502).
- Componentes/UI (Vitest + Testing Library): pantalla de PIN (submit deshabilitado hasta 8 dígitos, error, 429), navegación hash, tarjetas de arco solo texto, detalle de arco con portada de saga, búsqueda, reproductor (selección de fuente, reanudar, guardar progreso).
- Manual con `wrangler dev` y navegador: login PIN, deep link tras login, cerrar sesión, rotar PIN invalida sesión, recarga, catálogo real de R2, reproducción real de un episodio, progreso persiste, responsive móvil/escritorio, teclado/D-pad, cabeceras con `curl -I` y comprobación de que sin cookie no se sirve JS/catálogo/portadas.
- Build y lint: `npm run lint`, `npm run typecheck`, `npm test`, `npm run build`.

## Documentación y entrega

- `web/README.md`: desarrollo, variables/secretos, generar PIN, rotar PIN, despliegue, límites.
- `docs/ARCHITECTURE.md`, `docs/SETUP.md`, `docs/TESTING.md`, `docs/CHANGELOG.md` y `README.md`: sección web, flujo de PIN, publicación de `public-catalog.json`, checklist de pruebas y URL.
- Sin bump de versión Android; changelog con sección “Web 1.0.0”.
- Commits atómicos (`feat`, `docs`) y push a `main` al completar, según costumbre del repo.

## Decisiones abiertas para el plan

- Nombre del Worker/subdominio (propuesta por defecto: `nakama-web`).
- Autorización inicial de Cloudflare y conexión de Workers Builds: requiere acción del usuario en el dashboard o `wrangler login`; el resto es automatizable.
