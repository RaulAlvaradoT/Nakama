import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import * as cheerio from 'cheerio';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const CACHE = path.join(ROOT, 'data', 'cache');
const OUT = path.join(ROOT, 'data');

const readJson = (name) => JSON.parse(fs.readFileSync(path.join(CACHE, name), 'utf8'));
const html = fs.readFileSync(path.join(CACHE, 'watch-es.html'), 'utf8');
const $ = cheerio.load(html);

const metaArcs = readJson('arcs.min.json').en.filter((a) => a.part >= 1 && a.part <= 36);
const metaEpisodes = readJson('episodes.min.json');
const statusJson = readJson('status.json');

const SAGA_DEFS = [
  { slug: 'east-blue', title: 'East Blue', coverKey: 'EASTBLUE', description: 'Luffy zarpa, recluta a sus primeros nakamas y entra en la Grand Line.' },
  { slug: 'arabasta', title: 'Arabasta', coverKey: 'ARABASTA', description: 'El desierto, Baroque Works y una princesa que necesita ayuda.' },
  { slug: 'skypiea', title: 'Skypiea', coverKey: 'SKYPIEA', description: 'Una isla en el cielo, oro, diales y un dios que no quiere compartir.' },
  { slug: 'water-seven', title: 'Water 7', coverKey: 'WATER7', description: 'Astilleros, CP9 y una despedida que cambia la tripulación.' },
  { slug: 'thriller-bark', title: 'Thriller Bark', coverKey: 'THRILLER', description: 'Un barco fantasma, sombras robadas y un nuevo nakama.' },
  { slug: 'summit-war', title: 'Guerra de Marineford', coverKey: 'MARINEFORD', description: 'Sabaody, Impel Down y la guerra que parte el mundo.' },
  { slug: 'fishman-island', title: 'Isla Gyojin', coverKey: 'GYOJIN', description: 'Bajo el mar, una isla, una profecía y el primer paso al Nuevo Mundo.' },
  { slug: 'dressrosa', title: 'Dressrosa', coverKey: 'Dressrosa', description: 'Punk Hazard, un rey de juguete y la isla que baila.' },
  { slug: 'four-emperors', title: 'Yonko', coverKey: 'WANO', description: 'Zou, Whole Cake y Wano: la ruta hacia los Yonko.' },
  { slug: 'final-saga', title: 'Saga Final', coverKey: null, description: 'Egghead y el futuro del mundo.' },
  { slug: 'especiales', title: 'Especiales', coverKey: null, description: 'Historias alternativas, especiales y April Fools.' },
];

const SAGA_SLUG_BY_META = new Map([
  ['East Blue', 'east-blue'],
  ['Arabasta', 'arabasta'],
  ['Skypiea', 'skypiea'],
  ['Water Seven', 'water-seven'],
  ['Thriller Bark', 'thriller-bark'],
  ['Summit War', 'summit-war'],
  ['Fishman Island', 'fishman-island'],
  ['Dressrosa', 'dressrosa'],
  ['Four Emperors', 'four-emperors'],
  ['Final Saga', 'final-saga'],
]);

const ARC_COVERS = new Map([
  ['Drum Island', 'DRUM'],
  ['Alabasta', 'ARABASTA'],
  ['Skypiea', 'SKYPIEA'],
  ['Water Seven', 'WATER7'],
  ['Thriller Bark', 'THRILLER'],
  ['Marineford', 'MARINEFORD'],
  ['Fishman Island', 'GYOJIN'],
  ['Punk Hazard', 'PUNK'],
  ['Dressrosa', 'Dressrosa'],
  ['Zou', 'ZOU'],
  ['Whole Cake Island', 'CAKE'],
  ['Wano', 'WANO'],
]);

const ARC_TITLE_OVERRIDES = new Map([
  ['Ciudad Orange', 'Orange Town'],
  ['Villa Syrup', 'Syrup Village'],
  ['Las aventuras de los Piratas de Buggy', "Buggy's Crew"],
  ['El diario de la lucha de Koby-Meppo', 'Koby-Meppo'],
  ['Isla de Drum', 'Drum Island'],
  ['Archipiélago Sabaody', 'Sabaody'],
  ['Si fueras a salir de viaje... Las aventuras de los Sombrero de Paja', 'Straw Hats'],
  ['3D2Y', 'Post-War'],
  ['Levely', 'Reverie'],
  ['País de Wa', 'Wano'],
  ['Isla Gunkan 01 (Día de los inocentes 2025)', 'Warship Island 01'],
]);

const QUALITY_RANK = { '480p': 1, '720p': 2, '1080p': 3 };

function slugify(value) {
  return String(value)
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
}

function textOf(el) {
  return $(el).text().replace(/\s+/g, ' ').trim();
}

function normalizeAnimeEpisodes(value) {
  return String(value || '')
    .replace(/\s+/g, ' ')
    .replace(/\s+(?:y|and)\s+/gi, ', ')
    .replace(/\s*,\s*/g, ', ')
    .trim();
}

function parseCoveredAnime(item) {
  let value = '';
  item.find('span.sr-only').each((_, el) => {
    const label = textOf(el);
    if (!/episodios del anime incluidos|covered anime episodes|anime episodes included/i.test(label)) {
      return;
    }
    const full = textOf($(el).parent());
    const cleaned = full.startsWith(label) ? full.slice(label.length).trim() : full.replace(label, '').trim();
    if (cleaned) value = cleaned;
  });
  return normalizeAnimeEpisodes(value);
}

function parseDuration(text) {
  if (!text) return 0;
  const hours = text.match(/(\d+)\s*h/i);
  const minutes = text.match(/(\d+)\s*min/i);
  return (hours ? Number(hours[1]) * 3600 : 0) + (minutes ? Number(minutes[1]) * 60 : 0);
}

function normalizeStatus(value, arcText = '') {
  if (/en progreso/i.test(arcText)) return 'wip';
  if (/work in progress/i.test(value || '')) return 'wip';
  if (/to be redone/i.test(value || '')) return 'redoing';
  return 'available';
}

const durationMap = new Map();
for (const value of Object.values(metaEpisodes)) {
  if (!value || value.extended || !value.arc || !value.episode) continue;
  const key = `${value.arc}-${Number(value.episode)}`;
  const current = durationMap.get(key) || 0;
  if ((value.duration || 0) > current) durationMap.set(key, value.duration);
}

const domArcs = [];
$('main h2').each((_, h2) => {
  const heading = $(h2);
  const title = textOf(h2);
  if (!title) return;
  const li = heading.closest('li');
  if (!li.length) return;
  domArcs.push({ title, li, heading });
});

if (domArcs.length < 38) {
  throw new Error(`Expected at least 38 arc sections, found ${domArcs.length}`);
}

function parseEpisode(li, arcPart) {
  const el = li;
  const id = el.attribs?.id || '';
  if (!id || id.startsWith('download-')) return null;

  const item = $(el);
  const rawNumber = el.attribs?.value || id.match(/-(\d+)$/)?.[1] || '0';
  const number = Number(rawNumber) || 0;

  const h3Text = textOf(item.find('h3').first());
  let title = h3Text.replace(/^\s*\d+\s*:\s*/, '').trim();
  if (title === h3Text) title = h3Text.replace(/^\s*\d+\s+/, '').trim();
  if (!title) title = `Episodio ${number}`;

  const description = textOf(item.find('p').first());
  const durationText = item
    .find('span')
    .toArray()
    .map((span) => textOf(span))
    .find((value) => /\bmin\b/i.test(value) && !/incluidos/i.test(value)) || '';
  const durationSeconds = arcPart
    ? (durationMap.get(`${arcPart}-${number}`) || parseDuration(durationText))
    : parseDuration(durationText);

  const sources = [];
  item.find('ul[aria-label="Opciones para ver y descargar"] > li').each((_, groupEl) => {
    const group = $(groupEl);
    const label = textOf(group.find('span.font-semibold').first()) || textOf(group.find('span').first());
    const lower = label.toLowerCase();
    let version = null;
    if (lower.includes('subt') && lower.includes('español')) version = 'sub';
    else if (lower.includes('doblaje') && lower.includes('español')) version = 'dub';
    if (!version) return;

    group.find('ul a[href*="pixeldrain.net/u/"]').each((_, linkEl) => {
      const link = $(linkEl);
      const href = link.attr('href') || '';
      const fileId = href.split('/u/')[1]?.split(/[/?#]/)[0];
      if (!fileId) return;
      const qualityText = textOf(link.find('span.font-semibold')) || textOf(link);
      const quality = qualityText.match(/(480p|720p|1080p)/i)?.[1]?.toLowerCase();
      if (!quality) return;
      const key = `${version}-${quality}`;
      if (sources.some((source) => source._key === key)) return;
      sources.push({
        _key: key,
        provider: 'pixeldrain',
        fileId,
        url: `https://pixeldrain.com/api/file/${fileId}`,
        quality,
        audioLang: version === 'sub' ? 'ja' : 'es',
        subtitleLang: version === 'sub' ? 'es-LatAm' : null,
        version,
        versionLabel: version === 'sub' ? 'Sub ES' : 'Dub ES',
        priority: 0,
      });
    });
  });

  sources.sort((a, b) => {
    if (a.version !== b.version) return a.version === 'sub' ? -1 : 1;
    return QUALITY_RANK[b.quality] - QUALITY_RANK[a.quality];
  });
  sources.forEach((source, index) => {
    source.priority = index;
    delete source._key;
  });

  return {
    episodeKey: id,
    number,
    title,
    description,
    durationSeconds,
    animeEpisodes: parseCoveredAnime(item),
    available: sources.length > 0,
    sources,
  };
}

function parseArc(domArc, meta, order) {
  const arcText = textOf(domArc.li);
  const siteTitle = domArc.title.replace(/^Especial:\s*/i, '');
  const title = ARC_TITLE_OVERRIDES.get(siteTitle) || siteTitle;
  const description = textOf(domArc.li.find('p').first());
  let episodeNodes = domArc.li.find('details li[id]').toArray();
  if (!episodeNodes.length) episodeNodes = domArc.li.find('li[id][value]').toArray();
  episodeNodes = episodeNodes.filter((el) => !el.attribs?.id?.startsWith('download-'));

  const episodes = episodeNodes.map((el) => parseEpisode(el, meta?.part || 0)).filter(Boolean);
  const firstEpisodeKey = episodes[0]?.episodeKey || '';
  const fallbackSlug = slugify(domArc.title.replace(/^Especial:\s*/i, ''));
  const slug = firstEpisodeKey ? firstEpisodeKey.replace(/-\d+$/, '') : fallbackSlug;

  const info = meta?.info || {};
  const status = normalizeStatus(info.status, arcText);
  const mangaChapters = info.manga_chapters || '';
  const animeEpisodes = info.anime_episodes || '';
  const resolution = info.resolution || '';
  const coverKey = meta ? (ARC_COVERS.get(meta.title) || null) : null;

  if (!episodes.length) {
    const durationText = arcText.match(/Duración\s+(.+?)(?:[A-ZÁÉÍÓÚÑ]|$)/)?.[1] || '';
    episodes.push({
      episodeKey: `${slug}-01`,
      number: 1,
      title,
      description,
      durationSeconds: parseDuration(durationText) || 1440,
      animeEpisodes: '',
      available: false,
      sources: [],
    });
  }

  return {
    slug,
    title,
    siteTitle,
    originalTitle: meta?.title || domArc.title,
    description,
    order,
    coverKey,
    status,
    mangaChapters,
    animeEpisodes,
    resolution,
    episodes,
  };
}

const mainArcs = domArcs.slice(0, 36).map((domArc, index) => {
  const meta = metaArcs[index];
  if (!meta) throw new Error(`No metadata for arc ${index + 1}`);
  const arc = parseArc(domArc, meta, meta.part);
  arc.sagaSlug = SAGA_SLUG_BY_META.get(meta.saga);
  if (!arc.sagaSlug) throw new Error(`No saga mapping for ${meta.saga}`);
  return arc;
});

const specialArcs = domArcs.slice(36).map((domArc, index) => {
  const arc = parseArc(domArc, null, 37 + index);
  arc.sagaSlug = 'especiales';
  return arc;
});

const allArcs = [...mainArcs, ...specialArcs];
const episodeKeys = new Set();
for (const arc of allArcs) {
  for (const episode of arc.episodes) {
    if (episodeKeys.has(episode.episodeKey)) throw new Error(`Duplicate episode key: ${episode.episodeKey}`);
    episodeKeys.add(episode.episodeKey);
    for (const source of episode.sources) {
      if (!QUALITY_RANK[source.quality]) throw new Error(`Invalid quality ${source.quality} in ${episode.episodeKey}`);
      if (!source.fileId) throw new Error(`Empty file ID in ${episode.episodeKey}`);
    }
  }
}

const sagas = SAGA_DEFS.map((saga, index) => {
  const arcs = allArcs
    .filter((arc) => arc.sagaSlug === saga.slug)
    .sort((a, b) => a.order - b.order)
    .map((arc) => ({
      ...arc,
      episodeCount: arc.episodes.length,
      sourceCount: arc.episodes.reduce((sum, ep) => sum + ep.sources.length, 0),
    }));
  return {
    slug: saga.slug,
    title: saga.title,
    description: saga.description,
    coverKey: saga.coverKey,
    order: index + 1,
    arcs,
    arcCount: arcs.length,
    episodeCount: arcs.reduce((sum, arc) => sum + arc.episodes.length, 0),
  };
});

const statsBySaga = sagas.map((saga) => ({
  saga: saga.title,
  arcs: saga.arcCount,
  episodes: saga.episodeCount,
  sources: saga.arcs.reduce((sum, arc) => sum + arc.sourceCount, 0),
  episodesWithoutSources: saga.arcs.reduce((sum, arc) => sum + arc.episodes.filter((ep) => !ep.available).length, 0),
}));

const allEpisodes = allArcs.flatMap((arc) => arc.episodes);
const allSources = allEpisodes.flatMap((ep) => ep.sources);
const missingSpanish = allEpisodes.filter((ep) => !ep.available).map((ep) => ep.episodeKey);

const sourcesByQuality = {};
const sourcesByVersion = {};
for (const source of allSources) {
  sourcesByQuality[source.quality] = (sourcesByQuality[source.quality] || 0) + 1;
  sourcesByVersion[source.version] = (sourcesByVersion[source.version] || 0) + 1;
}

const catalog = {
  version: "1",
  generatedAt: new Date().toISOString(),
  sourceVersion: statusJson.version || null,
  sagas,
};

const stats = {
  generatedAt: catalog.generatedAt,
  sourceVersion: catalog.sourceVersion,
  sagas: sagas.length,
  arcs: allArcs.length,
  mainArcs: mainArcs.length,
  specialArcs: specialArcs.length,
  episodes: allEpisodes.length,
  episodesWithSources: allEpisodes.filter((ep) => ep.available).length,
  episodesWithAnime: allEpisodes.filter((ep) => ep.animeEpisodes).length,
  episodesWithoutSources: missingSpanish.length,
  sources: allSources.length,
  sourcesByQuality,
  sourcesByVersion,
  bySaga: statsBySaga,
  missingSpanish,
  coverKeysUsed: [...new Set([
    ...sagas.map((s) => s.coverKey),
    ...sagas.flatMap((s) => s.arcs.map((a) => a.coverKey)),
  ].filter(Boolean))].sort(),
  firstEpisode: allEpisodes[0],
};

fs.writeFileSync(path.join(OUT, 'catalog.seed.json'), JSON.stringify(catalog));
fs.writeFileSync(path.join(OUT, 'catalog.stats.json'), JSON.stringify(stats, null, 2));

console.log('Catalogo generado');
console.log(`Sagas: ${stats.sagas} | Arcos: ${stats.arcs} (${stats.mainArcs} + ${stats.specialArcs}) | Episodios: ${stats.episodes} | Fuentes: ${stats.sources}`);
console.log(`Con fuentes: ${stats.episodesWithSources} | Sin fuentes: ${stats.episodesWithoutSources}`);
console.log(`Con anime original: ${stats.episodesWithAnime}/${stats.episodes}`);
console.log('Calidades:', sourcesByQuality);
console.log('Versiones:', sourcesByVersion);
console.log('Por saga:');
for (const row of statsBySaga) console.log(`  ${row.saga}: ${row.arcs} arcos, ${row.episodes} eps, ${row.sources} fuentes, ${row.episodesWithoutSources} sin fuente`);
console.log('Primer episodio:', JSON.stringify(stats.firstEpisode, null, 2).slice(0, 1200));
