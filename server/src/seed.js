import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';
import bcrypt from 'bcryptjs';
import { config } from './config.js';
import { initDb, pool, withTransaction } from './db.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

function resolveSeedPath() {
  const candidates = [
    config.seedPath,
    path.resolve(process.cwd(), 'data/catalog.seed.json'),
    path.resolve(process.cwd(), '../data/catalog.seed.json'),
    path.resolve(__dirname, '../../data/catalog.seed.json'),
    path.resolve(__dirname, '../data/catalog.seed.json'),
  ].filter(Boolean);
  for (const candidate of candidates) {
    if (fs.existsSync(candidate)) return candidate;
  }
  throw new Error('No se encontró catalog.seed.json. Define CATALOG_SEED_PATH.');
}

async function upsertAdminPin(client) {
  if (!config.adminPin) return;
  const { rows } = await client.query("SELECT value FROM settings WHERE key = 'admin_pin_hash' LIMIT 1");
  if (rows[0]?.value?.hash) return;
  const hash = await bcrypt.hash(config.adminPin, 11);
  await client.query(`
    INSERT INTO settings (key, value, updated_at)
    VALUES ('admin_pin_hash', $1, NOW())
    ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()
  `, [{ hash }]);
}

export async function seedCatalog() {
  const seedPath = resolveSeedPath();
  const raw = fs.readFileSync(seedPath, 'utf8');
  const catalog = JSON.parse(raw);
  const version = crypto.createHash('sha1').update(raw).digest('hex').slice(0, 12);
  const updatedAt = new Date().toISOString();

  await initDb();

  return withTransaction(async (client) => {
    let sagaCount = 0;
    let arcCount = 0;
    let episodeCount = 0;
    let sourceCount = 0;

    for (const saga of catalog.sagas) {
      const { rows: sagaRows } = await client.query(`
        INSERT INTO sagas (slug, title, description, cover_key, order_index)
        VALUES ($1, $2, $3, $4, $5)
        ON CONFLICT (slug) DO UPDATE SET
          title = EXCLUDED.title,
          description = EXCLUDED.description,
          cover_key = EXCLUDED.cover_key,
          order_index = EXCLUDED.order_index,
          updated_at = NOW()
        RETURNING id
      `, [saga.slug, saga.title, saga.description || '', saga.coverKey || null, saga.order || 0]);
      const sagaId = sagaRows[0].id;
      sagaCount += 1;

      for (const arc of saga.arcs || []) {
        const { rows: arcRows } = await client.query(`
          INSERT INTO arcs (
            saga_id, slug, title, site_title, original_title, description,
            cover_key, status, manga_chapters, anime_episodes, resolution, order_index
          )
          VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12)
          ON CONFLICT (slug) DO UPDATE SET
            saga_id = EXCLUDED.saga_id,
            title = EXCLUDED.title,
            site_title = EXCLUDED.site_title,
            original_title = EXCLUDED.original_title,
            description = EXCLUDED.description,
            cover_key = EXCLUDED.cover_key,
            status = EXCLUDED.status,
            manga_chapters = EXCLUDED.manga_chapters,
            anime_episodes = EXCLUDED.anime_episodes,
            resolution = EXCLUDED.resolution,
            order_index = EXCLUDED.order_index,
            updated_at = NOW()
          RETURNING id
        `, [
          sagaId,
          arc.slug,
          arc.title,
          arc.siteTitle || null,
          arc.originalTitle || null,
          arc.description || '',
          arc.coverKey || null,
          arc.status || 'available',
          arc.mangaChapters || null,
          arc.animeEpisodes || null,
          arc.resolution || null,
          arc.order || 0,
        ]);
        const arcId = arcRows[0].id;
        arcCount += 1;

        for (const episode of arc.episodes || []) {
          const { rows: episodeRows } = await client.query(`
            INSERT INTO episodes (
              arc_id, episode_key, number, title, description, anime_episodes,
              duration_seconds, order_index, available
            )
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
            ON CONFLICT (episode_key) DO UPDATE SET
              arc_id = EXCLUDED.arc_id,
              number = EXCLUDED.number,
              title = EXCLUDED.title,
              description = EXCLUDED.description,
              anime_episodes = EXCLUDED.anime_episodes,
              duration_seconds = EXCLUDED.duration_seconds,
              order_index = EXCLUDED.order_index,
              available = EXCLUDED.available,
              updated_at = NOW()
            RETURNING id
          `, [
            arcId,
            episode.episodeKey,
            episode.number,
            episode.title,
            episode.description || '',
            episode.animeEpisodes || null,
            episode.durationSeconds || 0,
            episode.number,
            episode.available === true || (episode.sources || []).length > 0,
          ]);
          const episodeId = episodeRows[0].id;
          episodeCount += 1;

          await client.query('DELETE FROM sources WHERE episode_id = $1', [episodeId]);

          for (const source of episode.sources || []) {
            await client.query(`
              INSERT INTO sources (
                episode_id, provider, file_id, url, quality, audio_lang,
                subtitle_lang, version, version_label, priority, is_active
              )
              VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, TRUE)
              ON CONFLICT (episode_id, version, quality) DO UPDATE SET
                provider = EXCLUDED.provider,
                file_id = EXCLUDED.file_id,
                url = EXCLUDED.url,
                audio_lang = EXCLUDED.audio_lang,
                subtitle_lang = EXCLUDED.subtitle_lang,
                version_label = EXCLUDED.version_label,
                priority = EXCLUDED.priority,
                is_active = TRUE,
                updated_at = NOW()
            `, [
              episodeId,
              source.provider || 'pixeldrain',
              source.fileId || null,
              source.url,
              source.quality,
              source.audioLang || (source.version === 'sub' ? 'ja' : 'es'),
              source.subtitleLang ?? null,
              source.version || 'sub',
              source.versionLabel || (source.version === 'sub' ? 'Sub ES' : 'Dub ES'),
              source.priority || 0,
            ]);
            sourceCount += 1;
          }
        }
      }
    }

    await client.query(`
      UPDATE arcs a SET
        episode_count = (SELECT COUNT(*) FROM episodes e WHERE e.arc_id = a.id),
        source_count = (
          SELECT COUNT(*) FROM sources s
          JOIN episodes e ON e.id = s.episode_id
          WHERE e.arc_id = a.id AND s.is_active = TRUE
        ),
        updated_at = NOW()
    `);

    await client.query(`
      INSERT INTO settings (key, value, updated_at)
      VALUES ('catalog', $1, NOW())
      ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()
    `, [{ version, updatedAt }]);

    await upsertAdminPin(client);

    return { version, updatedAt, sagas: sagaCount, arcs: arcCount, episodes: episodeCount, sources: sourceCount, seedPath };
  });
}

export async function seedIfNeeded() {
  const { rows } = await pool.query('SELECT COUNT(*)::int AS n FROM sagas');
  if (rows[0].n === 0 || config.seedForce) {
    return seedCatalog();
  }
  return null;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  seedCatalog()
    .then((result) => {
      console.log('[seed] Catálogo importado:', result);
      return pool.end();
    })
    .then(() => process.exit(0))
    .catch((error) => {
      console.error('[seed] Error:', error.message);
      process.exit(1);
    });
}
