# Scripts de catálogo

- `extract-catalog.js`: extrae el catálogo desde las fuentes públicas de One Pace (incluidos los episodios del anime original que adapta cada episodio, `animeEpisodes`, desde el watch de One Pace) y genera `data/catalog.seed.json` + `data/catalog.stats.json`.
- `sync-catalog.js`: copia el catálogo de `data/` al asset offline de Android.
- `publish-catalog.js`: publica `catalog.json` y `version.json` en Cloudflare R2 para que la app no consulte el catálogo a Railway en cada arranque.

```bash
cd scripts
npm install
npm run extract
npm run sync-catalog
npm run publish-catalog
```

Para publicar en R2:

```bash
cd scripts
cp .env.example .env
# Rellena R2_ACCOUNT_ID, R2_ACCESS_KEY_ID, R2_SECRET_KEY y R2_BUCKET
npm run publish-catalog
```

El token de R2 necesita permiso **Object Read & Write** sobre el bucket.

El catálogo se usa en varios sitios y deben coincidir:

```text
data/catalog.seed.json
android/app/src/main/assets/catalog.seed.json
R2: catalog.json
```

La app acepta tanto JSON plano como el JSON serializado como cadena, así que el script y la publicación manual desde el panel de Cloudflare funcionan igual.
