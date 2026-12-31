import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, screen, waitFor } from "@testing-library/react";
import { renderApp } from "../test/render";
import { STORAGE_KEY, emptyWebState } from "../lib/state";
import { makeArc, makeCatalog, makeEpisode, makeSaga } from "../test/fixtures";
import type { Catalog } from "../types/catalog";

function eastBlueCatalog(): Catalog {
  const arcTitles: Array<[string, string, number]> = [
    ["romance-dawn", "Romance Dawn", 4],
    ["orange-town", "Orange Town", 3],
    ["syrup-village", "Syrup Village", 3],
    ["gaimon", "Gaimon", 1],
    ["baratie", "Baratie", 4],
    ["arlong-park", "Arlong Park", 4],
    ["buggys-crew", "Buggy's Crew", 1],
    ["loguetown", "Loguetown", 3],
  ];
  const arcs = arcTitles.map(([slug, title, count], arcIndex) =>
    makeArc({
      slug,
      title,
      order: arcIndex,
      episodes: Array.from({ length: count }, (_, index) =>
        makeEpisode({
          episodeKey: `${slug}-${String(index + 1).padStart(2, "0")}`,
          number: index + 1,
          title: `Episodio ${index + 1}`,
        }),
      ),
    }),
  );
  return makeCatalog({
    version: "v-east",
    sagas: [
      makeSaga({
        slug: "east-blue",
        title: "East Blue",
        description: "Luffy zarpa, recluta a sus primeros nakamas y entra en la Grand Line.",
        order: 1,
        arcs,
      }),
    ],
  });
}

function mockCatalog(catalog: Catalog = eastBlueCatalog()) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL) => {
      if (String(input) === "/api/catalog") {
        return new Response(JSON.stringify(catalog), {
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
  state.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "luffy", color: "#E11D2E" }];
  state.activeProfileId = "id-1";
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

beforeEach(() => {
  localStorage.clear();
  seedProfile();
  mockCatalog();
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  localStorage.clear();
});

describe("SagaScreen", () => {
  it("muestra la portada pública grande, los datos de la saga y 8 tarjetas de arco solo texto", async () => {
    renderApp(["/saga/east-blue"]);

    expect(await screen.findByRole("heading", { level: 1, name: "East Blue" })).toBeInTheDocument();
    const heroImage = document.querySelector('img[src="/covers/public_saga_east_blue_large.webp"]');
    expect(heroImage).not.toBeNull();
    expect(heroImage?.getAttribute("srcset")).toContain("/covers/public_saga_east_blue.webp 800w");
    expect(screen.getByText(/8 arcos/)).toBeInTheDocument();

    const back = screen.getByRole("link", { name: "Volver al inicio" });
    expect(back).toHaveAttribute("href", "/");
    expect(back.querySelector("svg")).not.toBeNull();
    expect(back.textContent?.trim()).toBe("");

    const cards = document.querySelectorAll(".arc-card");
    expect(cards).toHaveLength(8);
    for (const card of Array.from(cards)) {
      expect(card.tagName).toBe("A");
      expect(card.querySelector("img")).toBeNull();
      expect(card.querySelector(".arc-card-index")).toBeNull();
      expect(card.querySelector(".arc-card-arrow")).toBeNull();
      expect(card.textContent).not.toMatch(/[←→›]/);
    }
    const romance = screen.getByRole("link", { name: /Romance Dawn/ });
    expect(romance).toHaveTextContent("4 episodios");
    expect(romance).toHaveTextContent("Disponible");
  });

  it("al pulsar un arco navega a su detalle", async () => {
    const { router } = renderApp(["/saga/east-blue"]);
    fireEvent.click(await screen.findByRole("link", { name: /Romance Dawn/ }));
    await waitFor(() => expect(router.state.location.pathname).toBe("/arco/romance-dawn"));
  });

  it("con slug inexistente muestra No encontrado", async () => {
    renderApp(["/saga/no-existe"]);
    expect(await screen.findByRole("heading", { name: "No encontrado" })).toBeInTheDocument();
  });
});
