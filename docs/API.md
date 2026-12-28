# API de Nakama

Base de producción:

```text
https://api-production-380eeb59.up.railway.app
```

## Autenticación

- La app envía `X-Nakama-Key: <NAKAMA_KEY>` en las peticiones que escriben perfiles o progreso.
- Las rutas de administración usan `Authorization: Bearer <token>`.
- El PIN de administración se configura en Railway (`ADMIN_PIN`) y no se guarda en el repositorio.
- La lectura de catálogo y perfiles no exige la clave; la escritura y el progreso sí.

Cabeceras habituales:

```http
Accept: application/json
Content-Type: application/json
X-Nakama-Key: <clave de hogar>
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

Devuelve el catálogo completo con sagas, arcos, episodios y fuentes, incluyendo URLs de portada de R2.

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

Requiere `X-Nakama-Key`.

```json
{
  "displayName": "Nuevo perfil",
  "avatarKey": "luffy"
}
```

- `avatarKey` es opcional; por defecto `initial`.
- El servidor genera un slug único y asigna color si no se envía.

### `PATCH /api/v1/profiles/:slug`

Requiere `X-Nakama-Key`. Permite cambiar nombre, avatar y color.

```json
{
  "displayName": "Ana",
  "avatarKey": "robin"
}
```

### `DELETE /api/v1/profiles/:slug`

Requiere `X-Nakama-Key`. Borra el perfil y su progreso en cascada.

### `PATCH /api/v1/profiles/:slug/avatar`

Ruta de compatibilidad para versiones antiguas:

```json
{ "avatarKey": "nami" }
```

## Progreso

### `GET /api/v1/progress/:profileSlug`

Requiere `X-Nakama-Key`.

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

Requiere `X-Nakama-Key`.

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

Requiere `X-Nakama-Key`. Borra todo el progreso del perfil.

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

Actualiza título, descripción, duración o disponibilidad.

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
- `401`: clave de hogar o token incorrecto.
- `404`: perfil, arco, saga, episodio o fuente inexistente.
- `409`: recurso duplicado (por ejemplo, episodio ya existente).
- `429`: demasiados intentos de login.
- `500`: error interno; en producción no devuelve el detalle técnico.

## Actualizaciones de la app

Las actualizaciones no pasan por esta API: la app consulta la última release pública del repositorio en GitHub y descarga el APK desde el asset de la release.
