# Arte y recursos multimedia

## Regla general

El arte fuente vive en `assets/source/`. Los recursos que usa Android se generan a partir de ahí y se guardan en `android/app/src/main/res/drawable-nodpi/`. Las portadas que usa la app en producción viven en Cloudflare R2.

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
