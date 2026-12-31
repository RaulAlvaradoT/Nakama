import type { ArcRef, Catalog, Episode, EpisodeRef, Saga, Source } from "../types/catalog";
import type { ProgressItem } from "./state";
import { STREAM_PROXY_BASE } from "../../shared/stream";

export { STREAM_PROXY_BASE };

export type SearchFilter = "all" | "pending" | "watched" | "available";

export interface SearchResults {
  sagas: Saga[];
  arcs: ArcRef[];
  episodes: EpisodeRef[];
}

export function flatEpisodes(catalog: Catalog): EpisodeRef[] {
  const refs: EpisodeRef[] = [];
  for (const saga of catalog.sagas) {
    for (const arc of saga.arcs) {
      for (const episode of arc.episodes) {
        refs.push({ saga, arc, episode });
      }
    }
  }
  return refs;
}

export function findSaga(catalog: Catalog, slug: string): Saga | null {
  return catalog.sagas.find((saga) => saga.slug === slug) ?? null;
}

export function findArc(catalog: Catalog, slug: string): ArcRef | null {
  for (const saga of catalog.sagas) {
    const arc = saga.arcs.find((item) => item.slug === slug);
    if (arc) return { saga, arc };
  }
  return null;
}

export function findEpisode(catalog: Catalog, episodeKey: string): EpisodeRef | null {
  for (const saga of catalog.sagas) {
    for (const arc of saga.arcs) {
      const episode = arc.episodes.find((item) => item.episodeKey === episodeKey);
      if (episode) return { saga, arc, episode };
    }
  }
  return null;
}

export function isPlayable(episode: Episode): boolean {
  return episode.sources.length > 0;
}

function sourceRank(source: Source): number {
  const versionRank = source.version === "sub" ? 0 : 1;
  const qualityRank =
    source.quality === "1080p"
      ? 0
      : source.quality === "720p"
        ? 1
        : source.quality === "480p"
          ? 2
          : 3;
  return versionRank * 10 + qualityRank;
}

export function sortedSources(episode: Episode): Source[] {
  return [...episode.sources].sort((a, b) => sourceRank(a) - sourceRank(b));
}

export function bestSource(episode: Episode): Source | null {
  return sortedSources(episode)[0] ?? null;
}

export function streamUrl(source: Source): string {
  if (source.provider === "pixeldrain") {
    const explicit =
      source.fileId && /^[A-Za-z0-9]+$/.test(source.fileId) ? source.fileId : null;
    const derived = source.url.match(/\/api\/file\/([A-Za-z0-9]+)/)?.[1] ?? null;
    const fileId = explicit ?? derived;
    if (fileId) return `${STREAM_PROXY_BASE}/api/stream/${fileId}`;
  }
  return source.url;
}

export function sourceLabel(source: Source): string {
  return [source.versionLabel, source.quality]
    .filter((part) => part.trim().length > 0)
    .join(" · ");
}

export function nextAvailableEpisode(
  catalog: Catalog,
  episodeKey: string,
): EpisodeRef | null {
  const episodes = flatEpisodes(catalog);
  const index = episodes.findIndex((ref) => ref.episode.episodeKey === episodeKey);
  if (index < 0) return null;
  for (let cursor = index + 1; cursor < episodes.length; cursor += 1) {
    if (isPlayable(episodes[cursor].episode)) return episodes[cursor];
  }
  return null;
}

export function statusLabel(status: string): string {
  if (status === "wip") return "En producción";
  if (status === "redoing") return "En revisión";
  return "Disponible";
}

export function arcCountLabel(count: number): string {
  return count === 1 ? "1 arco" : `${count} arcos`;
}

export function episodeCountLabel(count: number): string {
  return count === 1 ? "1 episodio" : `${count} episodios`;
}

export function formatDuration(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds <= 0) return "--:--";
  const total = Math.floor(seconds);
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const remainder = total % 60;
  if (hours > 0) {
    return `${hours}:${String(minutes).padStart(2, "0")}:${String(remainder).padStart(2, "0")}`;
  }
  return `${minutes}:${String(remainder).padStart(2, "0")}`;
}

export function formatClock(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return "--:--";
  return formatDuration(Math.floor(ms / 1000));
}

export function searchCatalog(
  catalog: Catalog,
  query: string,
  filter: SearchFilter,
  progress: Record<string, ProgressItem>,
): SearchResults {
  const normalized = query.trim().toLowerCase();
  if (!normalized) return { sagas: [], arcs: [], episodes: [] };

  const sagas = catalog.sagas.filter((saga) =>
    saga.title.toLowerCase().includes(normalized),
  );

  const arcs: ArcRef[] = [];
  for (const saga of catalog.sagas) {
    for (const arc of saga.arcs) {
      if (arc.title.toLowerCase().includes(normalized)) arcs.push({ saga, arc });
    }
  }

  const episodes: EpisodeRef[] = [];
  for (const saga of catalog.sagas) {
    for (const arc of saga.arcs) {
      for (const episode of arc.episodes) {
        const matches =
          episode.title.toLowerCase().includes(normalized) ||
          arc.title.toLowerCase().includes(normalized) ||
          String(episode.number) === normalized;
        if (matches) episodes.push({ saga, arc, episode });
      }
    }
  }

  const filteredEpisodes = episodes.filter(({ episode }) => {
    if (filter === "pending") return progress[episode.episodeKey]?.watched !== true;
    if (filter === "watched") return progress[episode.episodeKey]?.watched === true;
    if (filter === "available") return isPlayable(episode);
    return true;
  });

  return {
    sagas: filter === "all" ? sagas : [],
    arcs: filter === "all" ? arcs : [],
    episodes: filteredEpisodes,
  };
}
