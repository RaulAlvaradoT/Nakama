import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import { renderApp } from "../test/render";
import { STORAGE_KEY, emptyWebState, type WebState } from "../lib/state";
import { makeArc, makeCatalog, makeEpisode, makeProgress, makeSaga, makeSource } from "../test/fixtures";
import type { Catalog } from "../types/catalog";

function romanceCatalog(): Catalog {
  const episodes = [
    makeEpisode({
      episodeKey: "romance-dawn-01",
      number: 1,
      title: "El amanecer de la aventura",
      durationSeconds: 1077,
      sources: [makeSource()],
    }),
    makeEpisode({
      episodeKey: "romance-dawn-02",
      number: 2,
      title: 'El hombre al que llaman "Sombrero de Paja Luffy"',
      durationSeconds: 1259,
      sources: [makeSource({ quality: "720p", versionLabel: "Dub ES", version: "dub" })],
    }),
    makeEpisode({
      episodeKey: "romance-dawn-03",
      number: 3,
      title: "Rey Pirata y Maestro Espadachín",
      durationSeconds: 1720,
      available: true,
      sources: [],
    }),
    makeEpisode({
      episodeKey: "romance-dawn-04",
      number: 4,
      title: "El primer miembro",
      durationSeconds: 1083,
      sources: [makeSource()],
    }),
  ];
  return makeCatalog({
    version: "v-east",
    sagas: [
      makeSaga({
        slug: "east-blue",
        title: "East Blue",
        order: 1,
        arcs: [
          makeArc({
            slug: "romance-dawn",
            title: "Romance Dawn",
            description: "Luffy conoce a Shanks y sueña con ser el Rey de los Piratas.",
            episodes,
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
        return new Response(JSON.stringify(romanceCatalog()), {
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

beforeEach(() => {
  localStorage.clear();
  mockCatalog();
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  localStorage.clear();
});

describe("ArcScreen", () => {
  it("usa la portada pública de la saga, muestra saga, sinopsis, duraciones y episodios", async () => {
    seedState();
    renderApp(["/arco/romance-dawn"]);

    expect(await screen.findByRole("heading", { level: 1, name: "Romance Dawn" })).toBeInTheDocument();
    const back = screen.getByRole("link", { name: "Volver a East Blue" });
    expect(back).toHaveAttribute("href", "/saga/east-blue");
    expect(back.querySelector("svg")).not.toBeNull();
    expect(back.textContent?.trim()).toBe("");
    expect(screen.getByRole("link", { name: /East Blue/ })).toBeInTheDocument();
    const cover = document.querySelector('img[src="/covers/public_saga_east_blue_large.webp"]');
    expect(cover).not.toBeNull();
    expect(cover?.getAttribute("src")).not.toContain("pub-cd22568b");
    expect(cover?.getAttribute("src")).not.toContain("Portadas");
    expect(screen.getByText(/Luffy conoce a Shanks/)).toBeInTheDocument();
    expect(screen.getByText("17:57")).toBeInTheDocument();
    expect(screen.getByText("20:59")).toBeInTheDocument();
    expect(screen.getByText("28:40")).toBeInTheDocument();
    expect(screen.getByText("18:03")).toBeInTheDocument();
    expect(document.querySelector(".arc-layout .arc-detail-panel")).not.toBeNull();
    expect(document.querySelector(".arc-layout .arc-episodes-panel")).not.toBeNull();

    const play = screen.getByRole("link", { name: "Reproducir" });
    expect(play).toHaveAttribute("href", "/ver/romance-dawn-01");
    expect(play.querySelector("svg")).not.toBeNull();
  });

  it("con progreso no visto de más de 5 s muestra Reanudar al episodio correcto y En curso", async () => {
    seedState({
      "id-1": {
        "romance-dawn-02": makeProgress({ positionMs: 60_000, durationMs: 1_259_000, watched: false, updatedAt: 5 }),
      },
    });
    renderApp(["/arco/romance-dawn"]);

    const resume = await screen.findByRole("link", { name: "Reanudar" });
    expect(resume).toHaveAttribute("href", "/ver/romance-dawn-02");
    expect(screen.getByText("En curso")).toBeInTheDocument();
  });

  it("un episodio sin fuentes queda Próximamente y no es enlace", async () => {
    seedState();
    renderApp(["/arco/romance-dawn"]);

    const soon = await screen.findByText("Próximamente");
    expect(soon.closest("a")).toBeNull();
    expect(soon.closest(".episode-row")).toHaveAttribute("aria-disabled", "true");
  });

  it("con slug inexistente muestra No encontrado", async () => {
    seedState();
    renderApp(["/arco/no-existe"]);
    expect(await screen.findByRole("heading", { name: "No encontrado" })).toBeInTheDocument();
  });
});
