import { Link } from "react-router-dom";

export default function NotFoundScreen() {
  return (
    <section className="not-found" aria-labelledby="not-found-title">
      <p className="eyebrow">404</p>
      <h1 id="not-found-title">No encontrado</h1>
      <p className="muted">Esa página o episodio no existe en el catálogo.</p>
      <Link className="btn btn-primary" to="/">
        Volver al inicio
      </Link>
    </section>
  );
}
