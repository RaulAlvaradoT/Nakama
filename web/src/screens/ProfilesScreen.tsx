import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useApp } from "../app/useApp";
import ProfileAvatar from "../components/ProfileAvatar";
import ProfileEditorDialog from "../components/ProfileEditorDialog";
import type { Profile } from "../lib/state";

type EditingState =
  | { mode: "create" }
  | { mode: "edit"; profile: Profile }
  | null;

export default function ProfilesScreen() {
  const { state, createProfile, updateProfile, deleteProfile, selectProfile } = useApp();
  const navigate = useNavigate();
  const [editing, setEditing] = useState<EditingState>(null);

  return (
    <main className="profiles-screen">
      <div className="profiles-glow" aria-hidden="true" />
      <header className="profiles-header">
        <p className="brand-wordmark">NAKAMA</p>
        <h1>¿Quién está viendo?</h1>
        <p className="muted">
          Elige tu perfil o crea uno nuevo. El progreso se guarda solo en este dispositivo.
        </p>
      </header>

      <section className="profiles-grid" aria-label="Perfiles">
        {state.profiles.map((profile) => (
          <article className="profile-card" key={profile.id}>
            <button
              type="button"
              className="profile-card-main"
              onClick={() => {
                selectProfile(profile.id);
                navigate("/");
              }}
            >
              <ProfileAvatar profile={profile} size="lg" />
              <span className="profile-card-name">{profile.displayName}</span>
            </button>
            <button
              type="button"
              className="profile-card-edit"
              onClick={() => setEditing({ mode: "edit", profile })}
            >
              Editar perfil
            </button>
          </article>
        ))}

        <button
          type="button"
          className="profile-card profile-card-add"
          onClick={() => setEditing({ mode: "create" })}
        >
          <span className="add-plus" aria-hidden="true">
            +
          </span>
          <span className="profile-card-name">Añadir perfil</span>
          <span className="profile-card-sub">Crea uno nuevo</span>
        </button>
      </section>

      <p className="profiles-foot">Acceso privado con PIN</p>

      {editing?.mode === "create" && (
        <ProfileEditorDialog
          mode="create"
          onClose={() => setEditing(null)}
          onSave={(input) => {
            createProfile(input);
            setEditing(null);
            navigate("/");
          }}
        />
      )}
      {editing?.mode === "edit" && (
        <ProfileEditorDialog
          key={editing.profile.id}
          mode="edit"
          initial={editing.profile}
          onClose={() => setEditing(null)}
          onSave={(input) => {
            updateProfile(editing.profile.id, input);
            setEditing(null);
          }}
          onDelete={() => {
            deleteProfile(editing.profile.id);
            setEditing(null);
          }}
        />
      )}
    </main>
  );
}
