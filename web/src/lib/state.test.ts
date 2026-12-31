import { describe, expect, it } from "vitest";
import {
  STORAGE_KEY,
  activeProfile,
  clearProfileProgress,
  createProfile,
  deleteProfile,
  emptyWebState,
  recordProgress,
  selectProfile,
  updateProfile,
} from "./state";

describe("perfiles locales", () => {
  it("emptyWebState parte sin perfiles, sin activo y sin progreso", () => {
    expect(emptyWebState()).toEqual({ profiles: [], activeProfileId: null, progress: {} });
  });

  it("crea un perfil, lo activa y normaliza el nombre", () => {
    const state = createProfile(
      emptyWebState(),
      { displayName: "  Amigo  ", avatarKey: "luffy", color: "#6EE7F9" },
      "id-1",
    );
    expect(state.profiles).toEqual([
      { id: "id-1", displayName: "Amigo", avatarKey: "luffy", color: "#6EE7F9" },
    ]);
    expect(state.activeProfileId).toBe("id-1");
    expect(activeProfile(state)?.displayName).toBe("Amigo");
  });

  it("usa color y avatar por defecto si faltan", () => {
    const state = createProfile(emptyWebState(), { displayName: "B", avatarKey: "", color: "" }, "id-1");
    expect(state.profiles[0]).toMatchObject({ avatarKey: "initial", color: "#E11D2E" });
  });

  it("rechaza nombres vacíos, demasiado largos o colores inválidos sin mutar el estado", () => {
    const base = emptyWebState();
    expect(() => createProfile(base, { displayName: "   ", avatarKey: "initial", color: "#E11D2E" }, "x")).toThrow("Nombre de perfil inválido");
    expect(() => createProfile(base, { displayName: "a".repeat(25), avatarKey: "initial", color: "#E11D2E" }, "x")).toThrow("Nombre de perfil inválido");
    expect(() => createProfile(base, { displayName: "A", avatarKey: "initial", color: "rojo" }, "x")).toThrow("Color de perfil inválido");
    expect(base).toEqual(emptyWebState());
  });

  it("actualiza un perfil existente y valida nombre y color", () => {
    const state = createProfile(emptyWebState(), { displayName: "A", avatarKey: "initial", color: "#E11D2E" }, "id-1");
    const updated = updateProfile(state, "id-1", { displayName: " Nuevo ", avatarKey: "nami", color: "#F6C453" });
    expect(updated.profiles[0]).toMatchObject({ displayName: "Nuevo", avatarKey: "nami", color: "#F6C453" });
    expect(state.profiles[0].displayName).toBe("A");
    expect(() => updateProfile(state, "id-1", { displayName: "", avatarKey: "nami", color: "#F6C453" })).toThrow("Nombre de perfil inválido");
    expect(() => updateProfile(state, "id-1", { displayName: "B", avatarKey: "nami", color: "#123" })).toThrow("Color de perfil inválido");
    expect(updateProfile(state, "no-existe", { displayName: "B", avatarKey: "nami", color: "#F6C453" })).toEqual(state);
  });

  it("elimina un perfil con su progreso y reasigna el activo", () => {
    let state = createProfile(emptyWebState(), { displayName: "A", avatarKey: "initial", color: "#E11D2E" }, "id-1");
    state = createProfile(state, { displayName: "B", avatarKey: "initial", color: "#E11D2E" }, "id-2");
    state = recordProgress(state, "ep-1", 60_000, 100_000, false, 100);
    state = selectProfile(state, "id-1");
    state = recordProgress(state, "ep-2", 70_000, 100_000, false, 200);

    const deleted = deleteProfile(state, "id-1");
    expect(deleted.profiles.map((profile) => profile.id)).toEqual(["id-2"]);
    expect(deleted.activeProfileId).toBe("id-2");
    expect(deleted.progress["id-1"]).toBeUndefined();
    expect(deleted.progress["id-2"]?.["ep-1"]).toBeDefined();

    const lastDeleted = deleteProfile(deleted, "id-2");
    expect(lastDeleted).toEqual(emptyWebState());
  });

  it("selecciona solo perfiles existentes", () => {
    let state = createProfile(emptyWebState(), { displayName: "A", avatarKey: "initial", color: "#E11D2E" }, "id-1");
    state = createProfile(state, { displayName: "B", avatarKey: "initial", color: "#E11D2E" }, "id-2");
    expect(selectProfile(state, "id-2").activeProfileId).toBe("id-2");
    expect(selectProfile(state, "no-existe")).toEqual(state);
  });
});

describe("progreso local", () => {
  it("registra progreso por perfil sin mezclarlo y conserva watched=true", () => {
    let state = createProfile(emptyWebState(), { displayName: "A", avatarKey: "initial", color: "#E11D2E" }, "id-1");
    state = createProfile(state, { displayName: "B", avatarKey: "initial", color: "#E11D2E" }, "id-2");
    state = selectProfile(state, "id-1");
    state = recordProgress(state, "ep-1", 10_000, 100_000, true, 1000);
    state = recordProgress(state, "ep-1", 20_000, 100_000, false, 2000);
    expect(state.progress["id-1"]["ep-1"]).toEqual({
      positionMs: 20_000,
      durationMs: 100_000,
      watched: true,
      updatedAt: 2000,
    });

    state = selectProfile(state, "id-2");
    state = recordProgress(state, "ep-2", 30_000, 100_000, false, 3000);
    expect(state.progress["id-1"]["ep-2"]).toBeUndefined();
    expect(state.progress["id-2"]["ep-1"]).toBeUndefined();
    expect(state.progress["id-2"]["ep-2"]?.positionMs).toBe(30_000);
  });

  it("sin perfil activo no registra ni limpia nada", () => {
    const empty = emptyWebState();
    expect(recordProgress(empty, "ep-1", 10_000, 100_000, false, 1)).toEqual(empty);
    expect(clearProfileProgress(empty)).toEqual(empty);
  });

  it("clearProfileProgress solo borra el progreso del perfil activo", () => {
    let state = createProfile(emptyWebState(), { displayName: "A", avatarKey: "initial", color: "#E11D2E" }, "id-1");
    state = recordProgress(state, "ep-1", 10_000, 100_000, false, 1);
    state = createProfile(state, { displayName: "B", avatarKey: "initial", color: "#E11D2E" }, "id-2");
    state = recordProgress(state, "ep-2", 20_000, 100_000, false, 2);
    const cleared = clearProfileProgress(state);
    expect(cleared.progress["id-2"]).toBeUndefined();
    expect(cleared.progress["id-1"]["ep-1"]).toBeDefined();
  });

  it("expone la clave de almacenamiento versionada", () => {
    expect(STORAGE_KEY).toBe("nakama.web.v1");
  });
});
