import { Link } from "react-router-dom";
import { episodeCountLabel, statusLabel } from "../lib/catalog";
import type { Arc } from "../types/catalog";

interface ArcCardProps {
  arc: Arc;
  index: number;
}

export default function ArcCard({ arc, index }: ArcCardProps) {
  const pending = arc.status !== "available";
  return (
    <Link
      className={`arc-card${pending ? " is-pending" : ""}`}
      to={`/arco/${arc.slug}`}
      aria-label={`Arco ${arc.title}`}
    >
      <span className="arc-card-index" aria-hidden="true">
        {String(index + 1).padStart(2, "0")}
      </span>
      <span className="arc-card-main">
        <span className="arc-card-title">{arc.title}</span>
        <span className="arc-card-meta">
          {episodeCountLabel(arc.episodes.length)} · {statusLabel(arc.status)}
        </span>
      </span>
      <span className="arc-card-arrow" aria-hidden="true">
        →
      </span>
    </Link>
  );
}
