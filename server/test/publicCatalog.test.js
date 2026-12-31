import test from 'node:test';
import assert from 'node:assert/strict';
import { toPublicCatalog } from '../src/publicCatalog.js';

const sampleCatalog = {
  version: 'v1',
  generatedAt: '2026-12-30T00:00:00.000Z',
  sagas: [
    {
      slug: 'east-blue',
      title: 'East Blue',
      coverKey: 'EASTBLUE',
      coverUrl: 'https://example.com/EASTBLUE.webp',
      coverLargeUrl: 'https://example.com/1920/EASTBLUE.webp',
      arcs: [
        {
          slug: 'romance-dawn',
          title: 'Romance Dawn',
          coverKey: 'ROMANCE',
          coverUrl: 'https://example.com/ROMANCE.webp',
          coverLargeUrl: 'https://example.com/1920/ROMANCE.webp',
          episodes: [
            {
              episodeKey: 'romance-dawn-01',
              number: 1,
              title: 'El amanecer de la aventura',
              durationSeconds: 1077,
              animeEpisodes: 'Episode of East Blue',
              available: true,
              sources: [
                {
                  provider: 'pixeldrain',
                  fileId: 'abc',
                  url: 'https://pixeldrain.com/api/file/abc',
                  quality: '1080p',
                  version: 'sub',
                  versionLabel: 'Sub ES',
                  priority: 0,
                },
              ],
            },
          ],
        },
      ],
    },
  ],
};

test('elimina portadas personales de sagas y arcos sin mutar el original', () => {
  const result = toPublicCatalog(sampleCatalog);
  const serialized = JSON.stringify(result);

  assert.equal(serialized.includes('coverKey'), false);
  assert.equal(serialized.includes('coverUrl'), false);
  assert.equal(serialized.includes('coverLargeUrl'), false);

  assert.equal(result.version, 'v1');
  assert.equal(result.generatedAt, '2026-12-30T00:00:00.000Z');
  assert.equal(result.sagas[0].title, 'East Blue');
  assert.equal(result.sagas[0].arcs[0].title, 'Romance Dawn');
  assert.deepEqual(result.sagas[0].arcs[0].episodes, sampleCatalog.sagas[0].arcs[0].episodes);
  assert.equal(result.sagas[0].arcs[0].episodes[0].animeEpisodes, 'Episode of East Blue');

  assert.equal(sampleCatalog.sagas[0].coverKey, 'EASTBLUE');
  assert.equal(sampleCatalog.sagas[0].arcs[0].coverKey, 'ROMANCE');
});

test('tolera catalogos sin sagas', () => {
  assert.deepEqual(toPublicCatalog({ version: 'v1' }), {
    version: 'v1',
    generatedAt: undefined,
    sagas: [],
  });
});
