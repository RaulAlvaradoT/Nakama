# Pruebas manuales

## Arranque y perfiles

- [ ] Al abrir la app, entra directamente al último perfil usado.
- [ ] Si no hay último perfil, aparece el selector.
- [ ] Crear perfil con nombre libre y foto.
- [ ] Editar nombre y foto de un perfil.
- [ ] Eliminar perfil (pide confirmación y borra su progreso).
- [ ] El perfil de última sesión se marca con borde y ✓.
- [ ] Al cambiar de perfil, el progreso mostrado corresponde al perfil.

## Inicio

- [ ] Hero completo al entrar.
- [ ] TV: foco inicial en Reanudar/Ver saga.
- [ ] TV: 3 columnas de sagas.
- [ ] Móvil vertical: 1 columna.
- [ ] Móvil horizontal: 2 columnas.
- [ ] Título y conteo de saga en la misma fila.
- [ ] “1 arco” y “1 episodio” en singular.
- [ ] Al enfocar Perfil, Ajustes, Reanudar o Ver arco desde abajo, vuelve al hero.
- [ ] Al bajar a las sagas, el hero se desplaza y aparecen más filas.

## Portadas a pantalla completa

- [ ] En Inicio, mantener pulsada una tarjeta de saga abre su portada a pantalla completa.
- [ ] En una saga, mantener pulsada una tarjeta de arco (en modo dueño) abre su portada a pantalla completa.
- [ ] En TV, al enfocar una tarjeta aparece el aviso “MANTÉN: PORTADA”.
- [ ] La portada carga en alta resolución y usa la normal como respaldo si falla.
- [ ] En móvil, tocar en cualquier punto cierra el visor.
- [ ] En TV, el botón Atrás cierra el visor y devuelve el foco a la pantalla anterior.
- [ ] En móvil, las barras del sistema se ocultan al abrir el visor y vuelven al cerrarlo.
- [ ] Las tarjetas sin portada no abren el visor.

## Sagas

- [ ] Hero de saga llega hasta arriba y a los bordes.
- [ ] No aparece barra superior con el nombre de la saga; solo el botón de volver.
- [ ] TV: 3 columnas de arcos.
- [ ] Móvil vertical: 1 columna.
- [ ] Móvil horizontal: 2 columnas.
- [ ] En modo amigos, las tarjetas de arco son solo texto (título, episodios y estado), sin imagen ni hueco/placeholder.
- [ ] En modo amigos, las tarjetas de arco muestran borde/color de foco al navegar con el mando.
- [ ] En modo amigos, el detalle del arco y su hero usan la portada pública de la saga a la que pertenece.
- [ ] En modo amigos, las sagas muestran su portada pública en Inicio, detalle, búsqueda y reproductor.
- [ ] En modo dueño, las tarjetas de arco muestran su portada personal de R2 y el hueco/placeholder solo si no hay portada ni de saga.

## Arcos

- [ ] TV/landscape: lista de episodios a la izquierda; portada, detalle y sinopsis a la derecha.
- [ ] La imagen del arco está arriba y la sinopsis se ve sin cortarse.
- [ ] Móvil vertical: detalle, sinopsis y después “EPISODIOS” y la lista.
- [ ] Al mover el foco por la lista cambia el episodio mostrado.
- [ ] En TV, OK sobre un episodio lo reproduce.
- [ ] En móvil, tocar un episodio lo reproduce.
- [ ] Episodios sin fuente muestran “Próximamente” y no reproducen.
- [ ] Cada fila de episodio y el detalle del episodio seleccionado muestran un icono de TV seguido de los episodios del anime que adapta (por ejemplo `2, 19`); los especiales sin dato no muestran icono.
- [ ] La cabecera del reproductor no muestra el dato de episodios del anime.

## Reproductor

- [ ] Al abrir un capítulo se ve solo la portada del arco y “Cargando...”, sin controles.
- [ ] Al aparecer el primer frame se muestran los controles.
- [ ] OK hace pausa/play; no sale del reproductor.
- [ ] Botón Atrás sale del reproductor.
- [ ] Al reanudar después de una pausa, los controles y el degradado desaparecen al instante y los subtítulos quedan visibles.
- [ ] Opciones del mando en TV cambia idioma/calidad sin abrir menú.
- [ ] En móvil, el chip superior abre la lista de fuentes y se queda hasta elegir.
- [ ] La barra del mar tiene olas y el barco está arriba de la barra.
- [ ] Mantener izquierda/derecha avanza/retrocede de forma continua.
- [ ] Salto acumulativo: +10 seg, +30 seg, +1 min 30 seg.
- [ ] La barra y el tiempo se actualizan antes de que el vídeo termine de cargar.
- [ ] Móvil: 1 toque muestra/oculta UI; 2 toques ±10 s; 3 toques ±20 s.
- [ ] Siguiente episodio en móvil sigue en horizontal.

## Modo amigos y modo dueño

- [ ] En una instalación nueva, la app arranca en modo amigos mostrando solo el selector con perfiles locales y el botón “Modo dueño”.
- [ ] En modo amigos, las sagas muestran su portada pública empaquetada y las tarjetas de arco son solo texto; no se ven portadas personales ni huecos vacíos.
- [ ] En modo amigos, la portada de cada arco (detalle, hero, búsqueda, reproductor) es la portada pública de su saga.
- [ ] En modo amigos no aparece el aviso “MANTÉN: PORTADA” ni la pulsación larga abre el visor.
- [ ] Crear, editar y eliminar perfiles en modo amigos funciona y persiste al reiniciar.
- [ ] El progreso de un perfil de amigo se guarda solo en el dispositivo.
- [ ] “Activar modo dueño” pide el PIN; un PIN incorrecto muestra error.
- [ ] Con el PIN correcto aparecen las portadas personales y los perfiles sincronizados del dueño.
- [ ] “Volver a modo amigos” oculta las portadas y recupera los perfiles locales.
- [ ] El modo elegido se conserva al cerrar y abrir la app.

## Cast

- [ ] En móvil, el reproductor muestra el botón de cast en la barra superior.
- [ ] En TV no aparece el botón de cast.
- [ ] Al pulsar cast en móvil se abre el selector con secciones “Fire TV / Android TV con Nakama” y “Chromecast / Google TV”.
- [ ] Con Nakama abierto en el Fire TV y la misma WiFi, el Fire TV aparece en la lista.
- [ ] Al elegir el Fire TV, el episodio se reproduce allí en la misma fuente y minuto y el móvil muestra el mando remoto.
- [ ] El mando remoto permite pausar, reanudar, retroceder/avanzar 10 s, siguiente episodio y detener.
- [ ] Al detener o salir del reproductor en el móvil, el Fire TV deja de recibir el cast.
- [ ] Si el Fire TV sale del reproductor, el móvil detecta el fin de la sesión.
- [ ] Con un Chromecast/Google TV disponible, aparece en la sección Google Cast y al elegirlo se conecta y reproduce.
- [ ] Si no hay Chromecast, la sección Google Cast no rompe la app.
- [ ] En Fire TV no se inicializa Google Cast ni aparece ningún error relacionado.

## Ajustes

- [ ] “Actualizar catálogo” muestra “Actualizando…” y un mensaje posterior.
- [ ] “Sincronizar ahora” muestra “Sincronizando…” y luego “Sincronizado” (o el error de conexión).
- [ ] “Limpiar progreso” pide confirmación y borra el progreso del perfil.
- [ ] La app abre catálogo, perfiles y progreso sin pedir PIN.
- [ ] El editor de enlaces pide PIN al entrar.
- [ ] El botón Buscar sigue disponible desde Ajustes.
- [ ] En el editor móvil, “Publicar catálogo en R2” muestra la versión publicada o un error claro si faltan credenciales R2.

## Actualizaciones

- [ ] Ajustes > Actualizaciones muestra la versión instalada.
- [ ] “Buscar actualización” responde “Ya tienes la última versión” cuando no hay una release nueva.
- [ ] Con una release nueva publicada, muestra la versión disponible y el botón “Instalar”.
- [ ] La descarga muestra el porcentaje y la barra de progreso.
- [ ] La app verifica el SHA-256 del APK antes de instalar; si no coincide, muestra error y no instala.
- [ ] Al terminar la descarga se abre el instalador de Android.
- [ ] Si el permiso de apps desconocidas no está activo, la app abre los ajustes correspondientes y permite reintentar.
- [ ] Tras instalar, la app se reinicia con la versión nueva.
- [ ] La app revisa novedades automáticamente una vez al día.
- [ ] Si hay actualización disponible, el icono de Ajustes en Inicio muestra un punto dorado discreto.

## Caché y servidor

- [ ] La app abre con el último perfil aunque Railway esté dormido.
- [ ] La segunda visita a una saga o arco muestra las portadas casi al instante.
- [ ] Al cambiar una portada y actualizar el catálogo, la nueva imagen aparece sin borrar datos de la app.
- [ ] El catálogo se carga desde R2 al arrancar.
- [ ] “Actualizar catálogo” consulta la API y trae cambios del editor al instante.
- [ ] Ajustes > Servidor > “Comprobar” muestra “Activo” y el tiempo de respuesta.
- [ ] El indicador permanece en “Sin comprobar” hasta pulsar el botón.
- [ ] Tras 5–10 minutos sin uso, Railway se duerme y la siguiente petición tarda más o despierta el servicio.

## TV y móvil

- [ ] El banner e icono de la app se ven correctamente en el launcher de TV.
- [ ] El foco se ve claramente en tarjetas, botones y episodios.
- [ ] No hay dobles activaciones al navegar rápido.
- [ ] La app no se queda atascada al cambiar entre pantallas.
- [ ] La interfaz táctil responde en móvil.

## Web

- [ ] Sin cookie, `/` muestra solo la pantalla de PIN; `/api/catalog` responde 401 y no se sirve el bundle ni portadas.
- [ ] `GET /robots.txt` responde `User-agent: *` + `Disallow: /`; todas las respuestas llevan `X-Robots-Tag: noindex, nofollow, noarchive, nosnippet, noimageindex`, CSP estricta y `Referrer-Policy: no-referrer`.
- [ ] PIN incorrecto muestra “PIN incorrecto” sin entrar; probar muchos intentos seguidos muestra el aviso de demasiados intentos (429) y no permite entrar.
- [ ] Si faltan o son inválidos `ACCESS_PIN_HASH`/`SESSION_SECRET`, todas las rutas responden `500` JSON `server_misconfigured` con `X-Robots-Tag` (falla cerrado).
- [ ] PIN correcto de 8 dígitos entra, crea cookie de 30 días y conserva el hash profundo (`#/arco/...`) tras el login.
- [ ] Recargar con sesión válida mantiene el acceso; cerrar sesión desde Ajustes vuelve a la puerta y bloquea `/api/catalog`.
- [ ] Rotar `ACCESS_PIN_HASH`/`SESSION_SECRET` y redesplegar invalida la sesión anterior.
- [ ] La web muestra el catálogo real: sagas con portadas públicas, arcos solo texto y detalle de arco con la portada de su saga.
- [ ] En arco, cada fila y el detalle del episodio seleccionado muestran icono de TV + episodios del anime; al enfocar o pasar por otra fila cambia el detalle y el botón de reproducir.
- [ ] UI alineada con la app: logo en PIN/perfiles/barra superior, ancho completo, perfiles 4/2 columnas, sagas y arcos 3/2/1, detalle de arco en dos columnas (detalle primero en móvil), iconos SVG sin flechas Unicode, editor solo con avatares y Buscar solo desde Ajustes.
- [ ] Búsqueda: filtros Todo/Pendientes/Vistos/Disponibles, sin resultados y ayuda con consulta vacía.
- [ ] Reproductor: reproduce un episodio real vía el proxy de Vercel (`https://stream-proxy-ten.vercel.app/api/stream/<fileId>` responde 206 con CORS), el selector de fuentes funciona, reanudar desde el último minuto guardado, guardar cada 5 s/pausa, marcar visto al terminar y ofrecer siguiente episodio.
- [ ] El proxy rechaza un `Origin` no permitido con 403 y no expone cabeceras CORS; el `<video>` usa `crossorigin="anonymous"` y la CSP permite `media-src` del proxy.
- [ ] Si una fuente falla, prueba la siguiente y avisa; si fallan todas muestra error con enlace al arco.
- [ ] Episodio sin fuentes muestra “Próximamente” sin reproductor; episodio/slug inexistente muestra “No encontrado”.
- [ ] Crear, editar y eliminar perfil funciona; el progreso se guarda por perfil y eliminar un perfil borra su progreso.
- [ ] Con `localStorage` corrupto o bloqueado la app arranca con estado vacío y avisa si no puede guardar.
- [ ] Layout responsive en móvil y escritorio; foco visible con teclado; sin errores en consola.
- [ ] Manifest e iconos cargan; no hay service worker ni caché offline.
- [ ] En producción, `public-catalog.json` existe en R2 y no contiene portadas personales.
- [ ] `localStorage` corrupto o bloqueado: la app arranca vacía y muestra el aviso correspondiente.
- [ ] Si se sale del reproductor o se cambia de fuente antes de `loadedmetadata`, no se sobrescribe con 0 la posición de reanudar guardada.
