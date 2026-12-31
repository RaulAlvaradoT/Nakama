import { Link, Navigate, Outlet } from "react-router-dom";
import { useApp } from "../app/useApp";
import ProfileAvatar from "./ProfileAvatar";

export default function AppShell() {
  const { activeProfile, catalogStatus, catalogError, retryCatalog } = useApp();

  if (!activeProfile) {
    return <Navigate to="/perfiles" replace />;
  }

  if (catalogStatus === "loading") {
    return (
      <main className="app-state">
        <p className="brand-wordmark">NAKAMA</p>
        <p className="muted">Cargando catálogo…</p>
      </main>
    );
  }

  if (catalogStatus === "error") {
    return (
      <main className="app-state" role="alert">
        <p className="brand-wordmark">NAKAMA</p>
        <h1>No se pudo cargar el catálogo</h1>
        <p className="muted">{catalogError ?? "Inténtalo de nuevo en unos segundos."}</p>
        <button type="button" className="btn btn-primary" onClick={retryCatalog}>
          Reintentar
        </button>
      </main>
    );
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <Link className="brand" to="/" aria-label="Nakama, inicio">
          NAKAMA
        </Link>
        <nav className="topbar-nav" aria-label="Navegación principal">
          <Link className="topbar-link" to="/buscar">
            Buscar
          </Link>
          <Link
            className="topbar-profile"
            to="/perfiles"
            aria-label={`Perfil de ${activeProfile.displayName}`}
          >
            <ProfileAvatar profile={activeProfile} size="sm" />
          </Link>
          <Link className="topbar-link" to="/ajustes">
            Ajustes
          </Link>
        </nav>
      </header>
      <main className="page">
        <Outlet />
      </main>
    </div>
  );
}
