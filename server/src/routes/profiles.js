import { Router } from 'express';
import { z } from 'zod';
import { query } from '../db.js';
import { requireHouseholdKey } from '../middleware/auth.js';
import { asyncHandler } from '../utils/async-handler.js';

export const profilesRouter = Router();

const PALETTE = ['#E11D2E', '#38BDF8', '#F6C453', '#34D399', '#A78BFA', '#FB7185'];
const AVATAR_PATTERN = /^[a-z0-9_]{1,32}$/;
const COLOR_PATTERN = /^#[0-9A-Fa-f]{6}$/;

const displayNameSchema = z.string().trim().min(1, 'El nombre es obligatorio').max(28, 'Máximo 28 caracteres');
const avatarKeySchema = z.string().regex(AVATAR_PATTERN, 'avatarKey inválido');
const colorSchema = z.string().regex(COLOR_PATTERN, 'Color inválido');

const createSchema = z.object({
  displayName: displayNameSchema,
  avatarKey: avatarKeySchema.optional().default('initial'),
  color: colorSchema.optional(),
});

const updateSchema = z.object({
  displayName: displayNameSchema.optional(),
  avatarKey: avatarKeySchema.optional(),
  color: colorSchema.optional(),
}).refine(
  (value) => value.displayName !== undefined || value.avatarKey !== undefined || value.color !== undefined,
  { message: 'No hay cambios que guardar' },
);

function mapProfile(row) {
  return {
    slug: row.slug,
    displayName: row.display_name,
    avatarKey: row.avatar_key,
    color: row.color,
  };
}

function slugify(value) {
  const base = value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 40);
  return base || 'perfil';
}

async function uniqueSlug(displayName) {
  const base = slugify(displayName);
  let slug = base;
  let suffix = 2;
  for (;;) {
    const { rowCount } = await query('SELECT 1 FROM profiles WHERE slug = $1 LIMIT 1', [slug]);
    if (rowCount === 0) return slug;
    slug = `${base}-${suffix}`;
    suffix += 1;
  }
}

async function updateProfile(req, res, body) {
  const parsed = updateSchema.safeParse(body ?? {});
  if (!parsed.success) {
    return res.status(400).json({ error: 'Datos de perfil inválidos', details: parsed.error.flatten() });
  }

  const { displayName, avatarKey, color } = parsed.data;
  const { rows } = await query(`
    UPDATE profiles
    SET display_name = COALESCE($1, display_name),
        avatar_key   = COALESCE($2, avatar_key),
        color        = COALESCE($3, color),
        updated_at   = NOW()
    WHERE slug = $4
    RETURNING slug, display_name, avatar_key, color
  `, [displayName ?? null, avatarKey ?? null, color ?? null, req.params.slug]);

  if (!rows[0]) return res.status(404).json({ error: 'Perfil no encontrado' });
  res.setHeader('Cache-Control', 'no-store');
  return res.json({ profile: mapProfile(rows[0]) });
}

profilesRouter.get(
  '/profiles',
  asyncHandler(async (_req, res) => {
    const { rows } = await query(`
      SELECT slug, display_name, avatar_key, color
      FROM profiles
      ORDER BY id
    `);
    res.setHeader('Cache-Control', 'no-store');
    res.json({ profiles: rows.map(mapProfile) });
  })
);

profilesRouter.post(
  '/profiles',
  requireHouseholdKey,
  asyncHandler(async (req, res) => {
    const parsed = createSchema.safeParse(req.body ?? {});
    if (!parsed.success) {
      return res.status(400).json({ error: 'Datos de perfil inválidos', details: parsed.error.flatten() });
    }

    const { displayName, avatarKey, color } = parsed.data;
    const slug = await uniqueSlug(displayName);
    const { rows: countRows } = await query('SELECT COUNT(*)::int AS n FROM profiles');
    const profileColor = color || PALETTE[countRows[0].n % PALETTE.length];

    const { rows } = await query(`
      INSERT INTO profiles (slug, display_name, avatar_key, color)
      VALUES ($1, $2, $3, $4)
      RETURNING slug, display_name, avatar_key, color
    `, [slug, displayName, avatarKey, profileColor]);

    res.status(201).setHeader('Cache-Control', 'no-store');
    return res.json({ profile: mapProfile(rows[0]) });
  })
);

profilesRouter.patch(
  '/profiles/:slug',
  requireHouseholdKey,
  asyncHandler(async (req, res) => updateProfile(req, res, req.body))
);

// Compatibilidad con versiones anteriores de la app.
profilesRouter.patch(
  '/profiles/:slug/avatar',
  requireHouseholdKey,
  asyncHandler(async (req, res) => updateProfile(req, res, { avatarKey: req.body?.avatarKey }))
);

profilesRouter.delete(
  '/profiles/:slug',
  requireHouseholdKey,
  asyncHandler(async (req, res) => {
    const { rows } = await query(
      'DELETE FROM profiles WHERE slug = $1 RETURNING slug',
      [req.params.slug],
    );
    if (!rows[0]) return res.status(404).json({ error: 'Perfil no encontrado' });
    res.setHeader('Cache-Control', 'no-store');
    return res.json({ ok: true });
  })
);
