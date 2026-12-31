import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { render } from "@testing-library/react";
import SettingsScreen from "./SettingsScreen";
import { STORAGE_KEY, emptyWebState, type WebState } from "../lib/state";
import type { Catalog } from "../types/catalog";
import { makeCatalog } from "../test/fixtures";

const mockContext = vi.hoisted(() => ({
  value: null as ReturnType<typeof makeContext> | null,
}));

function makeContext() {
  const state = emptyWebState();
  state.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "initial", color: "#E11D2E" }];
  state.activeProfileId = "id-1";
  const catalog: Catalog = makeCatalog({ version: "v-abc123", generatedAt: "2026-12-04T06:46:35.405Z" });
  return {
    catalogStatus: "ready" as const,
    catalogError: null,
    catalog,
    retryCatalog: vi.fn(),
    state,
    activeProfile: state.profiles[0],
    createProfile: vi.fn(),
    updateProfile: vi.fn(),
    deleteProfile: vi.fn(),
    selectProfile: vi.fn(),
    recordProgress: vi.fn(),
    clearProgress: vi.fn(),
    logout: vi.fn(async () => undefined),
  };
}

vi.mock("../app/useApp", () => ({
  useApp: () => mockContext.value,
}));

beforeEach(() => {
  mockContext.value = makeContext();
  localStorage.clear();
});

describe("SettingsScreen", () => {
  it("muestra el perfil activo, la versión del catálogo, secciones y el enlace Buscar", () => {
    render(
      <MemoryRouter>
        <SettingsScreen />
      </MemoryRouter>,
    );
    expect(screen.getByText("Amigo")).toBeInTheDocument();
    expect(screen.getByText("v-abc123")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Ajustes" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Perfil" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Catálogo" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Progreso" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Sesión" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Buscar" })).toHaveAttribute("href", "/buscar");
    expect(screen.getByRole("link", { name: "Cambiar" })).toHaveAttribute("href", "/perfiles");
    expect(screen.getByText("Datos guardados solo en este dispositivo.")).toBeInTheDocument();
  });

  it("borra el progreso solo tras confirmar", () => {
    render(
      <MemoryRouter>
        <SettingsScreen />
      </MemoryRouter>,
    );
    fireEvent.click(screen.getByRole("button", { name: "Borrar progreso" }));
    expect(mockContext.value?.clearProgress).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "Sí, borrar" }));
    expect(mockContext.value?.clearProgress).toHaveBeenCalledTimes(1);
  });

  it("cierra sesión llamando a logout", () => {
    render(
      <MemoryRouter>
        <SettingsScreen />
      </MemoryRouter>,
    );
    fireEvent.click(screen.getByRole("button", { name: "Cerrar sesión" }));
    expect(mockContext.value?.logout).toHaveBeenCalledTimes(1);
  });

  it("la clave de almacenamiento sigue siendo la versionada", () => {
    const state: WebState = emptyWebState();
    expect(STORAGE_KEY).toBe("nakama.web.v1");
    expect(state.profiles).toEqual([]);
  });
});
