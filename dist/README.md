# Dist

Artefactos locales de release. Esta carpeta está ignorada por Git salvo este README.

Para generar un APK:

```bash
cd android
./gradlew assembleRelease
```

Copia el resultado a `dist` con el nombre de la versión:

```text
android/app/build/outputs/apk/release/app-release.apk
-> dist/Nakama-<versión>.apk
```

El APK se publica como asset de una release de GitHub. La app lo descarga desde ahí cuando el usuario pulsa **Ajustes > Actualizaciones > Buscar actualización**.
