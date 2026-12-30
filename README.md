# Nakama

Aplicación Android para ver **One Pace** en Android TV, Fire TV y móviles, con catálogo por sagas y arcos, perfiles personalizables, progreso sincronizado y reproductor propio.

## Descargas

Los APK firmados se publican en [GitHub Releases](https://github.com/RaulAlvaradoT/Nakama/releases/latest).

- Requiere Android 9 o superior.
- Instalación manual: descarga el APK y ábrelo en el dispositivo.
- Actualización desde la app: **Ajustes > Actualizaciones > Buscar actualización**. La app comprueba novedades al arrancar una vez al día y verifica el SHA-256 del APK antes de instalarlo.
- Primera vez en cada dispositivo: la app pide el PIN del editor para vincular el dispositivo. Solo se pide una vez.

## Características

- Catálogo completo de One Pace por sagas, arcos y episodios.
- Perfiles con nombre, avatar y color; el último perfil se abre automáticamente.
- Progreso local por perfil, sincronizado con PostgreSQL.
- Portadas en Cloudflare R2 con caché en el dispositivo.
- Interfaz adaptable: 3 columnas en TV, 2 en móvil horizontal y 1 en móvil vertical.
- Reproductor Media3 con controles propios, cambio de fuente, barra del mar y salto acumulativo.
- Búsqueda, ajustes, limpieza de progreso y editor de enlaces protegido con PIN.
- Actualizaciones integradas mediante GitHub Releases.

## Estructura

```text
android/          App Android (Kotlin + Jetpack Compose + Media3)
server/           API Node/Express + PostgreSQL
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

## Documentación

- [Arquitectura](docs/ARCHITECTURE.md)
- [Puesta en marcha](docs/SETUP.md)
- [API](docs/API.md)
- [Recursos multimedia](docs/MEDIA_ASSETS.md)
- [Pruebas manuales](docs/TESTING.md)
- [Cambios](docs/CHANGELOG.md)

## Aviso

Nakama no aloja vídeos ni contenido: enlaza fuentes públicas de One Pace y es un proyecto personal sin relación oficial con One Piece ni con sus titulares.
