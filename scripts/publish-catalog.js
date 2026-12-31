import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { AwsClient } from 'aws4fetch';
import { toPublicCatalog } from '../server/src/publicCatalog.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const API = process.env.NAKAMA_API_URL || 'https://api-production-380eeb59.up.railway.app';
const required = ['R2_ACCOUNT_ID', 'R2_ACCESS_KEY_ID', 'R2_SECRET_KEY', 'R2_BUCKET'];
for (const key of required) {
  if (!process.env[key]) {
    console.error(`Falta ${key}. Define las variables R2 en el entorno o en scripts/.env.`);
    process.exit(1);
  }
}

const s3 = new AwsClient({
  accessKeyId: process.env.R2_ACCESS_KEY_ID,
  secretAccessKey: process.env.R2_SECRET_KEY,
  service: 's3',
  region: 'auto',
});

const endpoint = `https://${process.env.R2_ACCOUNT_ID}.r2.cloudflarestorage.com/${process.env.R2_BUCKET}`;

async function upload(key, body, cacheControl, contentType = 'application/json') {
  const response = await s3.fetch(`${endpoint}/${key}`, {
    method: 'PUT',
    headers: {
      'Content-Type': contentType,
      'Cache-Control': cacheControl,
    },
    body,
  });
  if (!response.ok) {
    const text = await response.text().catch(() => '');
    throw new Error(`R2 ${key}: HTTP ${response.status} ${text}`);
  }
  console.log(`R2 ${key} OK (${(Buffer.byteLength(body) / 1024).toFixed(1)} KB)`);
}

(async () => {
  const versionResponse = await fetch(`${API}/api/v1/catalog/version`);
  if (!versionResponse.ok) {
    throw new Error(`API version: HTTP ${versionResponse.status}`);
  }
  const version = await versionResponse.json();
  if (!version.version || version.version === '0') {
    throw new Error('La API no tiene una versión de catálogo válida.');
  }

  const catalogResponse = await fetch(`${API}/api/v1/catalog`);
  if (!catalogResponse.ok) {
    throw new Error(`API catalog: HTTP ${catalogResponse.status}`);
  }
  const catalogText = await catalogResponse.text();
  const catalog = JSON.parse(catalogText);
  if (catalog.version !== version.version) {
    throw new Error('La versión del catálogo cambió durante la publicación. Reintenta.');
  }

  await upload('catalog.json', catalogText, 'public, max-age=31536000, immutable');
  await upload(
    'public-catalog.json',
    JSON.stringify(toPublicCatalog(catalog)),
    'public, max-age=60',
  );
  await upload(
    'version.json',
    JSON.stringify({ version: version.version, updatedAt: version.updatedAt || new Date().toISOString() }),
    'public, max-age=60',
  );

  console.log(`Catálogo publicado: versión ${version.version}`);
})().catch((error) => {
  console.error('ERROR', error.message);
  process.exit(1);
});
