import 'dotenv/config';

const nodeEnv = process.env.NODE_ENV || 'development';

function required(name, fallback = '') {
  const value = process.env[name] || fallback;
  if (!value) throw new Error(`Falta la variable de entorno ${name}`);
  return value;
}

const jwtSecret = process.env.JWT_SECRET || (nodeEnv === 'production' ? '' : 'nakama-dev-secret-change-me-32-chars-min');
if (nodeEnv === 'production' && (!jwtSecret || jwtSecret.length < 32)) {
  throw new Error('JWT_SECRET debe tener al menos 32 caracteres en producción');
}
if (nodeEnv !== 'production' && jwtSecret.length < 32) {
  throw new Error('JWT_SECRET debe tener al menos 32 caracteres');
}

export const config = {
  nodeEnv,
  port: Number(process.env.PORT) || 3000,
  databaseUrl: required('DATABASE_URL'),
  pgSsl: process.env.PGSSL === 'true',
  jwtSecret,
  householdKey: process.env.NAKAMA_KEY || '',
  adminPin: process.env.ADMIN_PIN || '',
  r2PublicUrl: (process.env.R2_PUBLIC_URL || '').replace(/\/$/, ''),
  coverLargeBase: (process.env.COVER_LARGE_BASE || '').replace(/\/$/, ''),
  seedOnStart: process.env.SEED_ON_START === 'true',
  seedForce: process.env.SEED_FORCE === 'true',
  seedPath: process.env.CATALOG_SEED_PATH || '',
  catalogCacheSeconds: Number(process.env.CATALOG_CACHE_SECONDS) || 60,
};
