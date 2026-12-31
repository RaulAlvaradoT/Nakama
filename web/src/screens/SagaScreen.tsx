import { useParams } from "react-router-dom";
import { useApp } from "../app/useApp";
import ArcCard from "../components/ArcCard";
import BackButton from "../components/BackButton";
import Cover from "../components/Cover";
import { arcCountLabel, episodeCountLabel, findSaga } from "../lib/catalog";
import NotFoundScreen from "./NotFoundScreen";

export default function SagaScreen() {
  const { slug } = useParams();
  const { catalog, activeProfile } = useApp();
  if (!catalog || !activeProfile) return null;

  const saga = slug ? findSaga(catalog, slug) : null;
  if (!saga) return <NotFoundScreen />;

  return (
    <section className="saga-page" aria-labelledby="saga-title">
      <div className="saga-hero">
        <Cover
          sagaSlug={saga.slug}
          alt={`Portada de ${saga.title}`}
          className="saga-hero-img"
          sizes="100vw"
          priority
        />
        <div className="saga-hero-shade" aria-hidden="true" />
        <div className="saga-hero-top">
          <BackButton to="/" label="Volver al inicio" />
        </div>
        <div className="saga-hero-content">
          <p className="eyebrow">
            {arcCountLabel(saga.arcCount)} · {episodeCountLabel(saga.episodeCount)}
          </p>
          <h1 id="saga-title">{saga.title}</h1>
          {saga.description && <p className="saga-description">{saga.description}</p>}
        </div>
      </div>

      <div className="arc-grid" aria-label="Arcos">
        {saga.arcs.map((arc) => (
          <ArcCard key={arc.slug} arc={arc} />
        ))}
      </div>
    </section>
  );
}
