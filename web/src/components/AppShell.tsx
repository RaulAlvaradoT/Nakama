import { Link, Navigate, Outlet, useLocation } from "react-router-dom";
import { useApp } from "../app/useApp";
import ProfileAvatar from "./ProfileAvatar";
import { SettingsIcon } from "./Icons";

export default function AppShell() {
  const { activeProfile, catalogStatus, catalogError, retryCatalog } = useApp();
  const location = useLocation();
  const isHome = location.pathname === "/";
  const isPlayer = location.pathname.startsWith("/ver/");

  if (!activeProfile) {
    return <Navigate to="/perfiles" replace />;
  }

  if (catalogStatus === "loading") {
    return (
      <main className="app-state">
        <img
          className="state-logo"
          src="/brand/logo.png"
          alt=""
          width={72}
          height={72}
        />
        <p className="muted">Cargando catálogo…</p>
      </main>
    );
  }

  if (catalogStatus === "error") {
    return (
      <main className="app-state" role="alert">
        <img
          className="state-logo"
          src="/brand/logo.png"
          alt=""
          width={72}
          height={72}
        />
        <h1>No se pudo cargar el catálogo</h1>
        <p className="muted">{catalogError ?? "Inténtalo de nuevo en unos segundos."}</p>
        <button type="button" className="btn btn-primary" onClick={retryCatalog}>
          Reintentar
        </button>
      </main>
    );
  }

  return (
    <div
      className={`app-shell${isHome ? " app-shell--home" : ""}${
        isPlayer ? " app-shell--player" : ""
      }`}
    >
      {!isPlayer && (
        <header className="topbar">
          <Link className="brand" to="/" aria-label="Nakama, inicio">
            <img
              className="brand-logo"
              src="/brand/logo.png"
              alt=""
              width={36}
              height={36}
            />
            <span className="brand-name">NAKAMA</span>
          </Link>
          <nav className="topbar-nav" aria-label="Navegación principal">
            <Link
              className="topbar-profile"
              to="/perfiles"
              aria-label={`Perfil de ${activeProfile.displayName}`}
            >
              <ProfileAvatar profile={activeProfile} size="sm" />
            </Link>
            <Link className="topbar-icon" to="/ajustes" aria-label="Ajustes">
              <SettingsIcon />
            </Link>
          </nav>
        </header>
      )}
      <main className="page">
        <Outlet />
      </main>
    </div>
  );
}
