import { Router } from 'express';
import bcrypt from 'bcryptjs';
import { z } from 'zod';
import { query, withTransaction } from '../db.js';
import { signAdminToken, requireAdmin } from '../middleware/auth.js';
import { asyncHandler } from '../utils/async-handler.js';
import { touchCatalog } from '../catalog.js';
import { getAdminHash, setAdminHash } from '../security.js';
import { publishCatalogToR2, r2Configured } from '../r2.js';

export const adminRouter = Router();

const pinSchema = z.string().regex(/^\d{4,8}$/, 'El PIN debe tener entre 4 y 8 dígitos');

const sourceSchema = z.object({
  provider: z.enum(['pixeldrain', 'url']).default('pixeldrain'),
  fileId: z.string().max(120).optional().nullable(),
  url: z.string().max(500).optional().nullable(),
  quality: z.enum(['480p', '720p', '1080p']),
  version: z.enum(['sub', 'dub']).default('sub'),
  audioLang: z.string().max(20).optional(),
  subtitleLang: z.string().max(40).optional().nullable(),
  versionLabel: z.string().max(40).optional(),
}).refine((value) => {
  if (value.provider === 'pixeldrain') return Boolean(value.fileId && value.fileId.trim());
  return Boolean(value.url && /^https?:\/\//i.test(value.url.trim()));
}, { message: 'Se requiere un ID de Pixeldrain o una URL http(s)' });

const episodeCreateSchema = z.object({
  arcSlug: z.string().min(1).max(120),
  number: z.number().int().min(1).max(999),
  title: z.string().max(160).optional(),
  durationSeconds: z.number().int().min(0).max(6 * 60 * 60).optional(),
});

const episodePatchSchema = z.object({
  title: z.string().min(1).max(160).optional(),
  description: z.string().max(4000).optional(),
  durationSeconds: z.number().int().min(0).max(6 * 60 * 60).optional(),
  animeEpisodes: z.string().max(200).optional(),
  available: z.boolean().optional(),
}).refine((value) => Object.keys(value).length > 0, { message: 'Nada que actualizar' });

const episodeAnimeSchema = z.object({
  items: z
    .array(
      z.object({
        episodeKey: z.string().min(1).max(160),
        animeEpisodes: z.string().max(200),
      }),
    )
    .min(1)
    .max(1000),
});

const sourcePatchSchema = z.object({
  quality: z.enum(['480p', '720p', '1080p']).optional(),
  version: z.enum(['sub', 'dub']).optional(),
  audioLang: z.string().max(20).optional(),
  subtitleLang: z.string().max(40).optional().nullable(),
  versionLabel: z.string().max(40).optional(),
  fileId: z.string().max(120).optional().nullable(),
  url: z.string().max(500).optional().nullable(),
}).refine((value) => Object.keys(value).length > 0, { message: 'Nada que actualizar' });

function sourceUrl(provider, fileId, url) {
  if (provider === 'pixeldrain') {
    const clean = String(fileId || '').trim();
    if (!/^[A-Za-z0-9]+$/.test(clean)) throw new Error('ID de Pixeldrain inválido');
    return { fileId: clean, url: `https://pixeldrain.com/api/file/${clean}` };
  }
  const clean = String(url || '').trim();
  if (!/^https?:\/\//i.test(clean)) throw new Error('URL inválida');
  return { fileId: null, url: clean };
}

function priorityFor(version, quality) {
  const qualityRank = { '1080p': 0, '720p': 1, '480p': 2 };
  return (version === 'sub' ? 0 : 10) + (qualityRank[quality] ?? 3);
}

async function findEpisode(episodeKey) {
  const { rows } = await query(`
    SELECT e.id, e.episode_key, e.arc_id, a.slug AS arc_slug
    FROM episodes e
    JOIN arcs a ON a.id = e.arc_id
    WHERE e.episode_key = $1
    LIMIT 1
  `, [episodeKey]);
  return rows[0] || null;
}

async function refreshArc(client, arcId) {
  await client.query(`
    UPDATE episodes e
    SET available = EXISTS (
      SELECT 1 FROM sources s WHERE s.episode_id = e.id AND s.is_active = TRUE
    )
    WHERE e.arc_id = $1
  `, [arcId]);

  await client.query(`
    UPDATE arcs a
    SET episode_count = (SELECT COUNT(*) FROM episodes e WHERE e.arc_id = a.id),
        source_count = (
          SELECT COUNT(*) FROM sources s
          JOIN episodes e ON e.id = s.episode_id
          WHERE e.arc_id = a.id AND s.is_active = TRUE
        ),
        updated_at = NOW()
    WHERE a.id = $1
  `, [arcId]);
}

adminRouter.get(
  '/admin/status',
  asyncHandler(async (_req, res) => {
    const hash = await getAdminHash();
    res.setHeader('Cache-Control', 'no-store');
    res.json({ configured: Boolean(hash) });
  })
);

adminRouter.post(
  '/admin/setup',
  asyncHandler(async (req, res) => {
    const parsed = pinSchema.safeParse(req.body?.pin);
    if (!parsed.success) return res.status(400).json({ error: 'PIN inválido (4 a 8 dígitos)' });

    if (await getAdminHash()) {
      return res.status(409).json({ error: 'El PIN ya está configurado' });
    }

    const hash = await bcrypt.hash(parsed.data, 11);
    await setAdminHash(hash);
    return res.json({ ok: true, token: signAdminToken() });
  })
);

adminRouter.post(
  '/admin/login',
  asyncHandler(async (req, res) => {
    const parsed = pinSchema.safeParse(req.body?.pin);
    if (!parsed.success) return res.status(400).json({ error: 'PIN inválido' });

    const hash = await getAdminHash();
    if (!hash) return res.status(409).json({ error: 'El PIN aún no está configurado' });

    const valid = await bcrypt.compare(parsed.data, hash);
    if (!valid) return res.status(401).json({ error: 'PIN incorrecto' });

    return res.json({ ok: true, token: signAdminToken() });
  })
);

adminRouter.use(requireAdmin);

adminRouter.get('/admin/session', (req, res) => {
  res.json({ ok: true, role: req.admin?.role || 'admin' });
});

adminRouter.post(
  '/admin/publish-catalog',
  asyncHandler(async (_req, res) => {
    if (!r2Configured()) {
      return res.status(503).json({
        error: 'R2 no está configurado en el servidor',
        code: 'R2_NOT_CONFIGURED',
      });
    }
    try {
      const result = await publishCatalogToR2();
      return res.json({ ok: true, ...result });
    } catch (error) {
      console.error('[api] no se pudo publicar el catálogo:', error.message);
      return res.status(502).json({ error: 'No se pudo publicar el catálogo en R2' });
    }
  })
);

adminRouter.patch(
  '/admin/arcs/:slug/cover',
  asyncHandler(async (req, res) => {
    const parsed = z.object({
      coverKey: z.string().regex(/^[A-Za-z0-9_-]{1,64}$/, 'coverKey inválido').nullable(),
    }).safeParse(req.body ?? {});
    if (!parsed.success) {
      return res.status(400).json({ error: 'Portada inválida', details: parsed.error.flatten() });
    }

    const { rows } = await query(`
      UPDATE arcs
      SET cover_key = $1, updated_at = NOW()
      WHERE slug = $2
      RETURNING slug, cover_key
    `, [parsed.data.coverKey, req.params.slug]);

    if (!rows[0]) return res.status(404).json({ error: 'Arco no encontrado' });
    const meta = await touchCatalog();
    return res.json({
      ok: true,
      arc: { slug: rows[0].slug, coverKey: rows[0].cover_key },
      version: meta.version,
    });
  })
);

adminRouter.patch(
  '/admin/sagas/:slug/cover',
  asyncHandler(async (req, res) => {
    const parsed = z.object({
      coverKey: z.string().regex(/^[A-Za-z0-9_-]{1,64}$/, 'coverKey inválido').nullable(),
    }).safeParse(req.body ?? {});
    if (!parsed.success) {
      return res.status(400).json({ error: 'Portada inválida', details: parsed.error.flatten() });
    }

    const { rows } = await query(`
      UPDATE sagas
      SET cover_key = $1, updated_at = NOW()
      WHERE slug = $2
      RETURNING slug, cover_key
    `, [parsed.data.coverKey, req.params.slug]);

    if (!rows[0]) return res.status(404).json({ error: 'Saga no encontrada' });
    const meta = await touchCatalog();
    return res.json({
      ok: true,
      saga: { slug: rows[0].slug, coverKey: rows[0].cover_key },
      version: meta.version,
    });
  })
);

adminRouter.post(
  '/admin/change-pin',
  asyncHandler(async (req, res) => {
    const current = pinSchema.safeParse(req.body?.currentPin);
    const next = pinSchema.safeParse(req.body?.newPin);
    if (!current.success || !next.success) {
      return res.status(400).json({ error: 'PIN inválido (4 a 8 dígitos)' });
    }
    const hash = await getAdminHash();
    if (!hash) return res.status(409).json({ error: 'El PIN aún no está configurado' });
    if (!(await bcrypt.compare(current.data, hash))) {
      return res.status(401).json({ error: 'PIN actual incorrecto' });
    }
    await setAdminHash(await bcrypt.hash(next.data, 11));
    return res.json({ ok: true });
  })
);

adminRouter.post(
  '/admin/episodes/anime',
  asyncHandler(async (req, res) => {
    const parsed = episodeAnimeSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Datos inválidos', details: parsed.error.flatten() });
    }
    const items = parsed.data.items;

    const result = await withTransaction(async (client) => {
      let updated = 0;
      for (const item of items) {
        const value = item.animeEpisodes.trim() || null;
        const { rowCount } = await client.query(
          'UPDATE episodes SET anime_episodes = $1, updated_at = NOW() WHERE episode_key = $2',
          [value, item.episodeKey],
        );
        updated += rowCount || 0;
      }
      await touchCatalog(client);
      return { updated, total: items.length };
    });

    return res.json({ ok: true, ...result });
  })
);

adminRouter.post(
  '/admin/episodes',
  asyncHandler(async (req, res) => {
    const parsed = episodeCreateSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Datos de episodio inválidos', details: parsed.error.flatten() });
    }
    const { arcSlug, number, title, durationSeconds } = parsed.data;

    const { rows: arcRows } = await query('SELECT id, slug FROM arcs WHERE slug = $1 LIMIT 1', [arcSlug]);
    const arc = arcRows[0];
    if (!arc) return res.status(404).json({ error: 'Arco no encontrado' });

    const episodeKey = `${arc.slug}-${String(number).padStart(2, '0')}`;
    const { rows: existing } = await query('SELECT id FROM episodes WHERE episode_key = $1 LIMIT 1', [episodeKey]);
    if (existing[0]) return res.status(409).json({ error: 'Ese episodio ya existe' });

    const result = await withTransaction(async (client) => {
      const { rows } = await client.query(`
        INSERT INTO episodes (arc_id, episode_key, number, title, description, duration_seconds, order_index, available)
        VALUES ($1, $2, $3, $4, '', $5, $3, FALSE)
        RETURNING id, episode_key, number, title, duration_seconds, available
      `, [arc.id, episodeKey, number, title?.trim() || `Episodio ${number}`, durationSeconds || 0]);
      await refreshArc(client, arc.id);
      await touchCatalog(client);
      return rows[0];
    });

    return res.json({ ok: true, episode: result });
  })
);

adminRouter.patch(
  '/admin/episodes/:episodeKey',
  asyncHandler(async (req, res) => {
    const parsed = episodePatchSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Datos inválidos', details: parsed.error.flatten() });
    }
    const episode = await findEpisode(req.params.episodeKey);
    if (!episode) return res.status(404).json({ error: 'Episodio no encontrado' });

    const sets = [];
    const values = [];
    let index = 1;
    const data = parsed.data;
    if (data.title !== undefined) { sets.push(`title = $${index++}`); values.push(data.title.trim()); }
    if (data.description !== undefined) { sets.push(`description = $${index++}`); values.push(data.description.trim()); }
    if (data.durationSeconds !== undefined) { sets.push(`duration_seconds = $${index++}`); values.push(data.durationSeconds); }
    if (data.animeEpisodes !== undefined) { sets.push(`anime_episodes = $${index++}`); values.push(data.animeEpisodes.trim() || null); }
    if (data.available !== undefined) { sets.push(`available = $${index++}`); values.push(data.available); }
    values.push(episode.id);

    await withTransaction(async (client) => {
      await client.query(`UPDATE episodes SET ${sets.join(', ')}, updated_at = NOW() WHERE id = $${index}`, values);
      await refreshArc(client, episode.arc_id);
      await touchCatalog(client);
    });

    return res.json({ ok: true });
  })
);

adminRouter.post(
  '/admin/episodes/:episodeKey/sources',
  asyncHandler(async (req, res) => {
    const parsed = sourceSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Fuente inválida', details: parsed.error.flatten() });
    }
    const episode = await findEpisode(req.params.episodeKey);
    if (!episode) return res.status(404).json({ error: 'Episodio no encontrado' });

    let built;
    try {
      built = sourceUrl(parsed.data.provider, parsed.data.fileId, parsed.data.url);
    } catch (error) {
      return res.status(400).json({ error: error.message });
    }

    const version = parsed.data.version;
    const audioLang = parsed.data.audioLang || (version === 'sub' ? 'ja' : 'es');
    const subtitleLang = parsed.data.subtitleLang !== undefined
      ? parsed.data.subtitleLang
      : (version === 'sub' ? 'es-LatAm' : null);
    const versionLabel = parsed.data.versionLabel || (version === 'sub' ? 'Sub ES' : 'Dub ES');

    const source = await withTransaction(async (client) => {
      const { rows } = await client.query(`
        INSERT INTO sources (episode_id, provider, file_id, url, quality, audio_lang, subtitle_lang, version, version_label, priority, is_active)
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
        RETURNING id, quality, version, version_label, audio_lang, subtitle_lang, url, provider, priority
      `, [
        episode.id,
        parsed.data.provider,
        built.fileId,
        built.url,
        parsed.data.quality,
        audioLang,
        subtitleLang,
        version,
        versionLabel,
        priorityFor(version, parsed.data.quality),
      ]);
      await refreshArc(client, episode.arc_id);
      await touchCatalog(client);
      return rows[0];
    });

    return res.json({ ok: true, source });
  })
);

adminRouter.patch(
  '/admin/sources/:id',
  asyncHandler(async (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id < 1) return res.status(400).json({ error: 'ID inválido' });
    const parsed = sourcePatchSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Datos inválidos', details: parsed.error.flatten() });
    }

    const { rows: sourceRows } = await query('SELECT id, episode_id FROM sources WHERE id = $1 LIMIT 1', [id]);
    const existing = sourceRows[0];
    if (!existing) return res.status(404).json({ error: 'Fuente no encontrada' });

    const data = parsed.data;
    const sets = [];
    const values = [];
    let index = 1;

    if (data.quality !== undefined) { sets.push(`quality = $${index++}`); values.push(data.quality); }
    if (data.version !== undefined) { sets.push(`version = $${index++}`); values.push(data.version); }
    if (data.audioLang !== undefined) { sets.push(`audio_lang = $${index++}`); values.push(data.audioLang); }
    if (data.subtitleLang !== undefined) { sets.push(`subtitle_lang = $${index++}`); values.push(data.subtitleLang); }
    if (data.versionLabel !== undefined) { sets.push(`version_label = $${index++}`); values.push(data.versionLabel); }
    if (data.fileId !== undefined || data.url !== undefined) {
      let built;
      try {
        built = sourceUrl(data.fileId ? 'pixeldrain' : 'url', data.fileId, data.url);
      } catch (error) {
        return res.status(400).json({ error: error.message });
      }
      sets.push(`file_id = $${index++}`); values.push(built.fileId);
      sets.push(`url = $${index++}`); values.push(built.url);
    }
    if (data.quality !== undefined || data.version !== undefined) {
      const { rows: currentRows } = await query('SELECT quality, version FROM sources WHERE id = $1', [id]);
      const current = currentRows[0];
      const nextQuality = data.quality || current.quality;
      const nextVersion = data.version || current.version;
      sets.push(`priority = $${index++}`); values.push(priorityFor(nextVersion, nextQuality));
    }

    values.push(id);
    await withTransaction(async (client) => {
      await client.query(`UPDATE sources SET ${sets.join(', ')}, updated_at = NOW() WHERE id = $${index}`, values);
      const { rows: episodeRows } = await client.query('SELECT arc_id FROM episodes WHERE id = $1', [existing.episode_id]);
      await refreshArc(client, episodeRows[0].arc_id);
      await touchCatalog(client);
    });

    return res.json({ ok: true });
  })
);

adminRouter.delete(
  '/admin/sources/:id',
  asyncHandler(async (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id < 1) return res.status(400).json({ error: 'ID inválido' });

    const { rows } = await query('SELECT id, episode_id FROM sources WHERE id = $1 LIMIT 1', [id]);
    const source = rows[0];
    if (!source) return res.status(404).json({ error: 'Fuente no encontrada' });

    await withTransaction(async (client) => {
      await client.query('DELETE FROM sources WHERE id = $1', [id]);
      const { rows: episodeRows } = await client.query('SELECT arc_id FROM episodes WHERE id = $1', [source.episode_id]);
      await refreshArc(client, episodeRows[0].arc_id);
      await touchCatalog(client);
    });

    return res.json({ ok: true });
  })
);

adminRouter.post(
  '/admin/validate-source',
  asyncHandler(async (req, res) => {
    const provider = req.body?.provider === 'url' ? 'url' : 'pixeldrain';
    let target;
    try {
      target = sourceUrl(provider, req.body?.fileId, req.body?.url).url;
    } catch (error) {
      return res.status(400).json({ error: error.message });
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 8000);
    try {
      const response = await fetch(target, {
        method: 'HEAD',
        redirect: 'follow',
        signal: controller.signal,
        headers: { 'User-Agent': 'Nakama/1.0' },
      });
      return res.json({
        ok: response.ok,
        status: response.status,
        contentType: response.headers.get('content-type'),
        contentLength: response.headers.get('content-length'),
        finalUrl: response.url,
      });
    } catch (error) {
      return res.json({ ok: false, error: error.name === 'AbortError' ? 'Tiempo de espera agotado' : error.message });
    } finally {
      clearTimeout(timer);
    }
  })
);
