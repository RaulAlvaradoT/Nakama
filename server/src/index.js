import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import compression from 'compression';
import rateLimit from 'express-rate-limit';
import { config } from './config.js';
import { initDb, pool } from './db.js';
import { seedIfNeeded } from './seed.js';
import { catalogRouter } from './routes/catalog.js';
import { profilesRouter } from './routes/profiles.js';
import { progressRouter } from './routes/progress.js';
import { adminRouter } from './routes/admin.js';
import { authRouter } from './routes/auth.js';

const app = express();
app.set('trust proxy', 1);
app.disable('x-powered-by');

app.use(helmet({ crossOriginResourcePolicy: false }));
const corsOrigins = config.corsOrigin
  .split(',')
  .map((value) => value.trim())
  .filter(Boolean);
app.use(cors(corsOrigins.length ? { origin: corsOrigins } : { origin: false }));
app.use(compression());
app.use(express.json({ limit: '256kb' }));

app.use((req, res, next) => {
  if (req.path === '/health') return next();
  const started = Date.now();
  res.on('finish', () => {
    const ms = Date.now() - started;
    console.log(`[api] ${req.method} ${req.originalUrl} ${res.statusCode} ${ms}ms`);
  });
  return next();
});

const generalLimiter = rateLimit({
  windowMs: 60_000,
  limit: 300,
  standardHeaders: true,
  legacyHeaders: false,
  skip: (req) => req.path === '/health',
});

const adminLimiter = rateLimit({
  windowMs: 15 * 60_000,
  limit: 12,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: 'Demasiados intentos. Espera unos minutos.' },
});

app.use(generalLimiter);

app.get('/health', async (_req, res) => {
  try {
    await pool.query('SELECT 1');
    res.json({ ok: true, service: 'nakama-api', time: new Date().toISOString() });
  } catch (error) {
    res.status(503).json({ ok: false, error: error.message });
  }
});

app.get('/', (_req, res) => {
  res.json({
    name: 'Nakama API',
    version: '1.0.0',
    endpoints: ['/health', '/api/v1/catalog', '/api/v1/catalog/version', '/api/v1/auth/pair', '/api/v1/profiles', '/api/v1/progress/:profileSlug', '/api/v1/admin'],
  });
});

app.use('/api/v1/admin/login', adminLimiter);
app.use('/api/v1/admin/setup', adminLimiter);
app.use('/api/v1/auth/pair', adminLimiter);
app.use('/api/v1', authRouter);
app.use('/api/v1', catalogRouter);
app.use('/api/v1', profilesRouter);
app.use('/api/v1', progressRouter);
app.use('/api/v1', adminRouter);

app.use((req, res) => {
  res.status(404).json({ error: 'Ruta no encontrada' });
});

app.use((error, _req, res, _next) => {
  if (error?.type === 'entity.too.large') {
    return res.status(413).json({ error: 'Cuerpo de la petición demasiado grande' });
  }
  console.error('[api] error:', error);
  if (res.headersSent) return;
  return res.status(500).json({ error: config.nodeEnv === 'production' ? 'Error interno' : error.message });
});

let server;

async function start() {
  await initDb();
  if (config.seedOnStart) {
    const seeded = await seedIfNeeded();
    if (seeded) console.log('[api] catálogo sembrado:', seeded);
  }
  server = app.listen(config.port, '0.0.0.0', () => {
    console.log(`[api] Nakama API escuchando en :${config.port} (${config.nodeEnv})`);
  });
}

async function shutdown(signal) {
  console.log(`[api] ${signal} recibido, cerrando...`);
  if (server) await new Promise((resolve) => server.close(resolve));
  await pool.end();
  process.exit(0);
}

process.on('SIGTERM', () => shutdown('SIGTERM'));
process.on('SIGINT', () => shutdown('SIGINT'));

start().catch((error) => {
  console.error('[api] no se pudo arrancar:', error);
  process.exit(1);
});
