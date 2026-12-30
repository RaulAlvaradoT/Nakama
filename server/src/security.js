import crypto from 'node:crypto';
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

export function generateDeviceToken() {
  return crypto.randomBytes(32).toString('hex');
}

export function hashDeviceToken(token) {
  return crypto.createHash('sha256').update(token).digest('hex');
}

export async function createDevice(tokenHash, label) {
  const { rows } = await query(
    'INSERT INTO devices (token_hash, label) VALUES ($1, $2) RETURNING id, label, created_at',
    [tokenHash, label],
  );
  return rows[0];
}

export async function findDeviceByToken(token) {
  const { rows } = await query(
    'SELECT id, label, created_at, last_seen_at FROM devices WHERE token_hash = $1 LIMIT 1',
    [hashDeviceToken(token)],
  );
  const device = rows[0];
  if (!device) return null;
  await query(
    "UPDATE devices SET last_seen_at = NOW() WHERE id = $1 AND last_seen_at < NOW() - INTERVAL '1 hour'",
    [device.id],
  );
  return device;
}

export async function listDevices() {
  const { rows } = await query(
    'SELECT id, label, created_at, last_seen_at FROM devices ORDER BY id DESC',
  );
  return rows;
}

export async function deleteDevice(id) {
  const { rows } = await query('DELETE FROM devices WHERE id = $1 RETURNING id', [id]);
  return rows[0] || null;
}
