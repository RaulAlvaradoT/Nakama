import { describe, expect, it } from "vitest";
import { continueWatching, isEpisodeWatched, resumePositionMs, watchedCount } from "./progress";
import { makeArc, makeCatalog, makeEpisode, makeProgress, makeSaga } from "../test/fixtures";
import type { ProgressItem } from "./state";

describe("resumePositionMs", () => {
  it("devuelve 0 si no hay progreso, está visto o no supera 5 s", () => {
    expect(resumePositionMs(undefined)).toBe(0);
    expect(resumePositionMs(makeProgress({ watched: true, positionMs: 60_000 }))).toBe(0);
    expect(resumePositionMs(makeProgress({ positionMs: 5000 }))).toBe(0);
    expect(resumePositionMs(makeProgress({ positionMs: 5001 }))).toBe(5001);
  });
});

describe("continueWatching", () => {
  const ep1 = makeEpisode({ episodeKey: "ep-1", title: "Primero" });
  const ep2 = makeEpisode({ episodeKey: "ep-2", title: "Segundo" });
  const saga = makeSaga({ arcs: [makeArc({ episodes: [ep1, ep2] })] });
  const catalog = makeCatalog({ sagas: [saga] });

  it("devuelve null sin progreso o si todos los elementos se ignoran", () => {
    expect(continueWatching(catalog, {})).toBeNull();
    expect(
      continueWatching(catalog, {
        "ep-1": makeProgress({ watched: true }),
        "ep-2": makeProgress({ positionMs: 5000 }),
        inexistente: makeProgress({ positionMs: 60_000 }),
      }),
    ).toBeNull();
  });

  it("ignora vistos, ≤5000 ms, duración 0 y episodios inexistentes, y elige el más reciente", () => {
    const progress: Record<string, ProgressItem> = {
      "ep-1": makeProgress({ positionMs: 60_000, updatedAt: 10 }),
      "ep-2": makeProgress({ positionMs: 70_000, updatedAt: 20 }),
      inexistente: makeProgress({ positionMs: 80_000, updatedAt: 30 }),
    };
    const result = continueWatching(catalog, progress);
    expect(result?.episode.episodeKey).toBe("ep-2");
    expect(result?.positionMs).toBe(70_000);
    expect(result?.arc.slug).toBe(saga.arcs[0].slug);
    expect(result?.saga.slug).toBe(saga.slug);

    expect(
      continueWatching(catalog, { "ep-1": makeProgress({ durationMs: 0, updatedAt: 10 }) }),
    ).toBeNull();
  });
});

describe("conteo de vistos", () => {
  it("cuenta episodios vistos del arco e informa si uno está visto", () => {
    const ep1 = makeEpisode({ episodeKey: "ep-1" });
    const ep2 = makeEpisode({ episodeKey: "ep-2" });
    const arc = makeArc({ episodes: [ep1, ep2] });
    const progress: Record<string, ProgressItem> = {
      "ep-1": makeProgress({ watched: true }),
      "ep-2": makeProgress({ watched: false }),
    };
    expect(watchedCount(arc, progress)).toBe(1);
    expect(isEpisodeWatched("ep-1", progress)).toBe(true);
    expect(isEpisodeWatched("ep-2", progress)).toBe(false);
    expect(isEpisodeWatched("ep-3", progress)).toBe(false);
  });
});
