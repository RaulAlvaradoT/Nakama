import { useEffect, useId, useState, type FormEvent } from "react";
import {
  AVATAR_KEYS,
  DEFAULT_PROFILE_COLOR,
  PROFILE_COLORS,
  avatarLabel,
  avatarUrl,
} from "../lib/assets";
import type { Profile, ProfileInput } from "../lib/state";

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
  const [color, setColor] = useState(initial?.color ?? DEFAULT_PROFILE_COLOR);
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

  const colorIndex = Math.max(0, PROFILE_COLORS.indexOf(color));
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
          <div>
            <p className="eyebrow">{mode === "create" ? "Nuevo perfil" : "Editar perfil"}</p>
            <h2 id={titleId}>{mode === "create" ? "¿Cómo te llamas?" : "Ajusta tu perfil"}</h2>
          </div>
          <button type="button" className="icon-button" onClick={onClose} aria-label="Cerrar">
            ×
          </button>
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
            <div>
              <p className="profile-preview-name">{trimmed || "Tu nombre"}</p>
              <p className="muted">Así te verán en Nakama</p>
            </div>
          </div>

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
          {error && (
            <p className="form-error" role="alert">
              {error}
            </p>
          )}

          <fieldset className="field-group">
            <legend>Foto de perfil</legend>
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
                        width={56}
                        height={56}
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

          <fieldset className="field-group">
            <legend>Color</legend>
            <div className="color-row">
              {PROFILE_COLORS.map((option, index) => (
                <button
                  key={option}
                  type="button"
                  className={`color-swatch color-${index}${color === option ? " is-selected" : ""}`}
                  aria-label={`Color ${option}`}
                  aria-pressed={color === option}
                  onClick={() => setColor(option)}
                />
              ))}
            </div>
          </fieldset>

          <div className="dialog-actions">
            <button type="button" className="btn btn-ghost" onClick={onClose}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary" disabled={!validName}>
              {mode === "create" ? "Crear perfil" : "Guardar cambios"}
            </button>
          </div>
        </form>

        {mode === "edit" && initial && onDelete && (
          <div className="delete-zone">
            {!confirmDelete ? (
              <button
                type="button"
                className="btn btn-danger-outline"
                onClick={() => setConfirmDelete(true)}
              >
                Eliminar este perfil
              </button>
            ) : (
              <div className="delete-confirm">
                <p>¿Eliminar a {initial.displayName} para siempre?</p>
                <p className="muted">Se borrarán también su progreso y su historial.</p>
                <div className="dialog-actions">
                  <button
                    type="button"
                    className="btn btn-ghost"
                    onClick={() => setConfirmDelete(false)}
                  >
                    No, conservar
                  </button>
                  <button type="button" className="btn btn-danger" onClick={onDelete}>
                    Sí, eliminar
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
