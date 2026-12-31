import { Link } from "react-router-dom";
import { formatDuration, isPlayable } from "../lib/catalog";
import type { Episode } from "../types/catalog";
import type { ProgressItem } from "../lib/state";
import { TvIcon } from "./Icons";

interface EpisodeRowProps {
  episode: Episode;
  progress?: ProgressItem;
  selected?: boolean;
  onPreview?: (episodeKey: string) => void;
}

export default function EpisodeRow({
  episode,
  progress,
  selected = false,
  onPreview,
}: EpisodeRowProps) {
  const playable = isPlayable(episode);
  const watched = progress?.watched === true;
  const inProgress = !watched && progress !== undefined && progress.positionMs > 0;
  const number = String(episode.number).padStart(2, "0");
  const animeEpisodes = episode.animeEpisodes.trim();

  const body = (
    <>
      <span className="episode-number" aria-hidden="true">
        {number}
      </span>
      <span className="episode-main">
        <span className="episode-title">{episode.title}</span>
        <span className="episode-meta">{formatDuration(episode.durationSeconds)}</span>
        {animeEpisodes.length > 0 && (
          <span className="episode-anime">
            <TvIcon className="episode-anime-icon" />
            <span>{animeEpisodes}</span>
          </span>
        )}
      </span>
      {!playable ? (
        <span className="episode-badge episode-badge--soon">Próximamente</span>
      ) : watched ? (
        <span className="episode-badge episode-badge--watched">Visto</span>
      ) : inProgress ? (
        <span className="episode-badge episode-badge--progress">En curso</span>
      ) : null}
    </>
  );

  if (!playable) {
    return (
      <div
        className={`episode-row is-disabled${selected ? " is-selected" : ""}`}
        aria-disabled="true"
        onMouseEnter={() => onPreview?.(episode.episodeKey)}
      >
        {body}
      </div>
    );
  }

  return (
    <Link
      className={`episode-row${selected ? " is-selected" : ""}`}
      to={`/ver/${episode.episodeKey}`}
      aria-label={`Episodio ${episode.number}: ${episode.title}`}
      onMouseEnter={() => onPreview?.(episode.episodeKey)}
      onFocus={() => onPreview?.(episode.episodeKey)}
      onClick={() => onPreview?.(episode.episodeKey)}
    >
      {body}
    </Link>
  );
}
