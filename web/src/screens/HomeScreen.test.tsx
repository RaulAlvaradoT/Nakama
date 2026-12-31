import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { screen, waitFor } from "@testing-library/react";
import { renderApp } from "../test/render";
import { STORAGE_KEY, emptyWebState } from "../lib/state";
import { makeArc, makeCatalog, makeEpisode, makeProgress, makeSaga } from "../test/fixtures";

function eastBlueCatalog() {
  return makeCatalog({
    version: "v-east",
    sagas: [
      makeSaga({
        slug: "east-blue",
        title: "East Blue",
        description: "Luffy zarpa.",
        order: 1,
        arcCount: 1,
        episodeCount: 1,
        arcs: [
          makeArc({
            slug: "romance-dawn",
            title: "Romance Dawn",
            episodes: [
              makeEpisode({
                episodeKey: "romance-dawn-01",
                number: 1,
                title: "El amanecer de la aventura",
              }),
            ],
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
        return new Response(JSON.stringify(eastBlueCatalog()), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }
      return new Response(null, { status: 404 });
    }),
  );
}

function seedState(withProgress: boolean) {
  const state = emptyWebState();
  state.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "initial", color: "#E11D2E" }];
  state.activeProfileId = "id-1";
  if (withProgress) {
    state.progress = {
      "id-1": {
        "romance-dawn-01": makeProgress({
          positionMs: 60_000,
          durationMs: 100_000,
          watched: false,
          updatedAt: 100,
        }),
      },
    };
  }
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

describe("HomeScreen", () => {
  it("sin progreso muestra la saga destacada, el logo en la barra superior y las tarjetas con portada pública", async () => {
    seedState(false);
    renderApp(["/"]);
    expect(await screen.findByText("SAGA DESTACADA")).toBeInTheDocument();
    expect(screen.getByRole("heading", { level: 1, name: "East Blue" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Ver saga" })).toBeInTheDocument();

    const brand = screen.getByRole("link", { name: "Nakama, inicio" });
    expect(brand).toHaveAttribute("href", "/");
    expect(brand.querySelector('img[src="/brand/logo.png"]')).not.toBeNull();
    expect(screen.queryByRole("link", { name: "Buscar" })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Ajustes" })).toHaveAttribute("href", "/ajustes");
    expect(screen.getByRole("link", { name: "Perfil de Amigo" })).toHaveAttribute("href", "/perfiles");

    const hero = document.querySelector('img[src="/covers/public_saga_east_blue_large.webp"]');
    expect(hero).not.toBeNull();
    expect(hero?.getAttribute("fetchpriority")).toBe("high");

    const cardImage = screen.getByAltText("Portada de East Blue");
    expect(cardImage).toHaveAttribute("src", "/covers/public_saga_east_blue.webp");
    expect(cardImage).toHaveAttribute("width", "1600");
    expect(cardImage).toHaveAttribute("height", "900");
    expect(cardImage).toHaveAttribute("loading", "lazy");
  });

  it("con progreso reanudable muestra CONTINUAR VIENDO, barra de progreso y enlaces a reproducir y al arco", async () => {
    seedState(true);
    renderApp(["/"]);
    expect(await screen.findByText(/CONTINUAR VIENDO/)).toBeInTheDocument();
    expect(screen.getByText("El amanecer de la aventura")).toBeInTheDocument();
    const resume = screen.getByRole("link", { name: "Reanudar" });
    const arc = screen.getByRole("link", { name: "Ver arco" });
    await waitFor(() => expect(resume).toHaveAttribute("href", "/ver/romance-dawn-01"));
    expect(arc).toHaveAttribute("href", "/arco/romance-dawn");
    expect(resume.querySelector("svg")).not.toBeNull();
    const progress = screen.getByRole("progressbar", { name: "Progreso del episodio" });
    expect(progress).toHaveAttribute("value", "60000");
    expect(progress).toHaveAttribute("max", "100000");
  });
});
