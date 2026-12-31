import { describe, expect, it } from "vitest";
import { loadWebState, loadWebStateWithStatus, saveWebState, webStateSchema } from "./storage";
import { STORAGE_KEY, emptyWebState, type WebState } from "./state";
import { makeState } from "../test/fixtures";

function memoryStorage(initial: Record<string, string> = {}) {
  const data = new Map(Object.entries(initial));
  return {
    get length() {
      return data.size;
    },
    clear: () => data.clear(),
    getItem: (key: string) => data.get(key) ?? null,
    key: (index: number) => Array.from(data.keys())[index] ?? null,
    removeItem: (key: string) => {
      data.delete(key);
    },
    setItem: (key: string, value: string) => {
      data.set(key, value);
    },
  } satisfies Storage;
}

describe("almacenamiento local", () => {
  it("devuelve estado vacío si no hay storage, no hay datos o el JSON es corrupto o inválido", () => {
    expect(loadWebState(null)).toEqual(emptyWebState());
    expect(loadWebState(memoryStorage())).toEqual(emptyWebState());
    expect(loadWebState(memoryStorage({ [STORAGE_KEY]: "{" }))).toEqual(emptyWebState());
    expect(loadWebState(memoryStorage({ [STORAGE_KEY]: JSON.stringify({ profiles: "no" }) }))).toEqual(emptyWebState());
    expect(
      loadWebState(
        memoryStorage({ [STORAGE_KEY]: JSON.stringify({ profiles: [], activeProfileId: null, progress: {} }) }),
      ),
    ).toEqual(emptyWebState());
  });

  it("guarda y recupera el estado completo", () => {
    const storage = memoryStorage();
    const state: WebState = makeState({
      profiles: [{ id: "id-1", displayName: "Amigo", avatarKey: "luffy", color: "#E11D2E" }],
      activeProfileId: "id-1",
      progress: {
        "id-1": {
          "ep-1": { positionMs: 60_000, durationMs: 100_000, watched: false, updatedAt: 123 },
        },
      },
    });
    expect(saveWebState(storage, state)).toBe(true);
    expect(loadWebState(storage)).toEqual(state);
    expect(() => webStateSchema.parse(state)).not.toThrow();
  });

  it("informa si el almacenamiento no está disponible o los datos están corruptos", () => {
    expect(loadWebStateWithStatus(null)).toEqual({
      state: emptyWebState(),
      warning: "storage_unavailable",
    });
    const throwing = {
      ...memoryStorage(),
      getItem: () => {
        throw new Error("blocked");
      },
    };
    expect(loadWebStateWithStatus(throwing)).toEqual({
      state: emptyWebState(),
      warning: "storage_unavailable",
    });
    expect(loadWebStateWithStatus(memoryStorage())).toEqual({
      state: emptyWebState(),
      warning: null,
    });
    expect(loadWebStateWithStatus(memoryStorage({ [STORAGE_KEY]: "{" }))).toEqual({
      state: emptyWebState(),
      warning: "data_corrupt",
    });
    expect(
      loadWebStateWithStatus(
        memoryStorage({ [STORAGE_KEY]: JSON.stringify({ profiles: "no" }) }),
      ),
    ).toEqual({ state: emptyWebState(), warning: "data_corrupt" });
    const valid = makeState();
    expect(loadWebStateWithStatus(memoryStorage({ [STORAGE_KEY]: JSON.stringify(valid) }))).toEqual({
      state: valid,
      warning: null,
    });
  });

  it("no lanza si el storage falla y devuelve false", () => {
    const failing: Storage = {
      ...memoryStorage(),
      setItem: () => {
        throw new Error("quota");
      },
    };
    expect(saveWebState(failing, emptyWebState())).toBe(false);
    expect(saveWebState(null, emptyWebState())).toBe(false);
  });
});
