import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { AppProvider } from "./AppStore";
import { useApp } from "./useApp";
import { STORAGE_KEY, emptyWebState } from "../lib/state";
import { makeCatalog } from "../test/fixtures";

const redirectMock = vi.hoisted(() => vi.fn());
vi.mock("../lib/navigation", () => ({ redirectTo: redirectMock }));

function mockCatalogFetch(handler?: () => Promise<Response>) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
    if (String(input) === "/api/catalog") {
      if (handler) return handler();
      return new Response(JSON.stringify(makeCatalog()), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }
    return new Response(null, { status: 404 });
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

function Probe() {
  const app = useApp();
  const progress = app.activeProfile ? app.state.progress[app.activeProfile.id] : undefined;
  return (
    <div>
      <span data-testid="status">{app.catalogStatus}</span>
      <span data-testid="version">{app.catalog?.version ?? "sin-catalogo"}</span>
      <span data-testid="profile">{app.activeProfile?.displayName ?? "sin-perfil"}</span>
      <span data-testid="profiles">{app.state.profiles.map((profile) => profile.displayName).join(",")}</span>
      <span data-testid="progress">{progress?.["ep-1"]?.positionMs ?? "sin-progreso"}</span>
      <button onClick={() => app.createProfile({ displayName: " Amigo ", avatarKey: "luffy", color: "#E11D2E" })}>
        Crear
      </button>
      <button onClick={() => app.createProfile({ displayName: "B", avatarKey: "initial", color: "#F6C453" })}>
        CrearB
      </button>
      <button
        onClick={() =>
          app.state.profiles[1] && app.selectProfile(app.state.profiles[1].id)
        }
      >
        CambiarB
      </button>
      <button onClick={() => app.recordProgress("ep-1", 60_000, 100_000, false)}>Progreso</button>
      <button onClick={() => app.clearProgress()}>Limpiar</button>
      <button onClick={() => app.retryCatalog()}>Reintentar</button>
    </div>
  );
}

beforeEach(() => {
  localStorage.clear();
  redirectMock.mockReset();
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  localStorage.clear();
});

describe("AppProvider", () => {
  it("carga el catálogo y pasa a ready", async () => {
    mockCatalogFetch();
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    expect(await screen.findByText("ready")).toBeInTheDocument();
    expect(screen.getByTestId("version")).toHaveTextContent("v-test");
  });

  it("muestra error si falla el catálogo y retryCatalog vuelve a intentar", async () => {
    let attempts = 0;
    mockCatalogFetch(async () => {
      attempts += 1;
      if (attempts === 1) throw new Error("network");
      return new Response(JSON.stringify(makeCatalog()), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    });
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    expect(await screen.findByText("error")).toBeInTheDocument();
    fireEvent.click(screen.getByText("Reintentar"));
    expect(await screen.findByText("ready")).toBeInTheDocument();
    expect(attempts).toBe(2);
  });

  it("carga el estado inicial desde localStorage", async () => {
    mockCatalogFetch();
    const seeded = emptyWebState();
    seeded.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "luffy", color: "#E11D2E" }];
    seeded.activeProfileId = "id-1";
    localStorage.setItem(STORAGE_KEY, JSON.stringify(seeded));
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    expect(screen.getByTestId("profile")).toHaveTextContent("Amigo");
  });

  it("crea perfiles activos y los persiste en localStorage", async () => {
    mockCatalogFetch();
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    fireEvent.click(screen.getByText("Crear"));
    await waitFor(() => expect(screen.getByTestId("profiles")).toHaveTextContent("Amigo"));
    expect(screen.getByTestId("profile")).toHaveTextContent("Amigo");
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    expect(saved.profiles[0]).toMatchObject({ displayName: "Amigo", avatarKey: "luffy", color: "#E11D2E" });
    expect(saved.activeProfileId).toBe(saved.profiles[0].id);
  });

  it("avisa cuando localStorage no está disponible y arranca vacío", async () => {
    mockCatalogFetch();
    const spy = vi.spyOn(window, "localStorage", "get").mockImplementation(() => {
      throw new Error("blocked");
    });
    try {
      render(
        <AppProvider>
          <Probe />
        </AppProvider>,
      );
      expect(await screen.findByRole("status")).toHaveTextContent(
        /No se pudo acceder al almacenamiento/,
      );
      expect(screen.getByTestId("profile")).toHaveTextContent("sin-perfil");
    } finally {
      spy.mockRestore();
    }
  });

  it("avisa cuando el progreso guardado está corrupto y arranca vacío", async () => {
    mockCatalogFetch();
    localStorage.setItem(STORAGE_KEY, "{");
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    expect(await screen.findByRole("status")).toHaveTextContent(
      /No se pudo leer el progreso guardado/,
    );
    expect(screen.getByTestId("profile")).toHaveTextContent("sin-perfil");
    fireEvent.click(screen.getByText("Crear"));
    await waitFor(() => expect(screen.getByTestId("profiles")).toHaveTextContent("Amigo"));
  });

  it("con 401 redirige a la puerta y descarta el catálogo cargado", async () => {
    let unauthorized = false;
    mockCatalogFetch(async () => {
      if (unauthorized) {
        return new Response(JSON.stringify({ error: "unauthorized" }), {
          status: 401,
          headers: { "Content-Type": "application/json" },
        });
      }
      return new Response(JSON.stringify(makeCatalog()), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    });
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    expect(await screen.findByText("ready")).toBeInTheDocument();

    unauthorized = true;
    fireEvent.click(screen.getByText("Reintentar"));
    await waitFor(() => expect(redirectMock).toHaveBeenCalledWith("/"));
    await waitFor(() =>
      expect(screen.getByTestId("version")).toHaveTextContent("sin-catalogo"),
    );
    expect(screen.getByTestId("status")).toHaveTextContent("loading");
  });

  it("guarda progreso por perfil y clearProgress borra solo el activo", async () => {
    mockCatalogFetch();
    render(
      <AppProvider>
        <Probe />
      </AppProvider>,
    );
    fireEvent.click(screen.getByText("Crear"));
    fireEvent.click(screen.getByText("Progreso"));
    await waitFor(() => expect(screen.getByTestId("progress")).toHaveTextContent("60000"));
    fireEvent.click(screen.getByText("CrearB"));
    fireEvent.click(screen.getByText("Progreso"));
    fireEvent.click(screen.getByText("Limpiar"));
    await waitFor(() => expect(screen.getByTestId("progress")).toHaveTextContent("sin-progreso"));
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}");
    const [first, second] = saved.profiles;
    expect(saved.progress[first.id]["ep-1"].positionMs).toBe(60_000);
    expect(saved.progress[second.id]).toBeUndefined();
  });
});
