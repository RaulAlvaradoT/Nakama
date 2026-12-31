import crypto from 'node:crypto';
import { pool, query } from './db.js';
import { config } from './config.js';

let cache = null;

function coverUrls(coverKey) {
  if (!coverKey || !config.r2PublicUrl) return { coverUrl: null, coverLargeUrl: null };
  const base = config.r2PublicUrl.replace(/\/$/, '');
  const normal = `${base}/Portadas/${encodeURIComponent(coverKey)}.webp`;
  const large = config.coverLargeBase
    ? `${config.coverLargeBase}/${encodeURIComponent(coverKey)}.webp`
    : normal;
  return { coverUrl: normal, coverLargeUrl: large };
}

export async function getCatalogVersion() {
  const { rows } = await query(
    "SELECT value, updated_at FROM settings WHERE key = 'catalog' LIMIT 1"
  );
  if (!rows[0]) return { version: '0', updatedAt: null };
  const value = rows[0].value || {};
  return {
    version: String(value.version || '0'),
    updatedAt: value.updatedAt || rows[0].updated_at || null,
  };
}

export async function getCatalog() {
  const meta = await getCatalogVersion();
  if (cache && cache.version === meta.version) return cache.data;

  const [sagaRows, arcRows, episodeRows, sourceRows] = await Promise.all([
    query(`
      SELECT id, slug, title, description, cover_key, order_index
      FROM sagas
      ORDER BY order_index, id
    `),
    query(`
      SELECT id, saga_id, slug, title, site_title, original_title, description,
             cover_key, status, manga_chapters, anime_episodes, resolution,
             order_index, episode_count, source_count
      FROM arcs
      ORDER BY order_index, id
    `),
    query(`
      SELECT id, arc_id, episode_key, number, title, description, anime_episodes,
             duration_seconds, order_index, available
      FROM episodes
      ORDER BY order_index, id
    `),
    query(`
      SELECT s.id, s.episode_id, s.provider, s.file_id, s.url, s.quality,
             s.audio_lang, s.subtitle_lang, s.version, s.version_label, s.priority
      FROM sources s
      JOIN episodes e ON e.id = s.episode_id
      WHERE s.is_active = TRUE
      ORDER BY s.priority, s.id
    `),
  ]);

  const sourcesByEpisode = new Map();
  for (const source of sourceRows.rows) {
    const list = sourcesByEpisode.get(source.episode_id) || [];
    list.push({
      id: source.id,
      provider: source.provider,
      fileId: source.file_id,
      quality: source.quality,
      version: source.version,
      versionLabel: source.version_label,
      audioLang: source.audio_lang,
      subtitleLang: source.subtitle_lang,
      url: source.url,
      priority: source.priority,
    });
    sourcesByEpisode.set(source.episode_id, list);
  }

  const episodesByArc = new Map();
  for (const episode of episodeRows.rows) {
    const sources = sourcesByEpisode.get(episode.id) || [];
    const list = episodesByArc.get(episode.arc_id) || [];
    list.push({
      episodeKey: episode.episode_key,
      number: episode.number,
      title: episode.title,
      description: episode.description,
      durationSeconds: episode.duration_seconds,
      animeEpisodes: episode.anime_episodes || '',
      available: episode.available || sources.length > 0,
      sources,
    });
    episodesByArc.set(episode.arc_id, list);
  }

  const arcsBySaga = new Map();
  for (const arc of arcRows.rows) {
    const episodes = episodesByArc.get(arc.id) || [];
    const cover = coverUrls(arc.cover_key);
    const list = arcsBySaga.get(arc.saga_id) || [];
    list.push({
      slug: arc.slug,
      title: arc.title,
      siteTitle: arc.site_title,
      originalTitle: arc.original_title,
      description: arc.description,
      coverKey: arc.cover_key,
      coverUrl: cover.coverUrl,
      coverLargeUrl: cover.coverLargeUrl,
      status: arc.status,
      mangaChapters: arc.manga_chapters,
      animeEpisodes: arc.anime_episodes,
      resolution: arc.resolution,
      order: arc.order_index,
      episodeCount: episodes.length,
      sourceCount: episodes.reduce((sum, ep) => sum + ep.sources.length, 0),
      episodes,
    });
    arcsBySaga.set(arc.saga_id, list);
  }

  const sagas = sagaRows.rows.map((saga) => {
    const cover = coverUrls(saga.cover_key);
    const arcs = arcsBySaga.get(saga.id) || [];
    return {
      slug: saga.slug,
      title: saga.title,
      description: saga.description,
      coverKey: saga.cover_key,
      coverUrl: cover.coverUrl,
      coverLargeUrl: cover.coverLargeUrl,
      order: saga.order_index,
      arcCount: arcs.length,
      episodeCount: arcs.reduce((sum, arc) => sum + arc.episodeCount, 0),
      arcs,
    };
  });

  const data = {
    version: meta.version,
    generatedAt: meta.updatedAt,
    sagas,
  };

  cache = { version: meta.version, data };
  return data;
}

export async function touchCatalog(client = pool) {
  const version = crypto.randomBytes(8).toString('hex');
  const value = { version, updatedAt: new Date().toISOString() };
  await client.query(
    `INSERT INTO settings (key, value, updated_at)
     VALUES ('catalog', $1, NOW())
     ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()`,
    [value]
  );
  invalidateCatalog();
  return value;
}

export function invalidateCatalog() {
  cache = null;
}
