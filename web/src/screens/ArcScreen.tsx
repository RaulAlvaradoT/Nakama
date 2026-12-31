import { Link, useParams } from "react-router-dom";
import { useApp } from "../app/useApp";
import Cover from "../components/Cover";
import EpisodeRow from "../components/EpisodeRow";
import {
  episodeCountLabel,
  findArc,
  isPlayable,
  statusLabel,
} from "../lib/catalog";
import { watchedCount } from "../lib/progress";
import NotFoundScreen from "./NotFoundScreen";

export default function ArcScreen() {
  const { slug } = useParams();
  const { catalog, activeProfile, state } = useApp();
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
  const actionLabel = resumable ? "Reanudar" : "Reproducir";

  return (
    <section className="arc-page" aria-labelledby="arc-title">
      <div className="arc-top">
        <div className="arc-cover">
          <Cover
            sagaSlug={saga.slug}
            alt={`Portada de ${saga.title}`}
            className="arc-cover-img"
            sizes="(max-width: 900px) 100vw, 46vw"
            priority
          />
        </div>
        <div className="arc-info">
          <Link className="back-link" to={`/saga/${saga.slug}`}>
            ← {saga.title}
          </Link>
          <p className="eyebrow">ARCO · {statusLabel(arc.status)}</p>
          <h1 id="arc-title">{arc.title}</h1>
          <p className="arc-meta">
            {episodeCountLabel(arc.episodes.length)} · {watched} vistos
          </p>
          {arc.description && <p className="arc-description">{arc.description}</p>}
          {target ? (
            <Link className="btn btn-primary" to={`/ver/${target.episodeKey}`}>
              {actionLabel}
            </Link>
          ) : (
            <button type="button" className="btn btn-primary" disabled>
              {actionLabel}
            </button>
          )}
        </div>
      </div>

      <div className="episodes-section">
        <div className="section-head">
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
            />
          ))}
        </div>
      </div>
    </section>
  );
}
