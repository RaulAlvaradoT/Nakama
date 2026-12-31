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
  it("sin perfiles muestra el logo, el selector y Añadir perfil sin aviso de acceso privado", async () => {
    renderApp(["/perfiles"]);
    expect(await screen.findByText("¿Quién está viendo?")).toBeInTheDocument();
    const logo = screen.getByRole("img", { name: "Nakama" });
    expect(logo).toHaveAttribute("src", "/brand/logo.png");
    expect(logo).toHaveAttribute("width", "86");
    expect(logo).toHaveAttribute("height", "86");
    expect(screen.getByRole("button", { name: /Añadir perfil/ })).toBeInTheDocument();
    expect(screen.queryByText(/Acceso privado con PIN/)).not.toBeInTheDocument();
  });

  it("con perfiles muestra el nombre, la última sesión y permite entrar", async () => {
    seedProfile();
    const { router } = renderApp(["/perfiles"]);
    expect(await screen.findByRole("button", { name: "Amigo" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Nakama" })).toHaveAttribute("src", "/brand/logo.png");
    expect(screen.getByText("Última sesión")).toBeInTheDocument();
    expect(screen.queryByText("Toca para entrar")).not.toBeInTheDocument();
    expect(screen.queryByText(/Acceso privado con PIN/)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Amigo" }));
    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
  });

  it("crea un perfil con nombre válido y navega a Inicio", async () => {
    const { router } = renderApp(["/perfiles"]);
    fireEvent.click(await screen.findByRole("button", { name: /Añadir perfil/ }));
    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).getByRole("heading", { name: "Nuevo perfil" })).toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Volver" }).querySelector("svg")).not.toBeNull();
    expect(within(dialog).queryByText(/Color/i)).not.toBeInTheDocument();
    expect(dialog.querySelector(".color-row")).toBeNull();
    expect(within(dialog).getByRole("group", { name: "Foto de perfil" })).toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Inicial" })).toHaveAttribute(
      "aria-pressed",
      "true",
    );
    expect(within(dialog).getByRole("button", { name: "Luffy" })).toHaveAttribute(
      "aria-pressed",
      "false",
    );
    const save = within(dialog).getByRole("button", { name: "Crear perfil" });
    expect(save).toBeDisabled();
    fireEvent.change(within(dialog).getByLabelText("Nombre del perfil"), {
      target: { value: "Amigo" },
    });
    expect(save).toBeEnabled();
    fireEvent.click(within(dialog).getByRole("button", { name: "Luffy" }));
    expect(within(dialog).getByRole("button", { name: "Luffy" })).toHaveAttribute(
      "aria-pressed",
      "true",
    );
    fireEvent.click(save);
    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    expect(saved.profiles[0]).toMatchObject({ displayName: "Amigo", avatarKey: "luffy", color: "#E11D2E" });
  });

  it("edita el nombre de un perfil sin selector de color", async () => {
    seedProfile();
    renderApp(["/perfiles"]);
    fireEvent.click(await screen.findByRole("button", { name: /Editar perfil/ }));
    const dialog = await screen.findByRole("dialog");
    expect(within(dialog).queryByText(/Color/i)).not.toBeInTheDocument();
    expect(dialog.querySelector(".color-row")).toBeNull();
    const input = within(dialog).getByLabelText("Nombre del perfil");
    fireEvent.change(input, { target: { value: "Nuevo" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Guardar cambios" }));
    expect(await screen.findByRole("button", { name: "Nuevo" })).toBeInTheDocument();
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    expect(saved.profiles[0]).toMatchObject({ displayName: "Nuevo", color: "#E11D2E" });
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
