# Arte fuente

Esta carpeta contiene el material original que se usa para regenerar recursos de la app. No se lee en runtime.

```text
source/avatars/   JPGs de avatares de perfil
source/covers/    Portadas fuente para R2
source/player/    Play/Pause/Siguiente y el barco Merry
source/brand/     Logo, iconos y material de marca
```

- Los avatares se convierten a `android/app/src/main/res/drawable-nodpi/avatar_*.webp` (400×400).
- Las portadas se suben a R2 en `Portadas/<KEY>.webp` (800×450) y `Portadas/1920/<KEY>.webp` (1920×1080).
- Los botones del reproductor se convierten a `player_*.webp` (256×256).
- El barco se convierte a `slider_ship.png` con fondo transparente.
- El banner de Fire TV debe ser solo la N sobre fondo rojo.

El flujo completo está en `docs/MEDIA_ASSETS.md`.
