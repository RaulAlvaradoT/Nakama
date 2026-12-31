# API de Nakama

Base de producción:

```text
https://api-production-380eeb59.up.railway.app
```

## Autenticación

- Catálogo, perfiles y progreso no requieren código de acceso.
- Las rutas de administración (editor de enlaces) usan `Authorization: Bearer <JWT de administrador>` y se obtienen con el PIN del editor.
- El PIN se configura en Railway (`ADMIN_PIN` como valor inicial) y se guarda cifrado en la base; no se documenta en el repositorio.

Cabeceras habituales:

```http
Accept: application/json
Content-Type: application/json
```

Para administración:

```http
Authorization: Bearer <token de administrador>
```

## Catálogo

### `GET /health`

Comprueba la API y PostgreSQL.

```json
{ "ok": true, "service": "nakama-api", "time": "2026-12-04T20:34:49.793Z" }
```

### `GET /api/v1/catalog/version`

```json
{
  "version": "ec06817c93a6aca0",
  "updatedAt": "2026-12-04T06:46:35.405Z"
}
```

### `GET /api/v1/catalog`

Devuelve el catálogo completo con sagas, arcos, episodios y fuentes, incluyendo URLs de portada de R2. Cada episodio incluye `animeEpisodes` (texto con los episodios del anime original que adapta, por ejemplo `2, 19`; vacío en especiales sin dato).

La app usa una copia estática en R2 (`catalog.json` y `version.json`) para el arranque normal. Estos endpoints se usan al pulsar **Actualizar catálogo** y desde el editor. Tras cambiar el catálogo en producción, ejecuta `scripts/publish-catalog.js` para actualizar la copia de R2.

## Perfiles

### `GET /api/v1/profiles`

```json
{
  "profiles": [
    {
      "slug": "ana",
      "displayName": "Ana",
      "avatarKey": "nami",
      "color": "#E11D2E"
    }
  ]
}
```

### `POST /api/v1/profiles`

```json
{
  "displayName": "Nuevo perfil",
  "avatarKey": "luffy"
}
```

- `avatarKey` es opcional; por defecto `initial`.
- El servidor genera un slug ?nico y asigna color si no se env?a.

### `PATCH /api/v1/profiles/:slug`

Permite cambiar nombre, avatar y color.

```json
{
  "displayName": "Ana",
  "avatarKey": "robin"
}
```

### `DELETE /api/v1/profiles/:slug`

Borra el perfil y su progreso en cascada.

### `PATCH /api/v1/profiles/:slug/avatar`

Ruta de compatibilidad para versiones antiguas:

```json
{ "avatarKey": "nami" }
```

## Progreso

### `GET /api/v1/progress/:profileSlug`

```json
{
  "profile": "ana",
  "items": [
    {
      "episodeKey": "romance-dawn-01",
      "positionMs": 420000,
      "durationMs": 1080000,
      "watched": false,
      "updatedAt": "2026-12-04T02:00:00.000Z"
    }
  ]
}
```

### `PUT /api/v1/progress/:profileSlug`

```json
{
  "items": [
    {
      "episodeKey": "romance-dawn-01",
      "positionMs": 420000,
      "durationMs": 1080000,
      "watched": false
    }
  ]
}
```

### `DELETE /api/v1/progress/:profileSlug`

Borra todo el progreso del perfil.

## Administración

### `GET /api/v1/admin/status`

Indica si el PIN ya está configurado.

### `POST /api/v1/admin/login`

```json
{ "pin": "******" }
```

Devuelve un token Bearer de 12 horas.

### `POST /api/v1/admin/setup`

Configura el PIN si aún no existe.

### `POST /api/v1/admin/change-pin`

Cambia el PIN usando el token de administrador.

### `POST /api/v1/admin/publish-catalog`

Publica el catálogo actual en R2 (`catalog.json` y `version.json`). Requiere `R2_ACCOUNT_ID`, `R2_BUCKET`, `R2_ACCESS_KEY_ID` y `R2_SECRET_KEY` en el servidor. Si faltan devuelve `503`.

### `POST /api/v1/admin/episodes`

Crea un episodio en un arco.

```json
{
  "arcSlug": "romance-dawn",
  "number": 5,
  "title": "Episodio nuevo",
  "durationSeconds": 1440
}
```

### `PATCH /api/v1/admin/episodes/:episodeKey`

Actualiza título, descripción, duración, `animeEpisodes` o disponibilidad.

### `POST /api/v1/admin/episodes/anime`

Actualiza en bloque `animeEpisodes` de varios episodios en una transacción y regenera la versión del catálogo.

```json
{
  "items": [
    { "episodeKey": "romance-dawn-01", "animeEpisodes": "Episode of East Blue" },
    { "episodeKey": "romance-dawn-03", "animeEpisodes": "2, 19" }
  ]
}
```

### `POST /api/v1/admin/episodes/:episodeKey/sources`

Añade una fuente de Pixeldrain o una URL directa.

```json
{
  "provider": "pixeldrain",
  "fileId": "abc123",
  "quality": "1080p",
  "version": "sub",
  "versionLabel": "Sub ES"
}
```

### `PATCH /api/v1/admin/sources/:id`

Actualiza una fuente.

### `DELETE /api/v1/admin/sources/:id`

Elimina una fuente.

### `POST /api/v1/admin/validate-source`

Comprueba si una fuente responde antes de guardarla.

### `PATCH /api/v1/admin/arcs/:slug/cover`

Asigna una portada de R2 a un arco.

```json
{ "coverKey": "REVERIE" }
```

### `PATCH /api/v1/admin/sagas/:slug/cover`

Asigna una portada de R2 a una saga.

```json
{ "coverKey": "SAGAFINAL" }
```

Ambos endpoints actualizan la versión del catálogo para que la app lo refresque.

## Códigos de error habituales

- `400`: datos inválidos.
- `401`: token de administrador incorrecto.
- `404`: perfil, arco, saga, episodio o fuente inexistente.
- `409`: recurso duplicado (por ejemplo, episodio ya existente) o PIN no configurado.
- `429`: demasiados intentos de login.
- `500`: error interno; en producción no devuelve el detalle técnico.
- `503`: R2 no configurado en el servidor para publicar el catálogo.

## Actualizaciones de la app

Las actualizaciones no pasan por esta API: la app consulta la última release pública del repositorio en GitHub y descarga el APK desde el asset de la release.
