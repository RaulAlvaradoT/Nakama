# Episode Anime Episodes Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Importar de One Pace qué episodios del anime adapta cada episodio y mostrarlo con un icono de TV en la fila y el detalle del episodio en APK y web.

**Architecture:** `scripts/extract-catalog.js` añade `animeEpisodes` por episodio desde el HTML de One Pace; la semilla actualizada se propaga a Android, PostgreSQL/API, R2 y Zod web. La UI pinta icono de TV + texto en `EpisodeRow` y en el detalle del episodio.

**Tech Stack:** Node/Express/PostgreSQL, Android Kotlin/Compose, React/TypeScript/Vite, Cloudflare R2/Workers.

**Spec:** `docs/superpowers/specs/2026-12-30-episode-anime-episodes-design.md`

## Global Constraints

- El texto mostrado no lleva prefijo «Anime:»; es icono de TV + valor (`2, 19`).
- Solo visible en fila de episodio y detalle del episodio; nunca en el reproductor.
- Especiales sin dato quedan vacíos y no pintan icono.

## Review Focus

- Episodios con conectores (`2 y 19`, `496-498, 500-501 y Episode of Sabo`) se normalizan sin perder el texto especial.
- Catálogos antiguos sin `animeEpisodes` siguen cargando en Android y web (valor por defecto vacío).
- Filas sin dato no muestran icono ni espacio vacío.

---

### Task 1: Extracción y semilla

**Files:** `scripts/extract-catalog.js`, `data/catalog.seed.json`, `data/catalog.stats.json`, `android/app/src/main/assets/catalog.seed.json`

- [ ] Parsear `span.sr-only` de anime incluidos en `parseEpisode` y normalizar ` y `/` and ` → `, `; añadir `animeEpisodes` a cada episodio y al fallback de especiales.
- [ ] Ejecutar `node scripts/extract-catalog.js`, verificar 470 episodios principales con dato y valores `Episode of East Blue`, `2, 19`, `496-498, 500-501, Episode of Sabo`; ejecutar `node scripts/sync-catalog.js`.

### Task 2: Backend y publicación

**Files:** `server/src/schema.sql`, `server/src/seed.js`, `server/src/catalog.js`, `server/src/routes/admin.js`, `server/src/publicCatalog.js`, `server/test/publicCatalog.test.js`, `scripts/publish-catalog.js`

- [ ] Añadir columna `episodes.anime_episodes` con `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`, upsert en seed, SELECT y mapeo `animeEpisodes` en catálogo.
- [ ] Aceptar `animeEpisodes` en PATCH de episodio y añadir `POST /api/v1/admin/episodes/anime` para actualización masiva transaccional; conservar `animeEpisodes` en `toPublicCatalog` (test).
- [ ] Publicar actualización masiva al API de producción y `POST /api/v1/admin/publish-catalog` para actualizar R2.

### Task 3: Web

**Files:** `web/src/types/catalog.ts`, `web/src/components/Icons.tsx`, `web/src/components/EpisodeRow.tsx`, `web/src/screens/ArcScreen.tsx`, `web/src/styles/content.css`, fixtures y tests.

- [ ] Añadir `animeEpisodes: z.string().default("")`, `TvIcon`, y `EpisodeRow` con `<TvIcon />` + texto en `.episode-anime`.
- [ ] `ArcScreen`: episodio seleccionado (por hover/focus/click, inicial = reanudable o primer reproducible), bloque de detalle con duración/estado/icono TV+anime/sinopsis y botón de play del seleccionado; fila seleccionada marcada.
- [ ] Tests: fila y detalle muestran `2, 19` con SVG; cambiar selección actualiza detalle; sin dato no pinta icono; build/lint/test y despliegue Worker.

### Task 4: Android

**Files:** `android/app/src/main/java/com/raulalvarado/nakama/data/Models.kt`, `ui/ArcScreen.kt`, `app/build.gradle.kts`

- [ ] `EpisodeDto.animeEpisodes: String = ""`.
- [ ] `EpisodeRow` y `EpisodeDetailPanel` muestran icono TV vectorial + `animeEpisodes` si no está vacío.
- [ ] Subir versión a 1.3.2 (versionCode 9), compilar `assembleRelease`, publicar `v1.3.2` con APK y SHA-256.

### Task 5: Documentación y cierre

**Files:** `README.md`, `docs/CHANGELOG.md`, `docs/ARCHITECTURE.md`, `docs/API.md`, `docs/TESTING.md`, `scripts/README.md`

- [ ] Documentar campo, importación, endpoint masivo y UI; commit/push, verificar producción web/API y release.
