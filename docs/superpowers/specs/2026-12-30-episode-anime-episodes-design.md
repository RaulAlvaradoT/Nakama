# Episodios del anime por episodio de One Pace — diseño

## Intención

Mostrar en Nakama (APK y web) qué episodios del anime original adapta cada episodio de One Pace, importado desde la página de One Pace (`onepace.net/.../watch`, dato «Episodios del anime incluidos»). Se muestra con un icono de TV seguido del valor (por ejemplo `2, 19`), únicamente en la fila de cada episodio y en el detalle del episodio del arco. No se muestra en la cabecera del reproductor.

## Alcance

- Campo `animeEpisodes` (texto) por episodio en el catálogo semilla, asset Android, base de datos/API, R2 (`catalog.json` y `public-catalog.json`) y esquema Zod web.
- Extracción desde One Pace: se parsea el texto «Episodios del anime incluidos» / «Covered anime episodes» de cada episodio del watch; se normalizan conectores ` y ` / ` and ` a `, `. Los especiales sin dato quedan con cadena vacía y no muestran icono.
- Android: `EpisodeDto.animeEpisodes`, fila de episodio y panel de detalle en `ArcScreen` con icono de TV vectorial y texto.
- Web: `Episode` Zod + `TvIcon`, `EpisodeRow` con icono y texto, y detalle del episodio seleccionado en `ArcScreen` (selección al enfocar/pasar el ratón por una fila; botón de reproducir asociado al episodio seleccionado).
- Actualización del catálogo de producción (API + R2), despliegue web y release Android 1.3.2 con APK.

## No objetivos

- No se importan capítulos del manga ni se muestran en la UI.
- No se consulta One Pace en tiempo de ejecución.
- No se añade el dato a la cabecera del reproductor, búsqueda ni tarjetas de arco/saga.
