import { useState } from "react";
import { Link } from "react-router-dom";
import { useApp } from "../app/useApp";
import ProfileAvatar from "../components/ProfileAvatar";

export default function SettingsScreen() {
  const { catalog, activeProfile, clearProgress, logout } = useApp();
  const [confirmingClear, setConfirmingClear] = useState(false);
  const [logoutError, setLogoutError] = useState<string | null>(null);

  if (!catalog || !activeProfile) return null;

  return (
    <section className="settings-page" aria-labelledby="settings-title">
      <header className="screen-head">
        <h1 id="settings-title">Ajustes</h1>
      </header>

      <section className="settings-section">
        <h2 className="settings-section-title">Perfil</h2>
        <article className="settings-card settings-profile">
          <ProfileAvatar profile={activeProfile} size="md" />
          <div className="settings-profile-text">
            <h2>{activeProfile.displayName}</h2>
            <p className="muted">Tu progreso se guarda en este perfil</p>
          </div>
          <Link className="btn btn-ghost" to="/perfiles">
            Cambiar
          </Link>
        </article>
      </section>

      <section className="settings-section">
        <h2 className="settings-section-title">Catálogo</h2>
        <article className="settings-card">
          <dl className="settings-list">
            <div>
              <dt>Versión</dt>
              <dd>{catalog.version}</dd>
            </div>
            <div>
              <dt>Actualizado</dt>
              <dd>{catalog.generatedAt ?? "—"}</dd>
            </div>
          </dl>
          <div className="settings-actions">
            <Link className="btn btn-ghost" to="/buscar">
              Buscar
            </Link>
          </div>
        </article>
      </section>

      <section className="settings-section">
        <h2 className="settings-section-title">Progreso</h2>
        <article className="settings-card">
          <p className="muted">
            Borra el punto donde te quedaste y el historial de este perfil.
          </p>
          {confirmingClear ? (
            <div className="confirm-box" role="group" aria-label="Confirmar borrar progreso">
              <p>¿Borrar el progreso de {activeProfile.displayName}?</p>
              <div className="button-row">
                <button
                  type="button"
                  className="btn btn-ghost"
                  onClick={() => setConfirmingClear(false)}
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  className="btn btn-danger"
                  onClick={() => {
                    clearProgress();
                    setConfirmingClear(false);
                  }}
                >
                  Sí, borrar
                </button>
              </div>
            </div>
          ) : (
            <button
              type="button"
              className="btn btn-ghost"
              onClick={() => setConfirmingClear(true)}
            >
              Borrar progreso
            </button>
          )}
        </article>
      </section>

      <section className="settings-section">
        <h2 className="settings-section-title">Sesión</h2>
        <article className="settings-card">
          <p className="muted">Al cerrar sesión tendrás que introducir el PIN otra vez.</p>
          {logoutError && (
            <p className="form-error" role="alert">
              {logoutError}
            </p>
          )}
          <button
            type="button"
            className="btn btn-danger"
            onClick={() => {
              setLogoutError(null);
              logout().catch(() =>
                setLogoutError("No se pudo cerrar sesión. Inténtalo de nuevo."),
              );
            }}
          >
            Cerrar sesión
          </button>
        </article>
      </section>

      <p className="settings-note">Datos guardados solo en este dispositivo.</p>
    </section>
  );
}
