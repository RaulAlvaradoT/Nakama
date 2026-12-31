import { Link } from "react-router-dom";
import { useApp } from "../app/useApp";
import SagaCard from "../components/SagaCard";
import { PlayIcon } from "../components/Icons";
import { sagaCoverUrl } from "../lib/assets";
import { formatDuration } from "../lib/catalog";
import { continueWatching } from "../lib/progress";

export default function HomeScreen() {
  const { catalog, activeProfile, state } = useApp();
  if (!catalog || !activeProfile) return null;

  const progress = state.progress[activeProfile.id] ?? {};
  const continueItem = continueWatching(catalog, progress);
  const sagas = [...catalog.sagas].sort((a, b) => a.order - b.order);
  const featured = sagas[0] ?? null;
  const heroSaga = continueItem?.saga ?? featured;
  const heroCover = heroSaga ? sagaCoverUrl(heroSaga.slug, true) : null;
  const heroCoverNormal = heroSaga ? sagaCoverUrl(heroSaga.slug, false) : null;

  return (
    <>
      <section className="hero" aria-labelledby="hero-title">
        {heroCover && (
          <img
            className="hero-cover"
            src={heroCover}
            srcSet={heroCoverNormal ? `${heroCoverNormal} 800w, ${heroCover} 1600w` : undefined}
            sizes="100vw"
            width={1600}
            height={900}
            alt=""
            fetchPriority="high"
            decoding="async"
          />
        )}
        <div className="hero-shade" aria-hidden="true" />
        <div className="hero-content">
          {continueItem ? (
            <>
              <p className="eyebrow">
                CONTINUAR VIENDO · EPISODIO {continueItem.episode.number}
              </p>
              <h1 id="hero-title">{continueItem.arc.title}</h1>
              <p className="hero-meta">
                <span>{continueItem.episode.title}</span>
                <span> · {formatDuration(continueItem.episode.durationSeconds)}</span>
              </p>
              {continueItem.progress.durationMs > 0 && (
                <progress
                  className="hero-progress"
                  value={Math.min(
                    continueItem.positionMs,
                    continueItem.progress.durationMs,
                  )}
                  max={continueItem.progress.durationMs}
                  aria-label="Progreso del episodio"
                />
              )}
              <div className="hero-actions">
                <Link
                  className="btn btn-primary"
                  to={`/ver/${continueItem.episode.episodeKey}`}
                >
                  <PlayIcon />
                  Reanudar
                </Link>
                <Link className="btn btn-ghost" to={`/arco/${continueItem.arc.slug}`}>
                  Ver arco
                </Link>
              </div>
            </>
          ) : featured ? (
            <>
              <p className="eyebrow">SAGA DESTACADA</p>
              <h1 id="hero-title">{featured.title}</h1>
              {featured.description && (
                <p className="hero-description">{featured.description}</p>
              )}
              <div className="hero-actions">
                <Link className="btn btn-primary" to={`/saga/${featured.slug}`}>
                  Ver saga
                </Link>
              </div>
            </>
          ) : (
            <h1 id="hero-title">Sin sagas disponibles</h1>
          )}
        </div>
      </section>

      <section className="saga-grid-section" aria-label="Sagas">
        <div className="saga-grid">
          {sagas.map((saga) => (
            <SagaCard key={saga.slug} saga={saga} />
          ))}
        </div>
      </section>
    </>
  );
}
