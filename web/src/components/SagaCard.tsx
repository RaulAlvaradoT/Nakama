import { Link } from "react-router-dom";
import { sagaCoverUrl } from "../lib/assets";
import { arcCountLabel, episodeCountLabel } from "../lib/catalog";
import type { Saga } from "../types/catalog";

interface SagaCardProps {
  saga: Saga;
}

export default function SagaCard({ saga }: SagaCardProps) {
  const normal = sagaCoverUrl(saga.slug, false);
  const large = sagaCoverUrl(saga.slug, true);
  return (
    <Link className="saga-card" to={`/saga/${saga.slug}`}>
      <div className="saga-card-cover">
        {normal ? (
          <img
            src={normal}
            srcSet={large ? `${normal} 800w, ${large} 1600w` : undefined}
            sizes="(max-width: 640px) 92vw, (max-width: 1024px) 46vw, 30vw"
            width={1600}
            height={900}
            loading="lazy"
            decoding="async"
            alt={`Portada de ${saga.title}`}
          />
        ) : (
          <div className="cover-fallback" aria-hidden="true">
            <span>{saga.title}</span>
          </div>
        )}
        <span className="saga-card-shade" aria-hidden="true" />
      </div>
      <div className="saga-card-body">
        <h3>{saga.title}</h3>
        <p>
          {arcCountLabel(saga.arcCount)} · {episodeCountLabel(saga.episodeCount)}
        </p>
      </div>
    </Link>
  );
}
