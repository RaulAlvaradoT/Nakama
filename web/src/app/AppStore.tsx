import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { UnauthorizedError, fetchCatalog } from "../lib/api";
import {
  activeProfile as selectActiveProfile,
  clearProfileProgress,
  createProfile as createProfileInState,
  deleteProfile as deleteProfileInState,
  recordProgress as recordProgressInState,
  selectProfile as selectProfileInState,
  updateProfile as updateProfileInState,
  type ProfileInput,
  type WebState,
} from "../lib/state";
import { getBrowserStorage, loadWebState, saveWebState } from "../lib/storage";
import type { Catalog } from "../types/catalog";
import { AppContext, type AppContextValue } from "./useApp";

export function AppProvider({ children }: { children: ReactNode }) {
  const [storage] = useState<Storage | null>(() => getBrowserStorage());
  const [state, setState] = useState<WebState>(() => loadWebState(storage));
  const stateRef = useRef(state);
  const [storageWarning, setStorageWarning] = useState(false);

  const [catalogStatus, setCatalogStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [catalog, setCatalog] = useState<Catalog | null>(null);
  const [catalogError, setCatalogError] = useState<string | null>(null);

  const applyState = useCallback(
    (updater: (current: WebState) => WebState) => {
      const next = updater(stateRef.current);
      if (next === stateRef.current) return;
      stateRef.current = next;
      setState(next);
      const saved = saveWebState(storage, next);
      if (!saved && storage !== null) setStorageWarning(true);
    },
    [storage],
  );

  const loadCatalog = useCallback(async () => {
    try {
      const data = await fetchCatalog();
      setCatalog(data);
      setCatalogStatus("ready");
    } catch (error) {
      if (error instanceof UnauthorizedError) {
        window.location.assign("/");
        return;
      }
      setCatalogStatus("error");
      setCatalogError(
        error instanceof Error ? error.message : "No se pudo cargar el catálogo",
      );
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    fetchCatalog()
      .then((data) => {
        if (cancelled) return;
        setCatalog(data);
        setCatalogStatus("ready");
      })
      .catch((error: unknown) => {
        if (cancelled) return;
        if (error instanceof UnauthorizedError) {
          window.location.assign("/");
          return;
        }
        setCatalogStatus("error");
        setCatalogError(
          error instanceof Error ? error.message : "No se pudo cargar el catálogo",
        );
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const retryCatalog = useCallback(() => {
    setCatalogStatus("loading");
    setCatalogError(null);
    void loadCatalog();
  }, [loadCatalog]);

  const createProfile = useCallback(
    (input: ProfileInput) => {
      applyState((current) => createProfileInState(current, input));
    },
    [applyState],
  );

  const updateProfile = useCallback(
    (id: string, input: ProfileInput) => {
      applyState((current) => updateProfileInState(current, id, input));
    },
    [applyState],
  );

  const deleteProfile = useCallback(
    (id: string) => {
      applyState((current) => deleteProfileInState(current, id));
    },
    [applyState],
  );

  const selectProfile = useCallback(
    (id: string) => {
      applyState((current) => selectProfileInState(current, id));
    },
    [applyState],
  );

  const recordProgress = useCallback(
    (episodeKey: string, positionMs: number, durationMs: number, watched: boolean) => {
      applyState((current) =>
        recordProgressInState(current, episodeKey, positionMs, durationMs, watched),
      );
    },
    [applyState],
  );

  const clearProgress = useCallback(() => {
    applyState((current) => clearProfileProgress(current));
  }, [applyState]);

  const logout = useCallback(async () => {
    const response = await fetch("/api/logout", {
      method: "POST",
      credentials: "same-origin",
    });
    if (!response.ok) {
      throw new Error("No se pudo cerrar sesión");
    }
    window.location.assign("/");
  }, []);

  const activeProfile = useMemo(() => selectActiveProfile(state), [state]);

  const value = useMemo<AppContextValue>(
    () => ({
      catalogStatus,
      catalogError,
      catalog,
      retryCatalog,
      state,
      activeProfile,
      createProfile,
      updateProfile,
      deleteProfile,
      selectProfile,
      recordProgress,
      clearProgress,
      logout,
    }),
    [
      catalogStatus,
      catalogError,
      catalog,
      retryCatalog,
      state,
      activeProfile,
      createProfile,
      updateProfile,
      deleteProfile,
      selectProfile,
      recordProgress,
      clearProgress,
      logout,
    ],
  );

  return (
    <AppContext.Provider value={value}>
      {children}
      {storageWarning && (
        <div className="storage-banner" role="status">
          No se pudo guardar en este dispositivo; los cambios se perderán al recargar.
        </div>
      )}
    </AppContext.Provider>
  );
}
