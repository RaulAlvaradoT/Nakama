import { Router } from 'express';
import { z } from 'zod';
import { query, withTransaction } from '../db.js';
import { requireHouseholdKey } from '../middleware/auth.js';
import { asyncHandler } from '../utils/async-handler.js';

export const progressRouter = Router();

const itemSchema = z.object({
  episodeKey: z.string().min(1).max(120),
  positionMs: z.number().int().min(0).max(24 * 60 * 60 * 1000),
  durationMs: z.number().int().min(0).max(24 * 60 * 60 * 1000),
  watched: z.boolean().default(false),
});

const payloadSchema = z.object({
  items: z.array(itemSchema).max(500),
});

async function findProfile(slug) {
  const { rows } = await query('SELECT id, slug FROM profiles WHERE slug = $1 LIMIT 1', [slug]);
  return rows[0] || null;
}

progressRouter.get(
  '/progress/:profileSlug',
  requireHouseholdKey,
  asyncHandler(async (req, res) => {
    const profile = await findProfile(req.params.profileSlug);
    if (!profile) return res.status(404).json({ error: 'Perfil no encontrado' });

    const { rows } = await query(`
      SELECT episode_key, position_ms, duration_ms, watched, updated_at
      FROM progress
      WHERE profile_id = $1
      ORDER BY updated_at DESC
    `, [profile.id]);

    return res.json({
      profile: profile.slug,
      items: rows.map((row) => ({
        episodeKey: row.episode_key,
        positionMs: Number(row.position_ms),
        durationMs: Number(row.duration_ms),
        watched: row.watched,
        updatedAt: row.updated_at,
      })),
    });
  })
);

progressRouter.delete(
  '/progress/:profileSlug',
  requireHouseholdKey,
  asyncHandler(async (req, res) => {
    const profile = await findProfile(req.params.profileSlug);
    if (!profile) return res.status(404).json({ error: 'Perfil no encontrado' });

    await query('DELETE FROM progress WHERE profile_id = $1', [profile.id]);
    return res.json({ ok: true });
  })
);

progressRouter.put(
  '/progress/:profileSlug',
  requireHouseholdKey,
  asyncHandler(async (req, res) => {
    const parsed = payloadSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Datos de progreso inválidos', details: parsed.error.flatten() });
    }

    const profile = await findProfile(req.params.profileSlug);
    if (!profile) return res.status(404).json({ error: 'Perfil no encontrado' });

    const items = parsed.data.items;
    if (items.length === 0) return res.json({ ok: true, saved: 0 });

    await withTransaction(async (client) => {
      for (const item of items) {
        const duration = Math.max(0, item.durationMs);
        const position = duration > 0 ? Math.min(item.positionMs, duration) : item.positionMs;
        await client.query(`
          INSERT INTO progress (profile_id, episode_key, position_ms, duration_ms, watched, updated_at)
          VALUES ($1, $2, $3, $4, $5, NOW())
          ON CONFLICT (profile_id, episode_key) DO UPDATE SET
            position_ms = EXCLUDED.position_ms,
            duration_ms = EXCLUDED.duration_ms,
            watched     = EXCLUDED.watched,
            updated_at  = NOW()
        `, [profile.id, item.episodeKey, position, duration, item.watched]);
      }
    });

    return res.json({ ok: true, saved: items.length });
  })
);
