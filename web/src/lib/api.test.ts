import { afterEach, describe, expect, it, vi } from "vitest";
import { CatalogError, UnauthorizedError, fetchCatalog } from "./api";
import { makeCatalog } from "../test/fixtures";

function mockFetchResponse(response: Response | Error) {
  const fetchMock = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) => {
    if (response instanceof Error) throw response;
    return response;
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("fetchCatalog", () => {
  it("devuelve el catálogo validado y pide /api/catalog con credenciales y sin caché", async () => {
    const catalog = makeCatalog();
    const fetchMock = mockFetchResponse(
      new Response(JSON.stringify(catalog), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    const result = await fetchCatalog();

    expect(result).toEqual(catalog);
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/catalog",
      expect.objectContaining({ credentials: "same-origin", cache: "no-store" }),
    );
  });

  it("lanza UnauthorizedError con 401", async () => {
    mockFetchResponse(new Response(JSON.stringify({ error: "unauthorized" }), { status: 401 }));
    await expect(fetchCatalog()).rejects.toBeInstanceOf(UnauthorizedError);
  });

  it("lanza CatalogError con 500 o error de red", async () => {
    mockFetchResponse(new Response("boom", { status: 500 }));
    await expect(fetchCatalog()).rejects.toBeInstanceOf(CatalogError);
    mockFetchResponse(new Error("network"));
    await expect(fetchCatalog()).rejects.toBeInstanceOf(CatalogError);
  });

  it("lanza CatalogError si el JSON no valida el schema", async () => {
    mockFetchResponse(
      new Response(JSON.stringify({ version: "v1", sagas: "no" }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    await expect(fetchCatalog()).rejects.toBeInstanceOf(CatalogError);
    mockFetchResponse(new Response("no es json", { status: 200 }));
    await expect(fetchCatalog()).rejects.toBeInstanceOf(CatalogError);
  });
});
