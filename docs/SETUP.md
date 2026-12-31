# Puesta en marcha

## Requisitos

- Windows 10/11, Linux o macOS.
- JDK 21.
- Android SDK 35 con `platform-tools` y `build-tools`.
- Node.js 20 o superior.
- Cuenta de Railway y Cloudflare R2 para producción.
- Opcional: Android TV / Fire TV o móvil con depuración ADB.

## Estructura local

```text
android/        App Android
server/         API Express
web/            Web pública (React/Vite + Workers con puerta PIN)
scripts/        Extracción y publicación del catálogo
data/           Catálogo semilla
assets/source/  Arte fuente
docs/           Documentación
dist/           APK de release local (ignorado por Git)
```

## Backend local

```bash
cd server
cp .env.example .env
npm install
npm run seed
npm run dev
```

`npm run seed` importa `data/catalog.seed.json` si la base está vacía. Para forzar una recarga:

```env
SEED_FORCE=true
SEED_ON_START=true
```

Variables principales (`server/.env`):

| Variable | Uso |
|---|---|
| `DATABASE_URL` | PostgreSQL |
| `PGSSL` | `true` si el proveedor exige SSL |
| `JWT_SECRET` | Firma de tokens de administrador (32+ caracteres) |
| `ADMIN_PIN` | PIN inicial del editor de enlaces |
| `CORS_ORIGIN` | Opcional: orígenes permitidos separados por coma; vacío = sin CORS web |
| `R2_PUBLIC_URL` | Base pública de portadas y catálogo |
| `COVER_LARGE_BASE` | Base opcional de portadas 1920 |
| `R2_ACCOUNT_ID` | Cuenta de Cloudflare R2 para publicar el catálogo desde el editor |
| `R2_BUCKET` | Bucket de R2 (por defecto `onepace-portadas`) |
| `R2_ACCESS_KEY_ID` | Credencial S3 de R2 con permiso de escritura |
| `R2_SECRET_KEY` | Secreto S3 de R2 |
| `SEED_ON_START` | Sembrar al arrancar |
| `SEED_FORCE` | Forzar seed |
| `PORT` | Puerto local |

Endpoints: ver [API.md](API.md).

## Catálogo

Después de regenerar el catálogo:

```bash
cd scripts
npm install
npm run extract
npm run sync-catalog
```

Para publicar la copia estática que lee la app al arrancar:

```bash
cd scripts
cp .env.example .env
# Rellena R2_ACCOUNT_ID, R2_ACCESS_KEY_ID, R2_SECRET_KEY y R2_BUCKET
npm run publish-catalog
```

El token de R2 necesita permiso **Object Read & Write** sobre el bucket. La publicación sube `catalog.json`, `public-catalog.json` (sin portadas personales, para la web) y `version.json`.

## Android

Requisitos:

- JDK 21.
- `android/local.properties` con `sdk.dir=C:\\ruta\\al\\Android\\Sdk`.

La app no incluye ninguna clave de API. Arranca en modo amigos (sin portadas personales y con perfiles locales); el PIN del editor desbloquea el modo dueño y el editor de enlaces.

- `android/keystore.properties` + `android/keystore/nakama-release.jks` para firmar releases.

Build de depuración:

```bash
cd android
./gradlew assembleDebug
```

Build release firmado:

```bash
cd android
./gradlew assembleRelease
```

APK generado:

```text
android/app/build/outputs/apk/release/app-release.apk
```

Instalación por ADB:

```bash
adb install -r android/app/build/outputs/apk/release/app-release.apk
```

La app apunta a la API de producción y a R2 desde `android/app/build.gradle.kts`. Si cambias de backend, actualiza `API_BASE_URL` y `R2_BASE_URL`.

## Firma

La release usa una keystore local:

```text
android/keystore.properties
android/keystore/nakama-release.jks
```

No están en Git. **No las borres**: sin la misma firma Android rechazará las actualizaciones sobre la app instalada. Si cambias de máquina, restaura ambos archivos.

## Publicar una versión

1. Sube `versionCode` y `versionName` en `android/app/build.gradle.kts`.
2. Compila el release firmado.
3. Copia el APK a `dist/Nakama-<versión>.apk`.
4. Crea una release en GitHub con etiqueta `v<versión>` (sin prefijo `v` en `versionName`) y adjunta el APK como asset. GitHub calcula el `digest` SHA-256 que la app verifica antes de instalar:

```bash
gh release create v1.1.0 dist/Nakama-1.1.0.apk \
  --repo RaulAlvaradoT/Nakama \
  --title "Nakama 1.1.0" \
  --notes "Notas de la versión"
```

La app consulta la última release publicada en GitHub y ofrece instalar el APK cuando la etiqueta es mayor que la versión instalada. El asset debe ser un `.apk` y el repositorio debe ser público.

## Cast

- **Cast local Nakama:** ambos dispositivos deben estar en la misma WiFi sin aislamiento de clientes y con la app Nakama abierta en el Fire TV/Android TV. La app de TV abre los puertos `47777` (HTTP) y `47778` (descubrimiento UDP).
- **Google Cast:** usa el receptor por defecto de Google (`CC1AD845`); funciona en Chromecast y Google TV, no en Fire TV. Para formatos no compatibles con el receptor por defecto (MKV, subtítulos embebidos) haría falta un Web Receiver propio.

## Web (Cloudflare Workers)

La versión web vive en `web/` y se sirve con un Cloudflare Worker (`nakama-web`) que hace de puerta con PIN y sirve la SPA estática. Guía detallada en [web/README.md](../web/README.md).

Requisitos: Node.js 20+, cuenta de Cloudflare con Workers (plan Free), acceso a R2 para publicar el catálogo.

Desarrollo local:

```bash
cd web
npm install
node scripts/set-pin.mjs        # genera ACCESS_PIN_HASH y SESSION_SECRET
# crea web/.dev.vars con ambos valores (ignorado por Git)
npx wrangler dev --port 8787    # Worker + puerta en http://127.0.0.1:8787
npm run dev                     # Vite en http://localhost:5173 con proxy /api
npm test
npm run lint
npm run typecheck
npm run build
```

Secretos de producción (desde `web/`):

```bash
npx wrangler secret put ACCESS_PIN_HASH
npx wrangler secret put SESSION_SECRET
```

- `ACCESS_PIN_HASH`: SHA-256 hex del PIN compartido de 8 dígitos.
- `SESSION_SECRET`: mínimo 32 caracteres aleatorios (se recomienda 64 hex) para firmar cookies.
- `R2_PUBLIC_BASE` ya está como variable en `web/wrangler.jsonc`.
- Si faltan o son inválidos, el Worker falla cerrado con `500` JSON `server_misconfigured` y cabeceras de seguridad en todas las rutas, sin servir app ni catálogo.
- No guardes el PIN ni los secretos en Git ni los compartas por chat.

Despliegue:

```bash
cd web
npm run build
npx wrangler deploy
```

Alternativa: conectar el repo en **Workers Builds** con root `web`, build `npm ci && npm run build` y deploy `npx wrangler deploy`; después configurar los secretos en el dashboard. El dominio de producción es `https://nakama.raulalvaradot.com` (custom domain declarado en `web/wrangler.jsonc`); la URL `https://nakama-web.<subdominio-cuenta>.workers.dev` sigue disponible como respaldo.

Publicar `public-catalog.json` en R2 (necesario para que `/api/catalog` responda):

- Desde el editor Android: **Publicar catálogo en R2** (el servidor actualizado sube también `public-catalog.json`).
- O con `cd scripts && npm run publish-catalog`.

Rotar el PIN: generar un nuevo `ACCESS_PIN_HASH` y `SESSION_SECRET`, actualizar ambos secretos y redesplegar/reiniciar. Las cookies anteriores quedan invalidadas.

Límites: Workers Free incluye 100.000 peticiones/día por cuenta; como la puerta intercepta todo, cuentan HTML, JS, CSS, portadas y `/api/catalog`. El vídeo se reproduce a través del proxy `stream-proxy/` en Vercel y no cuenta para Workers. Si se supera el límite diario de Workers, la web falla hasta las 00:00 UTC sin cargos automáticos. La puerta protege la web, pero no oculta `catalog.json` ni los enlaces públicos de R2/Pixeldrain.

### Proxy de vídeo (Vercel)

Pixeldrain bloquea el hotlinking desde navegadores (`Sec-Fetch-Site: cross-site`) y desde Cloudflare Workers (cabecera `CF-Worker`), así que la web reproduce mediante un proxy mínimo en Vercel:

- Código: `stream-proxy/` (Vercel Function Node.js `api/stream/[id].js` → `lib/stream.mjs`).
- URL de producción: `https://stream-proxy-ten.vercel.app/api/stream/<fileId>`.
- CORS permitido solo para `https://nakama.raulalvaradot.com`, `https://nakama-web.ingraulalvarado.workers.dev`, `http://localhost:5173` y `http://127.0.0.1:5173`.
- `web/shared/stream.ts` define `STREAM_PROXY_BASE`; la SPA y la CSP del Worker lo importan. Si cambia la URL del proxy, actualiza ese archivo y redespliega `web`.
- Probar: `cd stream-proxy; npm test`.
- Desplegar: `cd stream-proxy; npx vercel deploy --prod --yes` (requiere `npx vercel login`).
- Límites Hobby: ~100 GB de transferencia/mes, funciones de hasta 300 s y respuestas en streaming sin el límite de 4,5 MB; si se excede el cupo Vercel puede pausar el proyecto, sin cargos automáticos.

## Railway

- Proyecto: `Nakama`.
- Servicio API: `api`.
- Base de datos: `Postgres`.
- Auto-deploy desde `main` del repositorio `RaulAlvaradoT/Nakama`.
- Variables: las mismas de `server/.env.example` con valores reales.
- `sleepApplication` activado: el servicio se duerme entre 5 y 10 minutos después del último tráfico de salida.
- La primera petición tras dormir puede tardar unos segundos o devolver un `502` inicial.
- `watchPatterns` limitado a `server/**`, `data/catalog.seed.json`, `Dockerfile` y `.dockerignore`: los cambios solo de Android o docs no redeployan la API.
- El catálogo se sirve cacheado por versión; los cambios de portadas o editor llaman a `touchCatalog()`.

## Cloudflare R2

- Bucket `onepace-portadas`, dominio público de lectura configurado en `R2_PUBLIC_URL`.
- Catálogo estático: `catalog.json`, `public-catalog.json` (sin portadas personales, para la web) y `version.json` en la raíz del bucket.
- Desde el editor (móvil) se puede pulsar **Publicar catálogo en R2**; usa las variables `R2_ACCOUNT_ID`, `R2_BUCKET`, `R2_ACCESS_KEY_ID` y `R2_SECRET_KEY` del servidor.
- Portadas normales: `Portadas/<KEY>.webp` (800×450).
- Portadas grandes: `Portadas/1920/<KEY>.webp` (1920×1080).
- Las portadas se cachean en el dispositivo; la URL incluye `?v=<versión>` para invalidar la caché.
- Para reemplazar una portada:
  1. Convierte el arte fuente a 1920×1080 y 800×450 en WebP.
  2. Súbelo a las dos rutas.
  3. Asigna el `coverKey` con los endpoints de [API.md](API.md).
  4. La app detectará la nueva versión del catálogo.

## Problemas frecuentes

### Gradle no puede borrar `app/build`

Un daemon o la sincronización de archivos tienen archivos abiertos.

```powershell
cd android
.\gradlew.bat --stop
Start-Sleep -Seconds 2
Remove-Item -Recurse -Force app\build
.\gradlew.bat assembleRelease
```

### `adb devices` no muestra el dispositivo

- Activa la depuración ADB en el dispositivo.
- Acepta la huella RSA.
- Prueba `adb kill-server; adb start-server`.

### La app no actualiza portadas

- Comprueba que R2 es pública en la ruta exacta.
- Comprueba que el `coverKey` se asignó en la base.
- Reinicia la app o borra la caché del catálogo (`filesDir/catalog.json`).

### La app no encuentra actualizaciones

- Comprueba que la release está publicada (no en borrador) y que el repositorio es público.
- Verifica que la etiqueta tenga formato `vX.Y.Z` y que incluya un asset `.apk`.
- La release debe ser la última publicada en GitHub.
