# Nakama Stream Proxy

Proxy mínimo en Vercel para reproducir los MP4 de Pixeldrain desde la web de Nakama.

## Por qué existe

Pixeldrain bloquea el hotlinking:

- desde navegadores de otros dominios (`Sec-Fetch-Site: cross-site` → `403 hotlink_detected`);
- desde Cloudflare Workers (Cloudflare añade siempre `CF-Worker` → `403 hotlink_detected`).

Este proxy recibe la petición del navegador, pide el archivo a Pixeldrain sin esas cabeceras y devuelve el vídeo con soporte de `Range` y CORS limitado a los orígenes de Nakama.

## Endpoint

```text
GET https://stream-proxy-ten.vercel.app/api/stream/<fileId>
Range: bytes=0-
Origin: https://nakama.raulalvaradot.com
```

- `fileId`: solo `[A-Za-z0-9]+` (se construye `https://pixeldrain.com/api/file/<fileId>`).
- Métodos: `GET`, `HEAD`, `OPTIONS`; otros → `405`.
- Orígenes permitidos: `https://nakama.raulalvaradot.com`, `https://nakama-web.ingraulalvarado.workers.dev`, `http://localhost:5173`, `http://127.0.0.1:5173`; un `Origin` distinto → `403 forbidden_origin`. Sin `Origin` (curl) se permite.
- Reenvía `Range` a Pixeldrain y devuelve `200`/`206`/`416` con `Content-Type`, `Content-Length`, `Content-Range`, `Accept-Ranges`, `Cache-Control: private, max-age=3600` y cabeceras CORS (`Access-Control-Expose-Headers` incluye `Content-Range`).
- Si Pixeldrain responde error de red/403/500 → `502 {"error":"stream_unavailable"}`.

## Código

```text
stream-proxy/
  api/stream/[id].js   Vercel Function (Node.js) que delega en lib/stream.mjs
  lib/stream.mjs       Lógica del proxy y CORS
  test/stream.test.mjs Pruebas con node:test
```

La URL del proxy se comparte con la web en `web/shared/stream.ts` (`STREAM_PROXY_BASE`); de ahí la usan el reproductor y la CSP del Worker (`media-src 'self' https://stream-proxy-ten.vercel.app`).

## Pruebas y despliegue

```bash
cd stream-proxy
npm test
npx vercel login
npx vercel deploy --prod --yes
```

El proyecto de Vercel se llama `nakama-stream-proxy` y su URL de producción actual es `https://stream-proxy-ten.vercel.app`. Está conectado al repositorio `RaulAlvaradoT/Nakama` con **Root Directory `stream-proxy`** y rama de producción `main`: cada push a `main` redepliega el proxy automáticamente, además del despliegue manual con `npx vercel deploy --prod --yes`. Si cambia la URL, actualiza `web/shared/stream.ts` y redespliega `web` con `npm run build && npx wrangler deploy`.

## Límites

Plan Hobby gratuito de Vercel: ~100 GB de transferencia al mes, funciones de hasta 300 s y respuestas en streaming sin el límite de 4,5 MB. Si se supera el cupo, Vercel puede pausar el proyecto; no hay cargos automáticos en Hobby.
