import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { catalogSchema, type Catalog } from "../types/catalog";
import {
  arcCountLabel,
  bestSource,
  episodeCountLabel,
  findArc,
  findEpisode,
  findSaga,
  flatEpisodes,
  formatClock,
  formatDuration,
  isPlayable,
  nextAvailableEpisode,
  searchCatalog,
  sortedSources,
  sourceLabel,
  streamUrl,
  statusLabel,
} from "./catalog";
import { STREAM_PROXY_BASE } from "../../shared/stream";
import { makeArc, makeCatalog, makeEpisode, makeProgress, makeSaga, makeSource } from "../test/fixtures";
import type { ProgressItem } from "./state";

function readSeed(): unknown {
  const seedPath = resolve(process.cwd(), "../data/catalog.seed.json");
  return JSON.parse(readFileSync(seedPath, "utf8"));
}

function seedCatalog(): Catalog {
  return catalogSchema.parse(readSeed());
}

describe("catalogSchema", () => {
  it("valida el catálogo semilla real y descarta las portadas personales", () => {
    const catalog = catalogSchema.parse(readSeed());
    expect(catalog.sagas).toHaveLength(11);
    expect("coverKey" in catalog.sagas[0]).toBe(false);
    expect("coverUrl" in catalog.sagas[0]).toBe(false);
    expect("coverKey" in catalog.sagas[0].arcs[0]).toBe(false);
    expect("coverLargeUrl" in catalog.sagas[0].arcs[0]).toBe(false);
  });

  it("rellena los valores por defecto como Android", () => {
    const catalog = catalogSchema.parse({
      version: "v",
      sagas: [
        {
          slug: "s",
          title: "S",
          arcs: [
            {
              slug: "a",
              title: "A",
              episodes: [
                {
                  episodeKey: "e",
                  number: 1,
                  title: "E",
                  sources: [{ url: "https://pixeldrain.com/api/file/x" }],
                },
              ],
            },
          ],
        },
      ],
    });
    const episode = catalog.sagas[0].arcs[0].episodes[0];
    expect(catalog.sagas[0].description).toBe("");
    expect(catalog.sagas[0].arcs[0].status).toBe("available");
    expect(catalog.sagas[0].arcs[0].episodeCount).toBe(0);
    expect(episode.available).toBe(false);
    expect(episode.sources).toHaveLength(1);
    expect(episode.sources[0]).toMatchObject({
      id: 0,
      provider: "pixeldrain",
      quality: "",
      version: "sub",
      versionLabel: "Sub ES",
      priority: 0,
    });
  });
});

describe("selectores de catálogo", () => {
  it("encuentra sagas, arcos y episodios del catálogo semilla", () => {
    const catalog = seedCatalog();
    expect(findSaga(catalog, "east-blue")?.title).toBe("East Blue");
    expect(findSaga(catalog, "no-existe")).toBeNull();
    const arc = findArc(catalog, "romance-dawn");
    expect(arc?.saga.title).toBe("East Blue");
    expect(arc?.arc.title).toBe("Romance Dawn");
    expect(findArc(catalog, "no-existe")).toBeNull();
    expect(findEpisode(catalog, "romance-dawn-01")?.arc.slug).toBe("romance-dawn");
    expect(findEpisode(catalog, "no-existe")).toBeNull();
  });

  it("flatEpisodes devuelve todos los episodios en orden", () => {
    const catalog = seedCatalog();
    const expected = catalog.sagas.reduce(
      (total, saga) =>
        total + saga.arcs.reduce((sum, arc) => sum + arc.episodes.length, 0),
      0,
    );
    expect(flatEpisodes(catalog)).toHaveLength(expected);
  });
});

describe("fuentes", () => {
  it("bestSource prefiere sub 1080p sobre dub 1080p y sub 720p", () => {
    const episode = makeEpisode({
      sources: [
        makeSource({ quality: "1080p", version: "dub", versionLabel: "Dub ES", priority: 0 }),
        makeSource({ quality: "720p", version: "sub", priority: 1 }),
        makeSource({ quality: "1080p", version: "sub", priority: 2 }),
      ],
    });
    expect(bestSource(episode)).toMatchObject({ quality: "1080p", version: "sub" });
  });

  it("bestSource ordena calidades 1080p, 720p, 480p y luego otras", () => {
    const episode = makeEpisode({
      sources: [
        makeSource({ quality: "otra", version: "sub" }),
        makeSource({ quality: "480p", version: "sub" }),
        makeSource({ quality: "720p", version: "sub" }),
        makeSource({ quality: "1080p", version: "dub", versionLabel: "Dub ES" }),
      ],
    });
    expect(bestSource(episode)?.quality).toBe("720p");
    expect(bestSource(makeEpisode({ sources: [] }))).toBeNull();
  });

  it("sortedSources ordena sub antes que dub y calidades 1080p, 720p, 480p y otras", () => {
    const episode = makeEpisode({
      sources: [
        makeSource({ quality: "1080p", version: "dub", versionLabel: "Dub ES" }),
        makeSource({ quality: "480p", version: "sub" }),
        makeSource({ quality: "720p", version: "sub" }),
        makeSource({ quality: "1080p", version: "sub" }),
      ],
    });
    expect(sortedSources(episode).map((source) => `${source.version}-${source.quality}`)).toEqual([
      "sub-1080p",
      "sub-720p",
      "sub-480p",
      "dub-1080p",
    ]);
    expect(sortedSources(makeEpisode({ sources: [] }))).toEqual([]);
  });

  it("streamUrl usa el proxy de Vercel para Pixeldrain y conserva URLs de otros proveedores", () => {
    expect(
      streamUrl(
        makeSource({
          provider: "pixeldrain",
          fileId: "jjAv2tAf",
          url: "https://pixeldrain.com/api/file/jjAv2tAf",
        }),
      ),
    ).toBe(`${STREAM_PROXY_BASE}/api/stream/jjAv2tAf`);
    expect(
      streamUrl(
        makeSource({
          provider: "pixeldrain",
          fileId: null,
          url: "https://pixeldrain.com/api/file/abc123",
        }),
      ),
    ).toBe(`${STREAM_PROXY_BASE}/api/stream/abc123`);
    expect(
      streamUrl(
        makeSource({
          provider: "otro",
          fileId: null,
          url: "https://example.com/video.mp4",
        }),
      ),
    ).toBe("https://example.com/video.mp4");
  });

  it("sourceLabel une versión y calidad omitiendo partes vacías", () => {
    expect(sourceLabel(makeSource({ versionLabel: "Sub ES", quality: "1080p" }))).toBe("Sub ES · 1080p");
    expect(sourceLabel(makeSource({ versionLabel: "", quality: "720p" }))).toBe("720p");
    expect(sourceLabel(makeSource({ versionLabel: "Dub ES", quality: "" }))).toBe("Dub ES");
  });

  it("isPlayable es falso sin fuentes aunque available sea true", () => {
    expect(isPlayable(makeEpisode({ sources: [] }))).toBe(false);
    expect(isPlayable(makeEpisode({ available: false, sources: [] }))).toBe(false);
    expect(isPlayable(makeEpisode())).toBe(true);
  });
});

describe("nextAvailableEpisode", () => {
  it("salta episodios sin fuentes y devuelve null al final", () => {
    const ep1 = makeEpisode({ episodeKey: "ep-1", number: 1 });
    const ep2 = makeEpisode({ episodeKey: "ep-2", number: 2, available: true, sources: [] });
    const ep3 = makeEpisode({ episodeKey: "ep-3", number: 3 });
    const catalog = makeCatalog({
      sagas: [makeSaga({ arcs: [makeArc({ episodes: [ep1, ep2, ep3] })] })],
    });
    expect(nextAvailableEpisode(catalog, "ep-1")?.episode.episodeKey).toBe("ep-3");
    expect(nextAvailableEpisode(catalog, "ep-3")).toBeNull();
    expect(nextAvailableEpisode(catalog, "no-existe")).toBeNull();
  });
});

describe("etiquetas y formatos", () => {
  it("formatea duraciones y relojes", () => {
    expect(formatDuration(0)).toBe("--:--");
    expect(formatDuration(-5)).toBe("--:--");
    expect(formatDuration(59)).toBe("0:59");
    expect(formatDuration(60)).toBe("1:00");
    expect(formatDuration(3599)).toBe("59:59");
    expect(formatDuration(3600)).toBe("1:00:00");
    expect(formatDuration(3661)).toBe("1:01:01");
    expect(formatClock(59_000)).toBe("0:59");
    expect(formatClock(3_600_000)).toBe("1:00:00");
    expect(formatClock(0)).toBe("--:--");
  });

  it("etiqueta estados y conteos en singular y plural", () => {
    expect(statusLabel("wip")).toBe("En producción");
    expect(statusLabel("redoing")).toBe("En revisión");
    expect(statusLabel("available")).toBe("Disponible");
    expect(statusLabel("otro")).toBe("Disponible");
    expect(arcCountLabel(1)).toBe("1 arco");
    expect(arcCountLabel(2)).toBe("2 arcos");
    expect(episodeCountLabel(1)).toBe("1 episodio");
    expect(episodeCountLabel(0)).toBe("0 episodios");
  });
});

describe("searchCatalog", () => {
  const ep1 = makeEpisode({ episodeKey: "rd-01", number: 1, title: "El amanecer", sources: [makeSource()] });
  const ep2 = makeEpisode({ episodeKey: "rd-02", number: 2, title: "El hombre", available: false, sources: [] });
  const ep3 = makeEpisode({ episodeKey: "or-01", number: 1, title: "Orange", sources: [makeSource()] });
  const catalog = makeCatalog({
    sagas: [
      makeSaga({
        slug: "east-blue",
        title: "East Blue",
        arcs: [
          makeArc({ slug: "romance-dawn", title: "Romance Dawn", episodes: [ep1, ep2] }),
          makeArc({ slug: "orange-town", title: "Orange Town", episodes: [ep3] }),
        ],
      }),
      makeSaga({
        slug: "arabasta",
        title: "Arabasta",
        arcs: [makeArc({ slug: "isla", title: "Isla de la fruta", episodes: [makeEpisode({ episodeKey: "ar-01", title: "Desierto" })] })],
      }),
    ],
  });

  it("devuelve listas vacías con query en blanco", () => {
    expect(searchCatalog(catalog, "   ", "all", {})).toEqual({
      sagas: [],
      arcs: [],
      episodes: [],
    });
  });

  it("busca por saga, arco, título de episodio y número exacto", () => {
    const romance = searchCatalog(catalog, "romance", "all", {});
    expect(romance.sagas).toEqual([]);
    expect(romance.arcs.map((entry) => entry.arc.slug)).toEqual(["romance-dawn"]);
    expect(romance.episodes.map((entry) => entry.episode.episodeKey)).toEqual(["rd-01", "rd-02"]);

    const east = searchCatalog(catalog, "EAST", "all", {});
    expect(east.sagas.map((saga) => saga.slug)).toEqual(["east-blue"]);
    expect(east.arcs).toEqual([]);
    expect(east.episodes).toEqual([]);

    const numberTwo = searchCatalog(catalog, "2", "all", {});
    expect(numberTwo.episodes.map((entry) => entry.episode.episodeKey)).toEqual(["rd-02"]);

    const desert = searchCatalog(catalog, "desierto", "all", {});
    expect(desert.episodes.map((entry) => entry.episode.episodeKey)).toEqual(["ar-01"]);
  });

  it("aplica filtros de episodios según el progreso y solo muestra sagas/arcos en Todo", () => {
    const progress: Record<string, ProgressItem> = {
      "rd-01": makeProgress({ watched: true }),
    };
    expect(searchCatalog(catalog, "romance", "pending", progress).episodes.map((e) => e.episode.episodeKey)).toEqual(["rd-02"]);
    expect(searchCatalog(catalog, "romance", "pending", progress).arcs).toEqual([]);
    expect(searchCatalog(catalog, "romance", "watched", progress).episodes.map((e) => e.episode.episodeKey)).toEqual(["rd-01"]);
    expect(searchCatalog(catalog, "romance", "available", progress).episodes.map((e) => e.episode.episodeKey)).toEqual(["rd-01"]);
    expect(searchCatalog(catalog, "romance", "all", progress).arcs).toHaveLength(1);
    expect(searchCatalog(catalog, "romance", "all", progress).sagas).toEqual([]);
  });
});
