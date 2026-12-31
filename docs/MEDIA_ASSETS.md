# Arte y recursos multimedia

## Regla general

El arte fuente vive en `assets/source/`. Los recursos que usa Android se generan a partir de ahí y se guardan en `android/app/src/main/res/drawable-nodpi/`. Las portadas personales que usa la app en producción viven en Cloudflare R2; las portadas públicas de sagas para modo amigos van empaquetadas en la app.

No edites a mano los `.webp` generados salvo que sea una urgencia; si actualizas el arte, actualiza también el fuente y documenta el cambio.

## Avatares de perfil

Fuente:

```text
assets/source/avatars/*.jpg
```

Destino Android:

```text
android/app/src/main/res/drawable-nodpi/avatar_<key>.webp
```

- Tamaño generado: 400×400, WebP calidad ~84.
- Claves disponibles: `luffy`, `zoro`, `nami`, `usopp`, `sanji`, `chopper`, `robin`, `franky`, `brook`, `jimbe`, `ace`, `law`, `shanks`, `yamato`, `buggy`, `doflamingo`, `corazon`, `roger`, `merry`, `sunny`.
- `initial` no tiene archivo: la app dibuja un círculo con la inicial y el color del perfil.

La lista visible en el editor está en `ProfileAvatarKeys` (`ui/ProfileComponents.kt`).

## Portadas de sagas y arcos

### Portadas públicas de sagas (modo amigos)

Fuente:

```text
assets/source/covers public/*.jpg
```

Destino Android (empaquetado en la app, sin depender de R2):

```text
android/app/src/main/res/drawable-nodpi/public_saga_<slug>.webp        800×450  q82  (tarjetas/búsqueda)
android/app/src/main/res/drawable-nodpi/public_saga_<slug>_large.webp  1600×900 q80  (hero/detalle)
```

Mapeo de archivo fuente a slug:

| Archivo fuente | Slug (`<slug>`) |
| --- | --- |
| `East blue.jpg` | `east_blue` |
| `Arabasta.jpg` | `arabasta` |
| `Skypea.jpg` | `skypiea` |
| `Water_7.jpg` | `water_seven` |
| `Thriller_Bark.jpg` | `thriller_bark` |
| `Marineford.jpg` | `summit_war` |
| `Gyojin.jpg` | `fishman_island` |
| `Dressrosa.jpg` | `dressrosa` |
| `Yonko.jpg` | `four_emperors` |
| `Saga_final.jpg` | `final_saga` |
| `Especiales.jpg` | `especiales` |

Reglas en modo amigos (`CatalogCache.showCovers == false`):

- Solo las sagas tienen portada pública; se resuelven con `SagaDto.coverFor(large)` como URI `android.resource://com.raulalvarado.nakama/<resId>`.
- Las tarjetas de arco dentro de una saga son **solo texto** (sin imagen ni placeholder).
- La portada de un arco (detalle, hero, búsqueda, reproductor y respaldo) es la portada pública de su saga mediante `ArcDto.coverFor(large, saga)`.
- No se solicitan ni precargan portadas de R2.
- La web pública copia estos mismos WebP (y los avatares, la fuente Bebas Neue y los iconos de marca) mediante `web/scripts/sync-assets.mjs` a `web/public/covers/`, `web/public/avatars/`, `web/public/fonts/` y `web/public/icons/`; esas carpetas generadas se ignoran en Git.

Generación con ffmpeg (recorte centrado 16:9):

```powershell
ffmpeg -y -i "assets\source\covers public\East blue.jpg" `
  -vf "scale=800:450:force_original_aspect_ratio=increase,crop=800:450" `
  -c:v libwebp -quality 82 -compression_level 6 `
  "android\app\src\main\res\drawable-nodpi\public_saga_east_blue.webp"
```

### Portadas personales (modo dueño / R2)

Fuente:

```text
assets/source/covers/*.jpg
```

R2:

```text
Portadas/<KEY>.webp       800×450  (tarjetas/búsqueda)
Portadas/1920/<KEY>.webp  1920×1080 (hero)
```

La app usa `coverKey` para construir las URLs. Si no hay `coverKey`, muestra el fondo genérico “ONE PACE”.

Las portadas se cachean en el dispositivo con Coil (128 MB de disco) y se precargan al cargar el catálogo. La URL añade `?v=<versión del catálogo>` para que un cambio de portada invalide la caché inmutable de R2 y la caché local.

> `assets/source/covers/` conserva las fuentes disponibles en el repo. Algunas portadas ya subidas a R2 (por ejemplo, varias de East Blue) pueden no tener su JPG fuente aquí; la referencia buena es el `coverKey` de la base y el objeto de R2.

### Claves usadas actualmente

Sagas:

```text
EASTBLUE
ARABASTA
SKYPIEA
WATER7
THRILLER
MARINEFORD
GYOJIN
Dressrosa
WANO
SAGAFINAL
ESPECIALES
```

Arcos de East Blue:

```text
ROMANCEDAWN
ORANGETOWN
SYRUPVILLAGE
GAIMON
BARATIE
ARLONGPARK
BUGGYSCREW
LOGUETOWN
```

Otros arcos con portada:

```text
DRUM
ARABASTA
SKYPIEA
WATER7
THRILLER
MARINEFORD
GYOJIN
PUNK
Dressrosa
ZOU
CAKE
WANO
REVERIE
EGGHEAD
```

### Asignar una portada

Con token de administrador:

```http
PATCH /api/v1/admin/arcs/:slug/cover
PATCH /api/v1/admin/sagas/:slug/cover
Content-Type: application/json
Authorization: Bearer <token>

{ "coverKey": "REVERIE" }
```

El endpoint actualiza la base y la versión del catálogo. La app descargará el catálogo nuevo en el siguiente arranque.

### Generar los WebP

Recomendado: 1920×1080 para la grande y 800×450 para la normal, recortando al centro. El material fuente suele ser 2752×1536 o similar.

## Botones del reproductor y barco

Fuente:

```text
assets/source/player/Play.png
assets/source/player/Pause.png
assets/source/player/siguiente.png
assets/source/player/merry.png
```

Destino Android:

```text
player_play.webp    256×256
player_pause.webp   256×256
player_next.webp    256×256
slider_ship.png     300×254 aprox., fondo transparente
```

- `Play`/`Pause` reemplazan el botón central del reproductor.
- `siguiente.png` es el botón de siguiente episodio, a la derecha de la barra.
- `merry.png` es el marcador-barco de la barra del mar.

## Marca

Fuente:

```text
assets/source/brand/LOGO.png
assets/source/brand/icon-192.png
assets/source/brand/icon-512.png
```

Destino Android:

```text
logo_nakama.png
ic_launcher_foreground.png
tv_banner.png
```

El banner de Fire TV es solo la N sobre fondo rojo, sin textos. Si el launcher de Fire TV sigue mostrando el banner anterior, reinicia el dispositivo o borra caché del launcher.

## Notas

- Las portadas personalizadas se muestran siempre; ya no hay contraseña ni bloqueo.
- El catálogo también se guarda en `data/catalog.seed.json` y en `android/app/src/main/assets/catalog.seed.json`.
- Si cambias una portada en R2 pero no actualizas el `coverKey` en la base, la app seguirá mostrando la anterior o la genérica.
