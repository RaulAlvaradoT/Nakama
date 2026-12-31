# Nakama

Aplicación Android y versión web para ver **One Pace** en Android TV, Fire TV, móviles y navegador, con catálogo por sagas y arcos, perfiles personalizables, progreso y reproductor propio.

## Descargas

Los APK firmados se publican en [GitHub Releases](https://github.com/RaulAlvaradoT/Nakama/releases/latest).

- Requiere Android 9 o superior.
- Instalación manual: descarga el APK y ábrelo en el dispositivo.
- Actualización desde la app: **Ajustes > Actualizaciones > Buscar actualización**. La app comprueba novedades al arrancar una vez al día y verifica el SHA-256 del APK antes de instalarlo.
- La app arranca en **modo amigos**: portadas públicas de sagas incluidas en la app, arcos como tarjetas solo texto y perfiles guardados solo en el dispositivo.
- El PIN del editor desbloquea el **modo dueño**: muestra las portadas personales de R2 y carga los perfiles sincronizados.
- **Versión web:** https://nakama.raulalvaradot.com, protegida con un PIN compartido de 8 dígitos, sin SEO ni indexación; instrucciones en [web/README.md](web/README.md).

## Características

- Catálogo completo de One Pace por sagas, arcos y episodios, con los episodios del anime original que adapta cada episodio (icono de TV) en la fila y el detalle del episodio.
- Perfiles con nombre, avatar y color; en modo amigos son locales y en modo dueño se sincronizan con PostgreSQL.
- Progreso local por perfil; en modo dueño se sincroniza con PostgreSQL.
- Portadas públicas de sagas incluidas en la app para modo amigos; portadas personales en Cloudflare R2, visibles solo en modo dueño y cacheadas en el dispositivo.
- Interfaz adaptable: 3 columnas en TV, 2 en móvil horizontal y 1 en móvil vertical.
- Reproductor Media3 con controles propios, cambio de fuente, barra del mar y salto acumulativo.
- Cast desde móvil: a otro dispositivo con Nakama en la misma WiFi (Fire TV) o a Chromecast/Google TV con Google Cast.
- Versión web con PIN compartido: catálogo y portadas públicas, arcos solo texto, perfiles/progreso locales y reproductor HTML5.
- Búsqueda, ajustes y limpieza de progreso.
- Editor de enlaces protegido con PIN.
- Actualizaciones integradas mediante GitHub Releases.

## Estructura

```text
android/          App Android (Kotlin + Jetpack Compose + Media3)
server/           API Node/Express + PostgreSQL
web/              Web pública (React/Vite + Cloudflare Worker con puerta PIN)
stream-proxy/     Proxy de vídeo en Vercel (Range + CORS para Pixeldrain)
scripts/          Extracción y publicación del catálogo
data/             Catálogo semilla y estadísticas
assets/source/    Arte fuente (avatares, portadas, botones, marca)
docs/             Documentación técnica
dist/             APK local de release (ignorado por Git)
```

## Compilación rápida

### Android

Requisitos: JDK 21, Android SDK 35 y `android/local.properties` con `sdk.dir`.

Compilación de release:

```bash
cd android
./gradlew assembleRelease
```

El APK queda en `android/app/build/outputs/apk/release/app-release.apk`. La firma de release usa `android/keystore.properties` y `android/keystore/nakama-release.jks`, que no se versionan.

### Backend

```bash
cd server
cp .env.example .env
npm install
npm run seed
npm run dev
```

La API de producción está en `https://api-production-380eeb59.up.railway.app/`.

### Web

Requiere Node.js 20+. Desarrollo, secretos, PIN y despliegue en [web/README.md](web/README.md).

```bash
cd web
npm install
npm run build
```

`public-catalog.json` se publica en R2 desde el editor Android o con `scripts/publish-catalog.js`; la web lo consume mediante `/api/catalog` detrás del PIN.

## Documentación

- [Arquitectura](docs/ARCHITECTURE.md)
- [Puesta en marcha](docs/SETUP.md)
- [API](docs/API.md)
- [Recursos multimedia](docs/MEDIA_ASSETS.md)
- [Pruebas manuales](docs/TESTING.md)
- [Cambios](docs/CHANGELOG.md)

## Aviso

Nakama no aloja vídeos ni contenido: enlaza fuentes públicas de One Pace y es un proyecto personal sin relación oficial con One Piece ni con sus titulares.
