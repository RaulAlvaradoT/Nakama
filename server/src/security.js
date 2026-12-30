import bcrypt from 'bcryptjs';
import { query } from './db.js';

export async function getAdminHash() {
  const { rows } = await query("SELECT value FROM settings WHERE key = 'admin_pin_hash' LIMIT 1");
  return rows[0]?.value?.hash || null;
}

export async function setAdminHash(hash) {
  await query(
    `INSERT INTO settings (key, value, updated_at)
     VALUES ('admin_pin_hash', $1, NOW())
     ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()`,
    [{ hash }],
  );
}

export async function verifyAdminPin(pin) {
  const hash = await getAdminHash();
  if (!hash) return { ok: false, status: 409, error: 'El PIN aún no está configurado' };
  const valid = await bcrypt.compare(pin, hash);
  if (!valid) return { ok: false, status: 401, error: 'PIN incorrecto' };
  return { ok: true };
}
