import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useApp } from "../app/useApp";
import BackButton from "../components/BackButton";
import Cover from "../components/Cover";
import EpisodeRow from "../components/EpisodeRow";
import { PlayIcon, TvIcon } from "../components/Icons";
import {
  episodeCountLabel,
  findArc,
  formatDuration,
  isPlayable,
  statusLabel,
} from "../lib/catalog";
import { watchedCount } from "../lib/progress";
import NotFoundScreen from "./NotFoundScreen";

export default function ArcScreen() {
  const { slug } = useParams();
  const { catalog, activeProfile, state } = useApp();
  const [selectedKey, setSelectedKey] = useState<string | null>(null);

  if (!catalog || !activeProfile) return null;

  const found = slug ? findArc(catalog, slug) : null;
  if (!found) return <NotFoundScreen />;

  const { saga, arc } = found;
  const progress = state.progress[activeProfile.id] ?? {};
  const watched = watchedCount(arc, progress);
  const firstPlayable = arc.episodes.find(isPlayable) ?? null;
  const resumable = arc.episodes
    .filter((episode) => {
      const item = progress[episode.episodeKey];
      return (
        item !== undefined &&
        !item.watched &&
        item.positionMs > 5000 &&
        item.durationMs > 0
      );
    })
    .sort(
      (a, b) =>
        (progress[b.episodeKey]?.updatedAt ?? 0) -
        (progress[a.episodeKey]?.updatedAt ?? 0),
    )[0] ?? null;
  const target = resumable ?? firstPlayable;
  const selected =
    (selectedKey
      ? arc.episodes.find((episode) => episode.episodeKey === selectedKey)
      : undefined) ??
    target ??
    arc.episodes[0] ??
    null;

  const selectedProgress = selected ? progress[selected.episodeKey] : undefined;
  const selectedPlayable = selected ? isPlayable(selected) : false;
  const selectedWatched = selectedProgress?.watched === true;
  const selectedInProgress =
    !selectedWatched &&
    selectedProgress !== undefined &&
    selectedProgress.positionMs > 5000;
  const selectedStatus = !selected
    ? ""
    : !selectedPlayable
      ? "Próximamente"
      : selectedWatched
        ? "Visto"
        : selectedInProgress
          ? "En curso"
          : "Disponible";
  const actionLabel = !selectedPlayable
    ? "Próximamente"
    : selectedWatched
      ? "Volver a ver"
      : selectedInProgress
        ? "Reanudar"
        : "Reproducir";
  const selectedAnime = selected?.animeEpisodes.trim() ?? "";

  return (
    <section className="arc-page" aria-labelledby="arc-title">
      <div className="arc-topbar">
        <BackButton to={`/saga/${saga.slug}`} label={`Volver a ${saga.title}`} />
        <h1 id="arc-title">{arc.title}</h1>
      </div>

      <div className="arc-layout">
        <div className="arc-detail-panel">
          <div className="arc-cover">
            <Cover
              sagaSlug={saga.slug}
              alt={`Portada de ${saga.title}`}
              className="arc-cover-img"
              sizes="(max-width: 900px) 100vw, 58vw"
              priority
            />
          </div>
          <div className="arc-info">
            <p className="eyebrow">
              {saga.title} · {statusLabel(arc.status)}
            </p>
            <p className="arc-meta">
              {episodeCountLabel(arc.episodes.length)} · {watched} vistos
            </p>
            {arc.description && <p className="arc-description">{arc.description}</p>}

            {selected && (
              <div className="episode-detail" role="region" aria-label="Detalle del episodio">
                <p className="episode-detail-kicker">
                  EPISODIO {String(selected.number).padStart(2, "0")}
                </p>
                <h2 className="episode-detail-title">{selected.title}</h2>
                <p className="episode-detail-meta">
                  <span>{formatDuration(selected.durationSeconds)}</span>
                  <span> · </span>
                  <span>{selectedStatus}</span>
                </p>
                {selectedAnime.length > 0 && (
                  <p className="episode-detail-anime">
                    <TvIcon className="episode-detail-anime-icon" />
                    <span>{selectedAnime}</span>
                  </p>
                )}
                {selected.description && (
                  <p className="episode-detail-description">{selected.description}</p>
                )}
              </div>
            )}

            {selectedPlayable && selected ? (
              <Link className="btn btn-primary" to={`/ver/${selected.episodeKey}`}>
                <PlayIcon />
                {actionLabel}
              </Link>
            ) : (
              <button type="button" className="btn btn-primary" disabled>
                <PlayIcon />
                {actionLabel}
              </button>
            )}
          </div>
        </div>

        <aside className="arc-episodes-panel" aria-label="Episodios">
          <div className="episodes-head">
            <h2>Episodios</h2>
            <span className="muted">
              {watched} vistos · {arc.episodes.length} en total
            </span>
          </div>
          <div className="episode-list">
            {arc.episodes.map((episode) => (
              <EpisodeRow
                key={episode.episodeKey}
                episode={episode}
                progress={progress[episode.episodeKey]}
                selected={selected?.episodeKey === episode.episodeKey}
                onPreview={setSelectedKey}
              />
            ))}
          </div>
        </aside>
      </div>
    </section>
  );
}
