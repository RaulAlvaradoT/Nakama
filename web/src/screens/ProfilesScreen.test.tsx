import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { renderApp } from "../test/render";
import { STORAGE_KEY, emptyWebState } from "../lib/state";
import { makeCatalog } from "../test/fixtures";

function mockCatalog() {
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL) => {
      if (String(input) === "/api/catalog") {
        return new Response(JSON.stringify(makeCatalog()), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }
      return new Response(null, { status: 404 });
    }),
  );
}

function seedProfile() {
  const state = emptyWebState();
  state.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "initial", color: "#E11D2E" }];
  state.activeProfileId = "id-1";
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

beforeEach(() => {
  localStorage.clear();
  mockCatalog();
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  localStorage.clear();
});

describe("ProfilesScreen", () => {
  it("sin perfiles muestra el selector y Añadir perfil", async () => {
    renderApp(["/perfiles"]);
    expect(await screen.findByText("¿Quién está viendo?")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Añadir perfil/ })).toBeInTheDocument();
  });

  it("con perfiles muestra el nombre y permite entrar", async () => {
    seedProfile();
    const { router } = renderApp(["/perfiles"]);
    expect(await screen.findByRole("button", { name: "Amigo" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Amigo" }));
    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
  });

  it("crea un perfil con nombre válido y navega a Inicio", async () => {
    const { router } = renderApp(["/perfiles"]);
    fireEvent.click(await screen.findByRole("button", { name: /Añadir perfil/ }));
    const dialog = await screen.findByRole("dialog");
    const save = within(dialog).getByRole("button", { name: "Crear perfil" });
    expect(save).toBeDisabled();
    fireEvent.change(within(dialog).getByLabelText("Nombre del perfil"), {
      target: { value: "Amigo" },
    });
    expect(save).toBeEnabled();
    fireEvent.click(save);
    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    expect(saved.profiles[0].displayName).toBe("Amigo");
  });

  it("edita el nombre de un perfil", async () => {
    seedProfile();
    renderApp(["/perfiles"]);
    fireEvent.click(await screen.findByRole("button", { name: /Editar perfil/ }));
    const dialog = await screen.findByRole("dialog");
    const input = within(dialog).getByLabelText("Nombre del perfil");
    fireEvent.change(input, { target: { value: "Nuevo" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Guardar cambios" }));
    expect(await screen.findByRole("button", { name: "Nuevo" })).toBeInTheDocument();
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    expect(saved.profiles[0].displayName).toBe("Nuevo");
  });

  it("elimina un perfil tras confirmar", async () => {
    seedProfile();
    renderApp(["/perfiles"]);
    fireEvent.click(await screen.findByRole("button", { name: /Editar perfil/ }));
    const dialog = await screen.findByRole("dialog");
    fireEvent.click(within(dialog).getByRole("button", { name: "Eliminar este perfil" }));
    expect(within(dialog).getByText(/¿Eliminar a Amigo para siempre\?/)).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "Sí, eliminar" }));
    expect(await screen.findByRole("button", { name: /Añadir perfil/ })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Amigo" })).not.toBeInTheDocument();
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    expect(saved.profiles).toEqual([]);
  });
});
