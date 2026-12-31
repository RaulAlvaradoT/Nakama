# Arquitectura de Nakama

## Vista general

```text
Android (Kotlin / Jetpack Compose)
  MainActivity
    └─ NakamaTheme
       └─ NakamaRoot
          ├─ Selector y editor de perfiles
          └─ NavHost
             ├─ home
             ├─ saga/{slug}
             ├─ arc/{slug}
             ├─ player/{key}
             ├─ search
             ├─ settings
             └─ admin

Backend (Node / Express) en Railway
  ├─ API /api/v1/*
  └─ PostgreSQL: sagas -> arcs -> episodes -> sources

Cloudflare R2
  ├─ catalog.json / public-catalog.json / version.json
  └─ Portadas/{KEY}.webp y Portadas/1920/{KEY}.webp

Web pública (Cloudflare Workers static assets + Worker)
  ├─ Puerta PIN (cookie firmada + rate limit)
  ├─ SPA React/Vite: perfiles y progreso en localStorage
  └─ /api/catalog -> R2 public-catalog.json

GitHub Releases
  └─ Nakama-<versión>.apk (actualizaciones en la app)
```

## Android

### Organización del código

```text
data/
  Models.kt              DTOs de la API y de GitHub
  NakamaApi.kt           Interfaz Retrofit y ApiClient
  CatalogExtensions.kt   Helpers de catálogo, portadas y conteos
  CatalogRepository.kt   Carga local + catálogo estático en R2
  CoverPreloader.kt      Precarga de portadas en caché de disco
  ProfileStore.kt        Preferencias y caché de perfiles
  ProgressRepository.kt  Room + sincronización de progreso
  ServerStatusRepository.kt  Comprobación manual de /health
  UpdateRepository.kt    Comprobación, descarga e instalación de APK
  LocalCast.kt           Servidor/cliente de cast local Nakama (UDP + HTTP)
  GoogleCastManager.kt   Integración Google Cast (Chromecast / Google TV)
ui/
  NakamaRoot.kt          Navegación principal
  NakamaViewModel.kt     Estado de la aplicación
  HomeScreen.kt / SagaScreen.kt / ArcScreen.kt
  PlayerScreen.kt        Reproductor y controles
  PlayerSeaSlider.kt     Barra del mar
  SourceChip.kt          Selector de fuente
  SettingsScreen.kt      Ajustes, sincronización y actualizaciones
  CoverViewer.kt         Visor de portadas a pantalla completa
  CoverPress.kt          Detección de pulsación corta/larga en tarjetas
  CastUi.kt              Selector de dispositivos y mando de cast
  Components.kt          Navegación, botones y avisos
  CoverComponents.kt     Portadas y placeholders
  ProfileComponents.kt   Avatares de perfil
```

### Entrada y navegación

- `MainActivity` detecta TV o móvil con `UiModeManager`/Leanback y aplica edge-to-edge.
- `NakamaRoot` mantiene el `NavHost` y el estado de edición de perfiles.
- Al arrancar se cargan primero los perfiles cacheados y el último perfil usado; si no hay, se muestra el selector.
- Las rutas usan Navigation Compose. El reproductor es una ruta independiente por `episodeKey`.
- `NavigationGate` evita dobles navegaciones por pulsaciones rápidas en TV.

### Estado y persistencia

`NakamaViewModel` expone un único `UiState` con catálogo, perfiles, progreso, estado del servidor y estado de actualizaciones.

- **DataStore** (`ProfileStore`): modo dueño, último perfil, perfiles de dueño y de amigos, calidad, subtítulos y última sincronización.
- **Room** (`ProgressEntity`): progreso local por perfil y episodio con marca `dirty`.
- **Archivo** (`filesDir/catalog.json`): último catálogo remoto.
- **Asset** (`assets/catalog.seed.json`): catálogo offline inicial.
- **Coil** (`cacheDir/cover_cache`): caché de disco de portadas (128 MB).
- La sincronización de perfiles y progreso se limita a una vez al día; **Sincronizar ahora** en Ajustes la fuerza.

### Catálogo

- `CatalogRepository` lee primero el catálogo local y comprueba `version.json` en R2. Solo descarga `catalog.json` si cambió la versión y es más nuevo que el local.
- Si R2 falla, se usa la API de Railway. **Actualizar catálogo** siempre consulta la API para traer cambios del editor al instante.
- Las portadas se resuelven con `coverFor(large)` y `ArcDto.coverFor(large, saga)` añadiendo `?v=<versión>` para invalidar cachés. En modo amigos (`CatalogCache.showCovers == false`) las sagas usan los recursos públicos `public_saga_*` empaquetados y `CoverPreloader` no descarga nada de R2; en modo dueño se usan las portadas personales de R2.
- En modo amigos, las tarjetas de arco son solo texto y la portada de un arco es la portada pública de su saga. En modo dueño se conservan las portadas personales de arco con respaldo a la portada de su saga.
- `CoverPreloader` precarga las portadas de tarjeta solo en modo dueño.
- Cada episodio incluye `animeEpisodes` (episodios del anime original que adapta, importado del watch de One Pace); se muestra con un icono de TV en la fila de episodios y en el panel de detalle del episodio.

### Modo amigos y modo dueño

- La app arranca en **modo amigos**: portadas públicas de sagas incluidas en la app, arcos como tarjetas solo texto, sin portadas personales ni visor de portadas y con perfiles/progreso guardados solo en el dispositivo.
- **Ajustes > Modo dueño** (o el botón **Modo dueño** del selector de perfiles) abre una pantalla con teclado numérico para introducir el PIN del editor.
- Al validar el PIN contra `admin/login`, se activa el modo dueño: `CatalogCache.showCovers = true`, se cargan los perfiles sincronizados y se pueden ver las portadas personales. El modo queda guardado en DataStore hasta pulsar **Volver a modo amigos**.
- Los perfiles de amigos usan slugs `local-*`, se guardan en DataStore y su progreso vive solo en Room; nunca se envían a la API.
- `scripts/publish-catalog.js` publica la copia estática en R2.

### Perfiles

- `ProfileDto` contiene `slug`, `displayName`, `avatarKey` y `color`.
- `ProfileAvatarKeys` incluye el avatar inicial y 20 personajes.
- El editor permite crear, renombrar, cambiar avatar y eliminar con confirmación.
- El backend genera un slug único y asigna color automáticamente.

### Inicio, sagas y arcos

- Inicio: hero a sangre, 3 columnas de sagas en TV, 2 en móvil horizontal y 1 en móvil vertical.
- Sagas: portada a sangre hasta arriba, botón de volver flotante y cuadrícula de arcos.
- Arcos en modo amigos: tarjetas solo texto (título, episodios y estado) con borde e indicador de foco; la portada del arco es la de su saga.
- Arcos en modo dueño: tarjetas con portada personal y visor de portada al mantener pulsado.
- Arcos en TV/landscape: lista de episodios a la izquierda y detalle con portada y sinopsis a la derecha.
- Arcos en móvil vertical: detalle, sinopsis y lista de episodios en un solo scroll.
- La fila de cada episodio y el detalle del episodio seleccionado muestran un icono de TV junto a los episodios del anime original que adapta (`animeEpisodes`) cuando el dato existe.
- Mantener pulsada una tarjeta de saga (y de arco en modo dueño) abre `FullscreenCover` con la portada grande; en TV se detecta la pulsación larga de OK y se muestra el aviso “MANTÉN: PORTADA”.

### Reproductor

`PlayerScreen` usa ExoPlayer/Media3:

- Muestra la portada del arco hasta el primer frame.
- OK = pausa/play; al reanudar se ocultan controles y degradado al instante.
- Izquierda/derecha = salto acumulativo de 10 s; mantener = salto continuo.
- Opciones del mando en TV cambia la fuente; en móvil el chip abre la lista.
- Barra de progreso con olas y barco; en móvil, toques simples/múltiples controlan UI y saltos.
- La orientación horizontal se mantiene al pasar al siguiente episodio.

### Cast

- **Fire TV / Android TV con Nakama (red local):**
  - En TV, `LocalCastServer` arranca con la app (`NakamaApplication`): escucha descubrimiento UDP en el puerto `47778` y peticiones HTTP en `47777`.
  - En móvil, `LocalCastClient` descubre dispositivos con un broadcast `{"type":"nakama.discover"}`, envía `POST /cast/start` con episodio, fuente y posición, y controla con `POST /cast/control` (`play`, `pause`, `seek`, `next`, `stop`).
  - `NakamaViewModel` recibe `CastStartEvent`, lo guarda en `UiState.castRequest` y `NakamaRoot` navega al reproductor; `PlayerScreen` aplica fuente/posición y responde a los controles.
  - El móvil consulta `GET /cast/state` cada 600 ms y muestra un mando con pausa, ±10 s, siguiente y detener.
- **Google Cast (Chromecast / Google TV):**
  - `GoogleCastManager` (solo se inicializa en móvil) usa `play-services-cast-framework` con `CastOptionsProvider` y el receptor por defecto `CC1AD845`.
  - Descubre rutas con `MediaRouter`, conecta con `CastSession`/`RemoteMediaClient` y carga el vídeo con `MediaLoadRequestData`.
  - Funciona con formatos compatibles con el receptor por defecto (normalmente MP4/HLS); no funciona en Fire TV. Para MKV, subtítulos embebidos o paridad total haría falta un Web Receiver propio.
- La app usa tráfico local HTTP para el cast Nakama (`usesCleartextTraffic=true`) y pide permisos de estado WiFi/multicast para el descubrimiento.

### Actualizaciones integradas

- `UpdateRepository` consulta `GET https://api.github.com/repos/RaulAlvaradoT/Nakama/releases/latest`.
- Compara la etiqueta de la release (`vX.Y.Z`) con `BuildConfig.VERSION_NAME`.
- Descarga el APK del asset de la release a `filesDir/updates`, verifica el `digest` SHA-256 que publica GitHub, valida que el paquete sea Nakama y que tenga un `versionCode` mayor.
- Abre el instalador de Android mediante `FileProvider`; si falta el permiso de instalación de apps desconocidas, abre los ajustes correspondientes.
- La sección **Ajustes > Actualizaciones** muestra la versión instalada, busca novedades, descarga con progreso y lanza la instalación.
- La app comprueba novedades automáticamente como máximo una vez al día y muestra un punto dorado discreto en el icono de Ajustes de Inicio cuando hay actualización.
- El repositorio debe ser público para que GitHub Releases se pueda descargar sin credenciales.

## Web pública

- Carpeta `web/`: SPA React + TypeScript + Vite servida por un Cloudflare Worker con static assets (`run_worker_first: true`). El despliegue es gratuito (Workers Free, 100.000 peticiones/día). El vídeo se reproduce a través de un proxy pequeño en Vercel (`stream-proxy/`) porque Pixeldrain bloquea hotlinking desde navegadores y Workers; el vídeo no pasa por Cloudflare.
- **Puerta PIN (`web/worker/`)**: `ACCESS_PIN_HASH` (SHA-256 hex de 64 caracteres del PIN de 8 dígitos) y `SESSION_SECRET` (mínimo 32 caracteres) son secretos de Cloudflare; nunca están en Git. Si faltan o son inválidos, el Worker responde `500` JSON `server_misconfigured` con cabeceras de seguridad en todas las rutas (falla cerrado). El login (`POST /api/login`) valida en tiempo constante, crea una cookie `nakama_session` firmada con HMAC (`HttpOnly`, `Secure`, `SameSite=Lax`, 30 días; `Secure` se omite en HTTP local) y aplica rate limit de 5 intentos/minuto por IP con el binding `LOGIN_RATE_LIMITER`. Rotar cualquiera de los dos secretos invalida las sesiones.
- **Rutas protegidas**: sin cookie válida, `/api/*` responde 401 JSON y el resto devuelve la pantalla de PIN autogenerada (HTML/CSS/JS con nonce por request). Con cookie, `/api/catalog` descarga `public-catalog.json` de R2 y el resto se sirve con `env.ASSETS.fetch`.
- **Proxy de vídeo (`stream-proxy/`)**: Vercel Function Node.js (`api/stream/[id].js` → `/api/stream/<fileId>`) que reenvía `Range` a Pixeldrain y devuelve 200/206/416 con CORS limitado a `https://nakama.raulalvaradot.com`, `https://nakama-web.ingraulalvarado.workers.dev` y localhost de desarrollo. `web/shared/stream.ts` fija `STREAM_PROXY_BASE=https://stream-proxy-ten.vercel.app`; el reproductor usa `<video crossOrigin="anonymous">` y el Worker permite `media-src 'self' https://stream-proxy-ten.vercel.app` en la CSP. Plan Hobby gratuito (límite de transferencia mensual).
- **Sin SEO**: todas las respuestas llevan `X-Robots-Tag: noindex, nofollow, noarchive, nosnippet, noimageindex`, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY`, HSTS, `Permissions-Policy` cerrada y CSP estricta; la app no usa atributos `style` inline. `robots.txt` responde `Disallow: /`; no hay sitemap, Open Graph ni Twitter cards; previews de Workers desactivados.
- **SPA (`web/src/`)**: rutas hash (`#/perfiles`, `#/`, `#/saga/:slug`, `#/arco/:slug`, `#/ver/:episodeKey`, `#/buscar`, `#/ajustes`); catálogo validado con Zod; portadas públicas copiadas por `web/scripts/sync-assets.mjs`; arcos solo texto y portada de arco = portada pública de su saga; `EpisodeRow` y el detalle del episodio seleccionado en `ArcScreen` muestran icono de TV + `animeEpisodes`; reproductor HTML5 con selector de fuentes, reanudar, guardado cada 5 s/pausa/fin/página oculta, `ended` marca visto y ofrece siguiente episodio, error de vídeo prueba la siguiente fuente.
- **Datos locales**: `localStorage` clave `nakama.web.v1` con perfiles y progreso por perfil; sin sincronización ni modo dueño/editor. Sin service worker para no dejar copias offline detrás del PIN.
- **Catálogo público**: `server/src/publicCatalog.js` (`toPublicCatalog`) elimina `coverKey`, `coverUrl` y `coverLargeUrl`; `server/src/r2.js` y `scripts/publish-catalog.js` suben `public-catalog.json` (cache 60 s). `catalog.json` y `version.json` siguen igual para Android.
- **Límites**: PIN compartido sin revocación individual; el catálogo de R2 y los enlaces de vídeo siguen siendo públicos por URL directa; la puerta protege la web, no esos datos.

## Backend

- `src/index.js`: middlewares, rate limit, rutas y arranque.
- `src/routes/catalog.js`: catálogo y versión.
- `src/routes/profiles.js`: CRUD de perfiles.
- `src/routes/progress.js`: progreso y borrado.
- `src/routes/admin.js`: login con PIN, episodios, fuentes, portadas y publicación del catálogo.
- `src/security.js`: hash y verificación del PIN del editor.
- `src/r2.js`: subida de `catalog.json`, `public-catalog.json` (sin portadas personales) y `version.json` a R2 mediante S3.
- `src/publicCatalog.js`: saneado del catálogo para la web (`toPublicCatalog`).
- `src/catalog.js`: consultas SQL, agrupación y caché por versión.
- `src/seed.js`: importa `data/catalog.seed.json` si la base está vacía.

### Base de datos

Tablas: `sagas`, `arcs`, `episodes`, `sources`, `profiles`, `progress`, `settings`.

- `episodes.episode_key` es único y se usa en la app y en `progress`.
- `sources` tiene `UNIQUE(episode_id, version, quality)`.
- `progress` usa `(profile_id, episode_key)` como PK y `ON DELETE CASCADE` al borrar un perfil.
- `settings` guarda la versión del catálogo y el hash del PIN.

### Catálogo y portadas

- El catálogo de la API se cachea en memoria por `version`; los cambios del editor o de portadas llaman a `touchCatalog()`.
- `POST /api/v1/admin/publish-catalog` sube `catalog.json`, `public-catalog.json` y `version.json` a R2 con el mismo formato que el script local. Requiere las variables `R2_ACCOUNT_ID`, `R2_BUCKET`, `R2_ACCESS_KEY_ID` y `R2_SECRET_KEY` en Railway.
- `coverKey` genera `Portadas/{KEY}.webp` y `Portadas/1920/{KEY}.webp` en R2.
- Si no hay portada, la app muestra un fondo genérico con “ONE PACE”. En modo amigos las sagas usan las portadas públicas empaquetadas y los arcos heredan la portada de su saga.

## Recursos y costos

- La versión web usa Cloudflare Workers Free (100.000 peticiones/día), el proxy gratuito de Vercel para el vídeo (`stream-proxy-ten.vercel.app`), R2 para `public-catalog.json` y sin backend propio en tiempo de ejecución.
- La app no pide el catálogo a Railway al arrancar: usa R2 y el catálogo local.
- Las portadas se sirven desde R2 y quedan en la caché de disco de Coil.
- El catálogo y los perfiles se sincronizan como máximo una vez al día; las acciones manuales de Ajustes fuerza la sincronización.
- Railway tiene `sleepApplication` activado: se duerme entre 5 y 10 minutos después del último tráfico de salida.
- `watchPatterns` de Railway solo incluye `server/**`, `data/catalog.seed.json`, `Dockerfile` y `.dockerignore`; los cambios de Android o documentación no redeployan la API.
- **Ajustes > Servidor** permite comprobar `/health` bajo demanda sin sondeo automático.

## Límites

- No hay cuentas de usuario. En modo dueño, los perfiles y el progreso se comparten entre los dispositivos del dueño a través de la API.
- En modo amigos, los perfiles y el progreso son locales de cada dispositivo.
- El modo dueño y el editor de enlaces están protegidos por el PIN; el PIN no se guarda en el repositorio.
- La web usa un PIN compartido de 8 dígitos con sesiones de 30 días; no hay cuentas ni revocación individual, y el catálogo/portadas públicas de la web no incluyen portadas personales.
- La app no aloja vídeos: enlaza fuentes públicas de One Pace.
- Las portadas de R2 siguen siendo accesibles por URL directa si alguien conoce la URL; la app no las muestra ni las solicita en modo amigos.
