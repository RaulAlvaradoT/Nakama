# Cambios

## Web 1.0.4

- En la pantalla de arco en escritorio, el panel derecho queda anclado al hacer scroll y la portada se reduce un 25 % para que quepa todo sin scroll interno.
- El bloque de episodios del anime adaptados pasa al extremo derecho de cada fila, con el icono de TV arriba y el texto debajo alineado a la derecha (también en APK).

## Web 1.0.3

- Catálogo con `animeEpisodes` por episodio importado del watch de One Pace («Episodios del anime incluidos»), normalizado para mostrar `2, 19`.
- Web: icono de TV + episodios del anime en la fila de cada episodio y en el detalle del episodio seleccionado del arco (hover, foco o clic); el botón de reproducir sigue al episodio seleccionado.
- Backend: columna `episodes.anime_episodes` con migración segura, `animeEpisodes` incluido en el catálogo/API y en `public-catalog.json`, PATCH de episodio y `POST /api/v1/admin/episodes/anime` para importación masiva.

## 1.3.2

- Cada episodio muestra con un icono de TV los episodios del anime original que adapta (`animeEpisodes`), únicamente en la fila de la lista de arcos y en el panel de detalle del episodio.
- En la fila del episodio, el icono de TV y los episodios adaptados quedan al extremo derecho, con el icono arriba y el texto debajo.
- Catálogo offline actualizado con `animeEpisodes` importado de One Pace; los especiales sin dato no muestran icono.

## Web 1.0.2

- Rediseño UX/UI de la web alineado con la app Android en escritorio y móvil: paleta y tipografía de la app, layout a ancho completo con margen fluido, hero a sangre, botones sólidos/outline de radio 10 px y tarjetas de saga sin contenedor.
- Logo de Nakama (`logo_nakama.png`) en la puerta de PIN, perfiles, barra superior y estados de carga/error; nueva ruta pública `/brand/logo.png` servida por el Worker con caché y cabeceras de seguridad.
- Barra superior sin botón Buscar (solo logo, avatar y engrane de Ajustes); Buscar pasa a Ajustes. Se quitó el aviso “Acceso privado con PIN” de perfiles.
- Flechas Unicode reemplazadas por iconos SVG (atrás, ajustes, reproducir); tarjetas de arco sin índice ni flecha; pantalla de arco en dos columnas como la app (episodios + detalle) y detalle primero en móvil.
- Perfiles en cuadrícula 4/2 columnas; el editor de perfil solo permite elegir avatar (sin selector de color) y conserva el color heredado o por defecto.
- Sagas y arcos en 3/2/1 columnas; reproductor sin barra superior y con escenario ajustado a la ventana.

## Web 1.0.1

- Reproducción web corregida: Pixeldrain bloquea hotlinking desde navegadores (`Sec-Fetch-Site: cross-site`) y desde Cloudflare Workers (`CF-Worker`).
- Nuevo proxy de vídeo mínimo en Vercel (`stream-proxy/`): `/api/stream/<fileId>` reenvía `Range` a Pixeldrain y responde 200/206/416 con CORS limitado a los orígenes de Nakama. Desplegado en `https://stream-proxy-ten.vercel.app`.
- El reproductor usa `<video crossorigin="anonymous">` y `web/shared/stream.ts` (`STREAM_PROXY_BASE`); la CSP del Worker permite `media-src 'self' https://stream-proxy-ten.vercel.app`.
- Documentación de pruebas, despliegue y límites del proxy en `stream-proxy/README.md`, `web/README.md`, `docs/SETUP.md` y `docs/TESTING.md`.

## Web 1.0.0

- Nueva versión web pública en `web/` con React + TypeScript + Vite y Cloudflare Workers.
- Acceso con PIN compartido de 8 dígitos validado en el Worker: hash como secreto, cookie de sesión HMAC de 30 días, rate limit de 5 intentos/minuto por IP y rotación de PIN que invalida sesiones.
- Sin SEO: `X-Robots-Tag` noindex/nofollow/noarchive/nosnippet/noimageindex, `robots.txt` con `Disallow: /`, sin sitemap/Open Graph/Twitter y previews desactivados; CSP estricta y cabeceras de seguridad en todas las respuestas.
- Catálogo público saneado `public-catalog.json` (sin `coverKey`/`coverUrl`/`coverLargeUrl` personales) publicado por el servidor y el script; la web lo consume vía `/api/catalog` solo con sesión.
- Web con portadas públicas de sagas, arcos solo texto, portada de arco = portada de su saga, búsqueda, perfiles y progreso en `localStorage`, reproductor HTML5 con selector de fuentes, reanudar, guardado de progreso cada 5 s/pausa/fin, marcar visto y siguiente episodio.
- Manifest PWA instalable sin service worker offline; la web no incluye modo dueño, editor, sincronización ni cast.
- Documentación de desarrollo, secretos, despliegue y pruebas en `web/README.md`, `docs/ARCHITECTURE.md`, `docs/SETUP.md` y `docs/TESTING.md`.

## 1.3.1

- Portadas públicas de sagas empaquetadas en la app (`assets/source/covers public/` → `public_saga_*.webp`), visibles en modo amigos sin depender de R2.
- En modo amigos, las tarjetas de arco dejan de mostrar el hueco vacío: son solo texto (título, episodios y estado) con foco visible.
- La portada de cada arco usa la portada pública de la saga a la que pertenece (detalle, hero, búsqueda y reproductor).
- En modo dueño se conservan las portadas personales de R2, con respaldo a la portada de la saga.

## 1.3.0

- Botón de cast en el reproductor móvil con selector de dispositivos.
- Cast local Nakama → Nakama por WiFi: descubre Fire TV/Android TV con Nakama, inicia el episodio en la misma fuente y posición y ofrece mando remoto (pausa, ±10 s, siguiente y detener).
- La TV receptora muestra el estado del cast y responde a los controles mediante servidor local UDP/HTTP.
- Integración Google Cast para Chromecast/Google TV con el receptor por defecto (`CC1AD845`); no se inicializa en Fire TV.
- Permisos WiFi/multicast y tráfico local HTTP para el cast Nakama.

## 1.2.3

- Modo amigos por defecto: sin portadas personales, sin visor de portadas y con perfiles/progreso locales en el dispositivo.
- Modo dueño protegido con el PIN del editor: muestra las portadas personales en R2 y sincroniza los perfiles del dueño.
- Acceso a “Modo dueño” desde el selector de perfiles y desde Ajustes; botón para volver a modo amigos.
- La app no solicita portadas a R2 ni las precarga en modo amigos.
- Los perfiles de amigos usan slugs `local-*` y nunca se envían a la API; su progreso queda solo en Room.

## 1.2.2

- La app ya no pide PIN al abrir ni vincula dispositivos: catálogo, perfiles y progreso funcionan sin código.
- El PIN queda reservado únicamente para el editor de enlaces.
- Se eliminaron la pantalla de vinculación y la autenticación por token de dispositivo.

## 1.2.1

- Visor de portadas a pantalla completa desde tarjetas de sagas y arcos.
- En TV se abre manteniendo pulsado OK sobre una tarjeta enfocada, con aviso visible.
- En móvil se abre manteniendo pulsada la tarjeta; se cierra tocando o con Atrás.
- La portada grande usa la versión 1920 y recurre a la normal si falla la carga.

## 1.2.0

- Vinculación de dispositivos con el PIN del editor: perfiles y progreso requieren un token propio por dispositivo; se eliminó la clave compartida `X-Nakama-Key`.
- Tokens de dispositivo guardados solo como hash SHA-256 en el servidor; endpoints de administración para listar y revocar dispositivos.
- CORS configurable y rate limit compartido para login, setup y vinculación.
- Verificación SHA-256 del APK usando el `digest` de GitHub antes de instalar.
- Comprobación automática de actualizaciones una vez al día y punto dorado discreto en Ajustes de Inicio cuando hay novedad.
- Botón **Publicar catálogo en R2** en el editor; sube `catalog.json` y `version.json` con credenciales S3 de R2 configuradas en el servidor.

## 1.1.0

- Actualizaciones integradas desde **Ajustes > Actualizaciones** mediante GitHub Releases.
- Al reanudar después de una pausa, los controles del reproductor y el degradado se ocultan al instante.
- Código reorganizado: DTOs, API y helpers de catálogo separados; componentes del reproductor y de perfiles extraídos.
- La clave `NAKAMA_KEY` se inyecta al compilar desde `local.properties` o variables de entorno, fuera del repositorio.
- Limpieza de documentación y preparación del repositorio para publicación.

## 1.0.0

- Catálogo completo de One Pace por sagas, arcos y episodios.
- Perfiles personalizables con avatares y progreso independiente.
- Apertura automática del último perfil usado.
- Portadas en Cloudflare R2 con caché en el dispositivo.
- Reproductor con controles propios, cambio de fuente, barra del mar y barco.
- Búsqueda, ajustes y editor de enlaces protegido con PIN.
- Catálogo estático en R2 y sincronización diaria para reducir el uso de Railway.
- Indicador de estado de Railway en Ajustes > Servidor.
