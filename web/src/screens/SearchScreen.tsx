import { useId, useState } from "react";
import { Link } from "react-router-dom";
import { useApp } from "../app/useApp";
import Cover from "../components/Cover";
import {
  arcCountLabel,
  episodeCountLabel,
  formatDuration,
  isPlayable,
  searchCatalog,
  type SearchFilter,
} from "../lib/catalog";

const FILTERS: Array<{ value: SearchFilter; label: string }> = [
  { value: "all", label: "Todo" },
  { value: "pending", label: "Pendientes" },
  { value: "watched", label: "Vistos" },
  { value: "available", label: "Disponibles" },
];

export default function SearchScreen() {
  const { catalog, activeProfile, state } = useApp();
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<SearchFilter>("all");
  const inputId = useId();

  if (!catalog || !activeProfile) return null;

  const progress = state.progress[activeProfile.id] ?? {};
  const normalized = query.trim();
  const results = searchCatalog(catalog, query, filter, progress);
  const hasAny =
    results.sagas.length > 0 || results.arcs.length > 0 || results.episodes.length > 0;

  return (
    <section className="search-page" aria-labelledby="search-title">
      <header className="screen-head">
        <p className="eyebrow">CATÁLOGO COMPLETO</p>
        <h1 id="search-title">Buscar</h1>
      </header>

      <div className="search-bar">
        <label className="sr-only" htmlFor={inputId}>
          Buscar saga, arco o episodio
        </label>
        <input
          id={inputId}
          className="search-input"
          type="search"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Saga, arco o episodio…"
          autoComplete="off"
        />
      </div>

      <div className="chip-row" role="group" aria-label="Filtros">
        {FILTERS.map((item) => (
          <button
            key={item.value}
            type="button"
            className={`chip${filter === item.value ? " is-active" : ""}`}
            aria-pressed={filter === item.value}
            onClick={() => setFilter(item.value)}
          >
            {item.label}
          </button>
        ))}
      </div>

      {normalized.length === 0 ? (
        <p className="search-help muted">
          Busca por saga, arco, episodio o número. También puedes filtrar por lo que te
          falta.
        </p>
      ) : !hasAny ? (
        <div className="search-empty">
          <h2>Sin resultados</h2>
          <p className="muted">Prueba con otro arco, episodio o número.</p>
        </div>
      ) : (
        <div className="search-results">
          {results.sagas.length > 0 && (
            <section aria-labelledby="results-sagas">
              <h2 className="result-heading" id="results-sagas">
                Sagas
              </h2>
              <div className="result-list">
                {results.sagas.map((saga) => (
                  <Link
                    key={saga.slug}
                    className="search-row"
                    to={`/saga/${saga.slug}`}
                    aria-label={`Saga ${saga.title}`}
                  >
                    <span className="search-thumb">
                      <Cover sagaSlug={saga.slug} alt="" className="search-thumb-img" sizes="112px" />
                    </span>
                    <span className="search-row-text">
                      <span className="search-row-title">{saga.title}</span>
                      <span className="search-row-meta">
                        {arcCountLabel(saga.arcCount)} · {episodeCountLabel(saga.episodeCount)}
                      </span>
                    </span>
                  </Link>
                ))}
              </div>
            </section>
          )}

          {results.arcs.length > 0 && (
            <section aria-labelledby="results-arcos">
              <h2 className="result-heading" id="results-arcos">
                Arcos
              </h2>
              <div className="result-list">
                {results.arcs.map(({ saga, arc }) => (
                  <Link
                    key={arc.slug}
                    className="search-row"
                    to={`/arco/${arc.slug}`}
                    aria-label={`Arco ${arc.title} · ${saga.title}`}
                  >
                    <span className="search-thumb">
                      <Cover sagaSlug={saga.slug} alt="" className="search-thumb-img" sizes="112px" />
                    </span>
                    <span className="search-row-text">
                      <span className="search-row-title">{arc.title}</span>
                      <span className="search-row-meta">
                        {saga.title} · {episodeCountLabel(arc.episodes.length)}
                      </span>
                    </span>
                  </Link>
                ))}
              </div>
            </section>
          )}

          {results.episodes.length > 0 && (
            <section aria-labelledby="results-episodios">
              <h2 className="result-heading" id="results-episodios">
                Episodios
              </h2>
              <div className="result-list">
                {results.episodes.map(({ saga, arc, episode }) => {
                  const playable = isPlayable(episode);
                  const title = `Episodio ${episode.number} · ${episode.title}`;
                  const meta = `${arc.title} · ${formatDuration(episode.durationSeconds)}${
                    playable ? "" : " · No disponible"
                  }`;
                  const content = (
                    <>
                      <span className="search-thumb">
                        <Cover sagaSlug={saga.slug} alt="" className="search-thumb-img" sizes="112px" />
                      </span>
                      <span className="search-row-text">
                        <span className="search-row-title">{title}</span>
                        <span className="search-row-meta">{meta}</span>
                      </span>
                    </>
                  );
                  return playable ? (
                    <Link
                      key={episode.episodeKey}
                      className="search-row"
                      to={`/ver/${episode.episodeKey}`}
                      aria-label={title}
                    >
                      {content}
                    </Link>
                  ) : (
                    <div
                      key={episode.episodeKey}
                      className="search-row is-disabled"
                      aria-disabled="true"
                    >
                      {content}
                    </div>
                  );
                })}
              </div>
            </section>
          )}
        </div>
      )}
    </section>
  );
}
