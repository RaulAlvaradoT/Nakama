import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, screen } from "@testing-library/react";
import { renderApp } from "../test/render";
import { STORAGE_KEY, emptyWebState, type WebState } from "../lib/state";
import { STREAM_PROXY_BASE } from "../../shared/stream";
import { makeArc, makeCatalog, makeEpisode, makeProgress, makeSaga, makeSource } from "../test/fixtures";
import type { Catalog } from "../types/catalog";

function playerCatalog(): Catalog {
  const ep1 = makeEpisode({
    episodeKey: "rd-01",
    number: 1,
    title: "El amanecer de la aventura",
    durationSeconds: 100,
    sources: [
      makeSource({
        id: 1,
        url: "https://pixeldrain.com/api/file/sub1080",
        quality: "1080p",
        version: "sub",
        versionLabel: "Sub ES",
        priority: 0,
      }),
      makeSource({
        id: 2,
        url: "https://pixeldrain.com/api/file/sub720",
        quality: "720p",
        version: "sub",
        versionLabel: "Sub ES",
        priority: 1,
      }),
      makeSource({
        id: 3,
        url: "https://pixeldrain.com/api/file/dub1080",
        quality: "1080p",
        version: "dub",
        versionLabel: "Dub ES",
        priority: 2,
      }),
      makeSource({
        id: 4,
        url: "https://pixeldrain.com/api/file/dub480",
        quality: "480p",
        version: "dub",
        versionLabel: "Dub ES",
        priority: 3,
      }),
    ],
  });
  const ep2 = makeEpisode({
    episodeKey: "rd-02",
    number: 2,
    title: "Siguiente capítulo",
    durationSeconds: 120,
    sources: [
      makeSource({ id: 5, url: "https://pixeldrain.com/api/file/next", priority: 0 }),
    ],
  });
  const ep3 = makeEpisode({
    episodeKey: "rd-03",
    number: 3,
    title: "Aún no disponible",
    durationSeconds: 130,
    available: true,
    sources: [],
  });
  return makeCatalog({
    version: "v-player",
    sagas: [
      makeSaga({
        slug: "east-blue",
        title: "East Blue",
        order: 1,
        arcs: [
          makeArc({
            slug: "romance-dawn",
            title: "Romance Dawn",
            episodes: [ep1, ep2, ep3],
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
        return new Response(JSON.stringify(playerCatalog()), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }
      return new Response(null, { status: 404 });
    }),
  );
}

function seedState(progress?: Record<string, ReturnType<typeof makeProgress>>) {
  const state: WebState = emptyWebState();
  state.profiles = [{ id: "id-1", displayName: "Amigo", avatarKey: "initial", color: "#E11D2E" }];
  state.activeProfileId = "id-1";
  if (progress) state.progress = { "id-1": progress };
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

function readProgress(episodeKey: string) {
  const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? "{}") as WebState;
  return saved.progress?.["id-1"]?.[episodeKey];
}

function setupVideo(video: HTMLVideoElement, duration = 100) {
  let time = 0;
  Object.defineProperty(video, "duration", { configurable: true, get: () => duration });
  Object.defineProperty(video, "currentTime", {
    configurable: true,
    get: () => time,
    set: (value: number) => {
      time = value;
    },
  });
  return {
    get time() {
      return time;
    },
    set time(value: number) {
      time = value;
    },
  };
}

async function findVideo(): Promise<HTMLVideoElement> {
  const video = await screen.findByLabelText("Episodio 1: El amanecer de la aventura");
  return video as HTMLVideoElement;
}

function fireMedia(video: HTMLVideoElement, name: string) {
  fireEvent(video, new Event(name, { bubbles: true }));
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

describe("PlayerScreen", () => {
  it("usa la mejor fuente, muestra el póster de la saga y el selector de fuentes", async () => {
    seedState();
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();

    expect(video).toHaveAttribute("poster", "/covers/public_saga_east_blue_large.webp");
    expect(video).toHaveAttribute("src", `${STREAM_PROXY_BASE}/api/stream/sub1080`);
    expect(video).toHaveAttribute("crossorigin", "anonymous");
    expect(video).toHaveAttribute("controls");
    expect(video).toHaveAttribute("preload", "metadata");
    const back = screen.getByRole("link", { name: "Volver a Romance Dawn" });
    expect(back).toHaveAttribute("href", "/arco/romance-dawn");
    expect(back.querySelector("svg")).not.toBeNull();
    expect(back.textContent?.trim()).toBe("");
    expect(screen.queryByRole("link", { name: "Ajustes" })).not.toBeInTheDocument();

    expect(screen.getByRole("button", { name: "Sub ES · 1080p" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("button", { name: "Sub ES · 720p" })).toHaveAttribute("aria-pressed", "false");
    expect(screen.getByRole("button", { name: "Dub ES · 1080p" })).toHaveAttribute("aria-pressed", "false");
    expect(screen.getByRole("button", { name: "Dub ES · 480p" })).toHaveAttribute("aria-pressed", "false");
  });

  it("cambiar de fuente actualiza el src del vídeo", async () => {
    seedState();
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();

    fireEvent.click(screen.getByRole("button", { name: "Dub ES · 1080p" }));
    expect(video).toHaveAttribute("src", `${STREAM_PROXY_BASE}/api/stream/dub1080`);
    expect(screen.getByRole("button", { name: "Dub ES · 1080p" })).toHaveAttribute("aria-pressed", "true");
  });

  it("reanuda desde el progreso guardado al recibir loadedmetadata", async () => {
    seedState({
      "rd-01": makeProgress({ positionMs: 60_000, durationMs: 100_000, watched: false, updatedAt: 1 }),
    });
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);

    fireMedia(video, "loadedmetadata");
    expect(media.time).toBe(60);
  });

  it("limita la reanudación al 95 % de la duración si el progreso está cerca del final", async () => {
    seedState({
      "rd-01": makeProgress({ positionMs: 99_000, durationMs: 100_000, watched: false, updatedAt: 1 }),
    });
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);

    fireMedia(video, "loadedmetadata");
    expect(media.time).toBe(95);
  });

  it("no reanuda episodios vistos ni con menos de 5 s", async () => {
    seedState({
      "rd-01": makeProgress({ positionMs: 60_000, durationMs: 100_000, watched: true, updatedAt: 1 }),
    });
    renderApp(["/ver/rd-01"]);
    let video = await findVideo();
    let media = setupVideo(video, 100);
    fireMedia(video, "loadedmetadata");
    expect(media.time).toBe(0);

    cleanup();
    localStorage.clear();
    seedState({
      "rd-01": makeProgress({ positionMs: 4000, durationMs: 100_000, watched: false, updatedAt: 1 }),
    });
    renderApp(["/ver/rd-01"]);
    video = await findVideo();
    media = setupVideo(video, 100);
    fireMedia(video, "loadedmetadata");
    expect(media.time).toBe(0);
  });

  it("guarda progreso cada 5 s de reproducción y al pausar", async () => {
    seedState();
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);
    fireMedia(video, "loadedmetadata");

    fireMedia(video, "timeupdate");
    expect(readProgress("rd-01")).toBeUndefined();

    media.time = 4.9;
    fireMedia(video, "timeupdate");
    expect(readProgress("rd-01")).toBeUndefined();

    media.time = 5.1;
    fireMedia(video, "timeupdate");
    expect(readProgress("rd-01")).toMatchObject({
      positionMs: 5100,
      durationMs: 100_000,
      watched: false,
    });

    media.time = 12.3;
    fireMedia(video, "pause");
    expect(readProgress("rd-01")).toMatchObject({
      positionMs: 12_300,
      durationMs: 100_000,
      watched: false,
    });
  });

  it("al terminar marca visto y ofrece siguiente episodio y volver al arco", async () => {
    seedState();
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);
    media.time = 100;

    fireMedia(video, "ended");
    expect(readProgress("rd-01")).toMatchObject({ positionMs: 100_000, watched: true });

    const next = screen.getByRole("link", { name: "Siguiente episodio" });
    expect(next).toHaveAttribute("href", "/ver/rd-02");
    expect(screen.getByRole("link", { name: "Volver al arco" })).toHaveAttribute(
      "href",
      "/arco/romance-dawn",
    );
  });

  it("si no hay siguiente episodio al terminar solo ofrece volver al arco", async () => {
    seedState();
    renderApp(["/ver/rd-02"]);
    const video = await screen.findByLabelText("Episodio 2: Siguiente capítulo");
    const media = setupVideo(video as HTMLVideoElement, 120);
    media.time = 120;

    fireMedia(video as HTMLVideoElement, "ended");
    expect(screen.queryByRole("link", { name: "Siguiente episodio" })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Volver al arco" })).toHaveAttribute(
      "href",
      "/arco/romance-dawn",
    );
  });

  it("error de vídeo cambia a la siguiente fuente y avisa; en la última muestra error", async () => {
    seedState();
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();

    fireMedia(video, "error");
    expect(video).toHaveAttribute("src", `${STREAM_PROXY_BASE}/api/stream/sub720`);
    expect(screen.getByRole("status")).toHaveTextContent(
      "Calidad no disponible. Probando Sub ES · 720p…",
    );

    fireMedia(video, "error");
    expect(video).toHaveAttribute("src", `${STREAM_PROXY_BASE}/api/stream/dub1080`);
    expect(screen.getByRole("status")).toHaveTextContent(
      "Calidad no disponible. Probando Dub ES · 1080p…",
    );

    fireMedia(video, "error");
    expect(video).toHaveAttribute("src", `${STREAM_PROXY_BASE}/api/stream/dub480`);
    expect(screen.getByRole("status")).toHaveTextContent(
      "Calidad no disponible. Probando Dub ES · 480p…",
    );

    fireMedia(video, "error");
    expect(screen.getByText("No se pudo reproducir el episodio.")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Volver al arco" })).toHaveAttribute(
      "href",
      "/arco/romance-dawn",
    );
  });

  it("un episodio sin fuentes se muestra como Próximamente sin vídeo", async () => {
    seedState();
    renderApp(["/ver/rd-03"]);

    expect(await screen.findByText("Próximamente")).toBeInTheDocument();
    expect(document.querySelector("video")).toBeNull();
    expect(screen.getByRole("link", { name: "Volver al arco" })).toHaveAttribute(
      "href",
      "/arco/romance-dawn",
    );
  });

  it("un episodio inexistente muestra No encontrado", async () => {
    seedState();
    renderApp(["/ver/no-existe"]);
    expect(await screen.findByRole("heading", { name: "No encontrado" })).toBeInTheDocument();
  });

  it("al desmontar guarda la posición actual tras cargar metadatos", async () => {
    seedState();
    const view = renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);
    fireMedia(video, "loadedmetadata");
    media.time = 33;
    view.unmount();
    expect(readProgress("rd-01")).toMatchObject({ positionMs: 33_000, watched: false });
  });

  it("al desmontar antes de loadedmetadata conserva el progreso guardado", async () => {
    seedState({
      "rd-01": makeProgress({ positionMs: 60_000, durationMs: 100_000, watched: false, updatedAt: 1 }),
    });
    const view = renderApp(["/ver/rd-01"]);
    await findVideo();
    view.unmount();
    expect(readProgress("rd-01")).toMatchObject({
      positionMs: 60_000,
      watched: false,
      updatedAt: 1,
    });
  });

  it("cambiar de fuente y desmontar antes de loadedmetadata conserva la posición", async () => {
    seedState();
    const view = renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);
    fireMedia(video, "loadedmetadata");
    media.time = 40;
    fireEvent.click(screen.getByRole("button", { name: "Dub ES · 1080p" }));
    media.time = 0;
    view.unmount();
    expect(readProgress("rd-01")).toMatchObject({ positionMs: 40_000 });
  });

  it("si la fuente nueva falla antes de cargar, el siguiente fallback conserva la posición", async () => {
    seedState();
    renderApp(["/ver/rd-01"]);
    const video = await findVideo();
    const media = setupVideo(video, 100);
    fireMedia(video, "loadedmetadata");
    media.time = 40;
    fireEvent.click(screen.getByRole("button", { name: "Dub ES · 1080p" }));
    media.time = 0;
    fireMedia(video, "error");
    expect(video).toHaveAttribute("src", `${STREAM_PROXY_BASE}/api/stream/dub480`);
    fireMedia(video, "loadedmetadata");
    expect(media.time).toBe(40);
  });
});
