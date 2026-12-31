import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, screen } from "@testing-library/react";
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
      animeEpisodes: "Episode of East Blue",
      sources: [makeSource()],
    }),
    makeEpisode({
      episodeKey: "romance-dawn-02",
      number: 2,
      title: 'El hombre al que llaman "Sombrero de Paja Luffy"',
      durationSeconds: 1259,
      animeEpisodes: "1",
      sources: [makeSource({ quality: "720p", versionLabel: "Dub ES", version: "dub" })],
    }),
    makeEpisode({
      episodeKey: "romance-dawn-03",
      number: 3,
      title: "Rey Pirata y Maestro Espadachín",
      durationSeconds: 1720,
      animeEpisodes: "2, 19",
      available: true,
      sources: [],
    }),
    makeEpisode({
      episodeKey: "romance-dawn-04",
      number: 4,
      title: "El primer miembro",
      durationSeconds: 1083,
      animeEpisodes: "",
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
    expect(screen.getAllByText("17:57")).toHaveLength(2);
    expect(screen.getByText("20:59")).toBeInTheDocument();
    expect(screen.getByText("28:40")).toBeInTheDocument();
    expect(screen.getByText("18:03")).toBeInTheDocument();
    expect(document.querySelector(".arc-layout .arc-detail-panel")).not.toBeNull();
    expect(document.querySelector(".arc-layout .arc-episodes-panel")).not.toBeNull();

    const play = screen.getByRole("link", { name: "Reproducir" });
    expect(play).toHaveAttribute("href", "/ver/romance-dawn-01");
    expect(play.querySelector("svg")).not.toBeNull();
  });

  it("muestra el icono de TV y los episodios del anime en cada fila y en el detalle seleccionado", async () => {
    seedState();
    renderApp(["/arco/romance-dawn"]);
    await screen.findByRole("heading", { level: 1, name: "Romance Dawn" });

    const rows = document.querySelectorAll(".episode-row");
    expect(rows).toHaveLength(4);
    const animeValues = Array.from(document.querySelectorAll(".episode-row .episode-anime")).map(
      (el) => el.textContent?.trim(),
    );
    expect(animeValues).toEqual(["Episode of East Blue", "1", "2, 19"]);
    for (const anime of Array.from(document.querySelectorAll(".episode-row .episode-anime"))) {
      expect(anime.querySelector("svg")).not.toBeNull();
      expect(anime.querySelector("svg")?.getAttribute("aria-hidden")).toBe("true");
    }
    expect(rows[3].querySelector(".episode-anime")).toBeNull();

    const detail = document.querySelector(".episode-detail");
    expect(detail).not.toBeNull();
    expect(detail).toHaveTextContent("EPISODIO 01");
    expect(detail).toHaveTextContent("El amanecer de la aventura");
    expect(detail?.querySelector(".episode-detail-anime svg")).not.toBeNull();
    expect(detail?.querySelector(".episode-detail-anime")).toHaveTextContent("Episode of East Blue");
    expect(document.querySelector(".episode-row.is-selected")).toHaveTextContent(
      "El amanecer de la aventura",
    );
    expect(screen.queryByText(/Anime:/)).not.toBeInTheDocument();
  });

  it("al enfocar o pasar por otra fila actualiza el detalle del episodio y el botón", async () => {
    seedState();
    renderApp(["/arco/romance-dawn"]);
    await screen.findByRole("heading", { level: 1, name: "Romance Dawn" });

    fireEvent.focus(screen.getByRole("link", { name: /Episodio 2:/ }));
    const play = screen.getByRole("link", { name: "Reproducir" });
    expect(play).toHaveAttribute("href", "/ver/romance-dawn-02");
    let detail = document.querySelector(".episode-detail");
    expect(detail).toHaveTextContent("El hombre al que llaman");
    expect(detail?.querySelector(".episode-detail-anime")).toHaveTextContent("1");

    fireEvent.mouseEnter(document.querySelectorAll(".episode-row")[2]);
    detail = document.querySelector(".episode-detail");
    expect(detail).toHaveTextContent("Rey Pirata y Maestro Espadachín");
    expect(detail?.querySelector(".episode-detail-anime")).toHaveTextContent("2, 19");
    const disabled = screen.getByRole("button", { name: "Próximamente" });
    expect(disabled).toBeDisabled();

    fireEvent.mouseEnter(document.querySelectorAll(".episode-row")[3]);
    detail = document.querySelector(".episode-detail");
    expect(detail?.querySelector(".episode-detail-anime")).toBeNull();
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
    expect(screen.getAllByText("En curso")).toHaveLength(2);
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
