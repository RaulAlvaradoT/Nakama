import { flatEpisodes } from "./catalog";
import type { Arc, Catalog, EpisodeRef } from "../types/catalog";
import type { ProgressItem } from "./state";

export function resumePositionMs(item: ProgressItem | undefined): number {
  if (!item || item.watched) return 0;
  return item.positionMs > 5000 ? item.positionMs : 0;
}

export type ContinueWatchingItem = EpisodeRef & {
  progress: ProgressItem;
  positionMs: number;
};

export function continueWatching(
  catalog: Catalog,
  progress: Record<string, ProgressItem>,
): ContinueWatchingItem | null {
  let best: ContinueWatchingItem | null = null;
  for (const ref of flatEpisodes(catalog)) {
    const item = progress[ref.episode.episodeKey];
    if (!item || item.watched || item.positionMs <= 5000 || item.durationMs <= 0) continue;
    if (!best || item.updatedAt > best.progress.updatedAt) {
      best = { ...ref, progress: item, positionMs: item.positionMs };
    }
  }
  return best;
}

export function isEpisodeWatched(
  episodeKey: string,
  progress: Record<string, ProgressItem>,
): boolean {
  return progress[episodeKey]?.watched === true;
}

export function watchedCount(
  arc: Arc,
  progress: Record<string, ProgressItem>,
): number {
  return arc.episodes.filter((episode) => isEpisodeWatched(episode.episodeKey, progress))
    .length;
}
