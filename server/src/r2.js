import { AwsClient } from 'aws4fetch';
import { config } from './config.js';
import { getCatalog, getCatalogVersion } from './catalog.js';
import { toPublicCatalog } from './publicCatalog.js';

export function r2Configured() {
  return Boolean(
    config.r2AccountId &&
    config.r2Bucket &&
    config.r2AccessKeyId &&
    config.r2SecretKey,
  );
}

export async function publishCatalogToR2() {
  if (!r2Configured()) throw new Error('R2 no está configurado en el servidor');

  const meta = await getCatalogVersion();
  if (!meta.version || meta.version === '0') {
    throw new Error('El catálogo no tiene una versión válida');
  }
  const catalog = await getCatalog();
  if (catalog.version !== meta.version) {
    throw new Error('La versión del catálogo cambió durante la publicación');
  }

  const client = new AwsClient({
    accessKeyId: config.r2AccessKeyId,
    secretAccessKey: config.r2SecretKey,
    service: 's3',
    region: 'auto',
  });
  const base = `https://${config.r2AccountId}.r2.cloudflarestorage.com/${config.r2Bucket}`;

  async function put(key, body, cacheControl) {
    const response = await client.fetch(`${base}/${key}`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        'Cache-Control': cacheControl,
      },
      body,
    });
    if (!response.ok) {
      const text = await response.text().catch(() => '');
      throw new Error(`R2 ${key}: HTTP ${response.status} ${text}`.trim());
    }
  }

  const catalogText = JSON.stringify(catalog);
  const publicCatalogText = JSON.stringify(toPublicCatalog(catalog));
  const versionText = JSON.stringify({
    version: meta.version,
    updatedAt: meta.updatedAt,
  });

  await put('catalog.json', catalogText, 'public, max-age=31536000, immutable');
  await put('public-catalog.json', publicCatalogText, 'public, max-age=60');
  await put('version.json', versionText, 'public, max-age=60');

  return {
    version: meta.version,
    updatedAt: meta.updatedAt,
    bytes: Buffer.byteLength(catalogText),
    publicBytes: Buffer.byteLength(publicCatalogText),
  };
}
