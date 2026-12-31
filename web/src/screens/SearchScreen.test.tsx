import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, screen } from "@testing-library/react";
import { renderApp } from "../test/render";
import { STORAGE_KEY, emptyWebState, type WebState } from "../lib/state";
import { makeArc, makeCatalog, makeEpisode, makeProgress, makeSaga, makeSource } from "../test/fixtures";
import type { Catalog } from "../types/catalog";

function searchCatalogFixture(): Catalog {
  const ep1 = makeEpisode({
    episodeKey: "rd-01",
    number: 1,
    title: "El amanecer de la aventura",
    sources: [makeSource()],
  });
  const ep2 = makeEpisode({
    episodeKey: "rd-02",
    number: 2,
    title: "El hombre del sombrero",
    available: true,
    sources: [],
  });
  return makeCatalog({
    version: "v-search",
    sagas: [
      makeSaga({
        slug: "east-blue",
        title: "East Blue",
        order: 1,
        arcs: [
          makeArc({ slug: "romance-dawn", title: "Romance Dawn", episodes: [ep1, ep2] }),
          makeArc({
            slug: "orange-town",
            title: "Orange Town",
            episodes: [makeEpisode({ episodeKey: "ot-01", number: 1, title: "Orange" })],
          }),
        ],
      }),
    ],
  });
}

function mockCatalog() {
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL) => {
      if (String(input) === "/api/catalog") {
        return new Response(JSON.stringify(searchCatalogFixture()), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }
      return new Response(null, { status: 404 });
    }),
  );
}

function seedState(progress?: WebState["progress"]) {
  const state = emptyWebState();
  state.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "initial", color: "#E11D2E" }];
  state.activeProfileId = "id-1";
  if (progress) state.progress = progress;
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

async function typeQuery(value: string) {
  fireEvent.change(await screen.findByPlaceholderText("Saga, arco o episodio…"), {
    target: { value },
  });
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

describe("SearchScreen", () => {
  it("muestra la ayuda con la consulta vacía", async () => {
    seedState();
    renderApp(["/buscar"]);
    expect(await screen.findByText(/Busca por saga, arco, episodio o número/)).toBeInTheDocument();
    expect(screen.queryByText("Sin resultados")).not.toBeInTheDocument();
  });

  it("buscar romance muestra Arcos con Romance Dawn, Episodios y miniaturas de la saga", async () => {
    seedState();
    renderApp(["/buscar"]);
    await typeQuery("romance");

    expect(screen.getByRole("heading", { name: "Arcos" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Episodios" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Romance Dawn/ })).toHaveAttribute(
      "href",
      "/arco/romance-dawn",
    );
    expect(screen.getByText(/El amanecer de la aventura/)).toBeInTheDocument();
    expect(
      document.querySelector('.search-results img[src="/covers/public_saga_east_blue.webp"]'),
    ).not.toBeNull();
  });

  it("Disponibles oculta episodios sin fuentes", async () => {
    seedState();
    renderApp(["/buscar"]);
    await typeQuery("romance");
    expect(screen.getByText(/El hombre del sombrero/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Disponibles" }));
    expect(screen.queryByText(/El hombre del sombrero/)).not.toBeInTheDocument();
    expect(screen.getByText(/El amanecer de la aventura/)).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Arcos" })).not.toBeInTheDocument();
  });

  it("Vistos y Pendientes filtran episodios según el progreso", async () => {
    seedState({
      "id-1": {
        "rd-01": makeProgress({ watched: true, positionMs: 100_000, updatedAt: 1 }),
      },
    });
    renderApp(["/buscar"]);
    await typeQuery("romance");

    fireEvent.click(screen.getByRole("button", { name: "Vistos" }));
    expect(screen.getByText(/El amanecer de la aventura/)).toBeInTheDocument();
    expect(screen.queryByText(/El hombre del sombrero/)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Pendientes" }));
    expect(screen.queryByText(/El amanecer de la aventura/)).not.toBeInTheDocument();
    expect(screen.getByText(/El hombre del sombrero/)).toBeInTheDocument();
  });

  it("sin coincidencias muestra Sin resultados y limpiar vuelve a la ayuda", async () => {
    seedState();
    renderApp(["/buscar"]);
    await typeQuery("zzzz");

    expect(screen.getByText("Sin resultados")).toBeInTheDocument();
    expect(screen.getByText("Prueba con otro arco, episodio o número.")).toBeInTheDocument();

    await typeQuery("");
    expect(screen.queryByText("Sin resultados")).not.toBeInTheDocument();
    expect(screen.getByText(/Busca por saga, arco, episodio o número/)).toBeInTheDocument();
  });
});
