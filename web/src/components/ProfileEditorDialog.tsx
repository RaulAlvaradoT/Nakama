import { useEffect, useId, useState, type FormEvent } from "react";
import {
  AVATAR_KEYS,
  DEFAULT_PROFILE_COLOR,
  PROFILE_COLORS,
  avatarLabel,
  avatarUrl,
} from "../lib/assets";
import type { Profile, ProfileInput } from "../lib/state";
import { BackIcon } from "./Icons";

interface ProfileEditorDialogProps {
  mode: "create" | "edit";
  initial?: Profile;
  onSave: (input: ProfileInput) => void;
  onDelete?: () => void;
  onClose: () => void;
}

export default function ProfileEditorDialog({
  mode,
  initial,
  onSave,
  onDelete,
  onClose,
}: ProfileEditorDialogProps) {
  const [name, setName] = useState(initial?.displayName ?? "");
  const [avatarKey, setAvatarKey] = useState(initial?.avatarKey ?? "initial");
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const titleId = useId();
  const inputId = useId();

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [onClose]);

  const color = initial?.color ?? DEFAULT_PROFILE_COLOR;
  const colorIndex = Math.max(0, PROFILE_COLORS.indexOf(color));
  const trimmed = name.trim();
  const validName = trimmed.length >= 1 && trimmed.length <= 24;

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (!validName) {
      setError("Escribe un nombre de 1 a 24 caracteres.");
      return;
    }
    setError(null);
    onSave({ displayName: trimmed, avatarKey, color });
  }

  const selectedAvatarUrl = avatarUrl(avatarKey);
  const previewInitial = trimmed.charAt(0).toUpperCase() || "?";

  return (
    <div className="dialog-backdrop">
      <div
        className="dialog-panel"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
      >
        <div className="dialog-head">
          <button type="button" className="icon-back" onClick={onClose} aria-label="Volver">
            <BackIcon />
          </button>
          <h2 id={titleId}>{mode === "create" ? "Nuevo perfil" : "Editar perfil"}</h2>
        </div>

        <form onSubmit={handleSubmit} className="profile-form">
          <div className="profile-preview">
            {selectedAvatarUrl ? (
              <img
                className="profile-avatar profile-avatar--lg profile-avatar--image"
                src={selectedAvatarUrl}
                alt=""
                width={96}
                height={96}
              />
            ) : (
              <span className={`profile-avatar profile-avatar--lg avatar-color-${colorIndex}`}>
                {previewInitial}
              </span>
            )}
            <div className="profile-preview-field">
              <label className="field-label" htmlFor={inputId}>
                Nombre del perfil
              </label>
              <input
                id={inputId}
                className="text-input"
                value={name}
                onChange={(event) => setName(event.target.value)}
                placeholder="Escribe un nombre"
                maxLength={24}
                autoComplete="off"
                autoFocus
              />
              <p className="field-help">Puedes cambiarlo cuando quieras.</p>
            </div>
          </div>
          {error && (
            <p className="form-error" role="alert">
              {error}
            </p>
          )}

          <fieldset className="field-group">
            <legend>Foto de perfil</legend>
            <p className="field-help">Elige una imagen de la galería de Nakama.</p>
            <div className="avatar-grid">
              {AVATAR_KEYS.map((key) => {
                const url = avatarUrl(key);
                const label = avatarLabel(key);
                const selected = avatarKey === key;
                return (
                  <button
                    key={key}
                    type="button"
                    className={`avatar-option${selected ? " is-selected" : ""}`}
                    aria-label={label}
                    aria-pressed={selected}
                    onClick={() => setAvatarKey(key)}
                  >
                    {url ? (
                      <img
                        className="avatar-option-image"
                        src={url}
                        alt=""
                        width={64}
                        height={64}
                        loading="lazy"
                      />
                    ) : (
                      <span
                        className={`avatar-option-initial avatar-color-${colorIndex}`}
                        aria-hidden="true"
                      >
                        {previewInitial}
                      </span>
                    )}
                    <span className="avatar-option-label">{label}</span>
                  </button>
                );
              })}
            </div>
          </fieldset>

          <div className="dialog-actions">
            <button type="submit" className="btn btn-primary" disabled={!validName}>
              {mode === "create" ? "Crear perfil" : "Guardar cambios"}
            </button>
          </div>
        </form>

        {mode === "edit" && initial && onDelete && (
          <div className="delete-zone">
            <h3 className="delete-title">Eliminar perfil</h3>
            {!confirmDelete ? (
              <>
                <p className="muted">Se borrarán también su progreso y su historial.</p>
                <button
                  type="button"
                  className="btn btn-ghost delete-trigger"
                  onClick={() => setConfirmDelete(true)}
                >
                  Eliminar este perfil
                </button>
              </>
            ) : (
              <div className="delete-confirm">
                <p>¿Eliminar a {initial.displayName} para siempre?</p>
                <div className="dialog-actions">
                  <button
                    type="button"
                    className="btn btn-danger"
                    onClick={onDelete}
                  >
                    Sí, eliminar
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost"
                    onClick={() => setConfirmDelete(false)}
                  >
                    No, conservar
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
