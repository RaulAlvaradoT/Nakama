import { createContext, useContext } from "react";
import type { Profile, ProfileInput, WebState } from "../lib/state";
import type { Catalog } from "../types/catalog";

export interface AppContextValue {
  catalogStatus: "loading" | "ready" | "error";
  catalogError: string | null;
  catalog: Catalog | null;
  retryCatalog: () => void;
  state: WebState;
  activeProfile: Profile | null;
  createProfile: (input: ProfileInput) => void;
  updateProfile: (id: string, input: ProfileInput) => void;
  deleteProfile: (id: string) => void;
  selectProfile: (id: string) => void;
  recordProgress: (
    episodeKey: string,
    positionMs: number,
    durationMs: number,
    watched: boolean,
  ) => void;
  clearProgress: () => void;
  logout: () => Promise<void>;
}

export const AppContext = createContext<AppContextValue | null>(null);

export function useApp(): AppContextValue {
  const context = useContext(AppContext);
  if (!context) throw new Error("useApp debe usarse dentro de AppProvider");
  return context;
}
