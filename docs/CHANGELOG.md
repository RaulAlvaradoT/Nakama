# Cambios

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
