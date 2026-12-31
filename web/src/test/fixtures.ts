import type {
  Arc,
  Catalog,
  Episode,
  EpisodeRef,
  Saga,
  Source,
} from "../types/catalog";
import type { ProgressItem, WebState } from "../lib/state";

export function makeSource(overrides: Partial<Source> = {}): Source {
  return {
    id: 0,
    provider: "pixeldrain",
    fileId: null,
    quality: "1080p",
    version: "sub",
    versionLabel: "Sub ES",
    audioLang: null,
    subtitleLang: null,
    url: "https://pixeldrain.com/api/file/test",
    priority: 0,
    ...overrides,
  };
}

export function makeEpisode(overrides: Partial<Episode> = {}): Episode {
  return {
    episodeKey: "ep-1",
    number: 1,
    title: "Episodio 1",
    description: "",
    durationSeconds: 60,
    animeEpisodes: "",
    available: true,
    sources: [makeSource()],
    ...overrides,
  };
}

export function makeArc(overrides: Partial<Arc> = {}): Arc {
  const episodes = overrides.episodes ?? [makeEpisode()];
  return {
    slug: "arc-1",
    title: "Arco 1",
    description: "",
    status: "available",
    order: 0,
    episodeCount: episodes.length,
    sourceCount: episodes.reduce((sum, episode) => sum + episode.sources.length, 0),
    episodes,
    ...overrides,
  };
}

export function makeSaga(overrides: Partial<Saga> = {}): Saga {
  const arcs = overrides.arcs ?? [makeArc()];
  return {
    slug: "saga-1",
    title: "Saga 1",
    description: "",
    order: 0,
    arcCount: arcs.length,
    episodeCount: arcs.reduce((sum, arc) => sum + arc.episodes.length, 0),
    arcs,
    ...overrides,
  };
}

export function makeCatalog(overrides: Partial<Catalog> = {}): Catalog {
  return {
    version: "v-test",
    generatedAt: "2026-12-30T00:00:00.000Z",
    sagas: [makeSaga()],
    ...overrides,
  };
}

export function makeProgress(overrides: Partial<ProgressItem> = {}): ProgressItem {
  return {
    positionMs: 60_000,
    durationMs: 100_000,
    watched: false,
    updatedAt: 1,
    ...overrides,
  };
}

export function makeState(overrides: Partial<WebState> = {}): WebState {
  return {
    profiles: [],
    activeProfileId: null,
    progress: {},
    ...overrides,
  };
}

export function makeRef(episode: Episode, saga?: Saga, arc?: Arc): EpisodeRef {
  const finalSaga = saga ?? makeSaga();
  const finalArc = arc ?? finalSaga.arcs[0];
  return { saga: finalSaga, arc: finalArc, episode };
}
