// @vitest-environment node
import { createHash } from "node:crypto";
import { afterEach, describe, expect, it, vi } from "vitest";
import worker from "./index";
import {
  SESSION_COOKIE,
  createSessionToken,
  parseCookie,
  verifySessionToken,
  type AuthSecrets,
} from "./auth";
import { APP_CSP, NOINDEX_VALUE } from "./http";
import { STREAM_PROXY_BASE } from "../shared/stream";
import type { Env } from "./types";

const PIN = "12345678";
const pinHash = createHash("sha256").update(PIN).digest("hex");
const secrets: AuthSecrets = { pinHash, sessionSecret: "s".repeat(64) };
const BASE_URL = "https://nakama.test";
const nowSeconds = () => Math.floor(Date.now() / 1000);

function makeEnv(overrides: Partial<Env> = {}) {
  const assets = {
    fetch: vi.fn(
      async () =>
        new Response("<html>app</html>", {
          status: 200,
          headers: {
            "Content-Type": "text/html",
            "Cache-Control": "public, max-age=0, must-revalidate",
          },
        }),
    ),
  };
  const limiter = {
    limit: vi.fn(async () => ({ success: true })),
  };
  const env: Env = {
    ASSETS: assets,
    ACCESS_PIN_HASH: pinHash,
    SESSION_SECRET: secrets.sessionSecret,
    R2_PUBLIC_BASE: "https://r2.example.test",
    LOGIN_RATE_LIMITER: limiter,
    ...overrides,
  };
  return { env, assets, limiter };
}

function request(path: string, init?: RequestInit): Request {
  return new Request(`${BASE_URL}${path}`, init);
}

function loginRequest(
  pin: unknown,
  options: { body?: string; contentType?: string | null; headers?: Record<string, string>; url?: string } = {},
): Request {
  const headers = new Headers(options.headers);
  if (options.contentType !== null) {
    headers.set("Content-Type", options.contentType ?? "application/json");
  }
  return new Request(options.url ?? `${BASE_URL}/api/login`, {
    method: "POST",
    headers,
    body: options.body ?? JSON.stringify({ pin }),
  });
}

async function cookieHeader(): Promise<string> {
  return `${SESSION_COOKIE}=${await createSessionToken(nowSeconds(), secrets)}`;
}

function mockR2(response: Response | Error) {
  const fetchMock = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) => {
    if (response instanceof Error) throw response;
    return response.clone();
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("puerta de acceso", () => {
  it("GET / sin cookie devuelve la puerta y no toca ASSETS ni R2", async () => {
    const { env, assets } = makeEnv();
    const fetchMock = mockR2(new Response("{}"));
    const response = await worker.fetch(request("/"), env);
    const html = await response.text();

    expect(response.status).toBe(200);
    expect(response.headers.get("Content-Type")).toContain("text/html");
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(response.headers.get("Content-Security-Policy")).toContain("nonce-");
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(html).toContain('name="robots"');
    expect(html).toContain("noindex");
    expect(html).toContain('id="pin"');
    expect(assets.fetch).not.toHaveBeenCalled();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("GET /assets/app.js sin cookie devuelve la puerta", async () => {
    const { env, assets } = makeEnv();
    const response = await worker.fetch(request("/assets/app.js"), env);

    expect(response.status).toBe(200);
    expect(response.headers.get("Content-Type")).toContain("text/html");
    expect(await response.text()).toContain('id="pin"');
    expect(assets.fetch).not.toHaveBeenCalled();
  });

  it("GET /api/catalog sin cookie devuelve 401 JSON", async () => {
    const { env, assets } = makeEnv();
    const fetchMock = mockR2(new Response("{}"));
    const response = await worker.fetch(request("/api/catalog"), env);

    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({ error: "unauthorized" });
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(assets.fetch).not.toHaveBeenCalled();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("GET /robots.txt es público y responde Disallow: /", async () => {
    const { env, assets } = makeEnv();
    const response = await worker.fetch(request("/robots.txt"), env);

    expect(response.status).toBe(200);
    expect(response.headers.get("Content-Type")).toContain("text/plain");
    expect(await response.text()).toBe("User-agent: *\nDisallow: /\n");
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(assets.fetch).not.toHaveBeenCalled();
  });

  it("GET y HEAD /brand/logo.png son públicos con caché y cabeceras de seguridad, sin tocar R2", async () => {
    const { env, assets } = makeEnv();
    const fetchMock = mockR2(new Response("{}"));
    const png = new Uint8Array([0x89, 0x50, 0x4e, 0x47]);
    assets.fetch.mockResolvedValueOnce(
      new Response(png, { status: 200, headers: { "Content-Type": "image/png" } }),
    );
    const response = await worker.fetch(request("/brand/logo.png"), env);
    expect(response.status).toBe(200);
    expect(response.headers.get("Content-Type")).toBe("image/png");
    expect(response.headers.get("Cache-Control")).toBe("public, max-age=86400");
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(response.headers.get("Content-Security-Policy")).toBe(APP_CSP);
    expect(response.headers.get("X-Content-Type-Options")).toBe("nosniff");
    expect(assets.fetch).toHaveBeenCalledTimes(1);
    expect(fetchMock).not.toHaveBeenCalled();

    assets.fetch.mockResolvedValueOnce(
      new Response(png, { status: 200, headers: { "Content-Type": "image/png" } }),
    );
    const head = await worker.fetch(request("/brand/logo.png", { method: "HEAD" }), env);
    expect(head.status).toBe(200);
    expect(head.headers.get("Cache-Control")).toBe("public, max-age=86400");
    expect(await head.text()).toBe("");
    expect(assets.fetch).toHaveBeenCalledTimes(2);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("POST /brand/logo.png devuelve 405 con Allow GET, HEAD", async () => {
    const { env, assets } = makeEnv();
    const response = await worker.fetch(request("/brand/logo.png", { method: "POST" }), env);
    expect(response.status).toBe(405);
    expect(response.headers.get("Allow")).toBe("GET, HEAD");
    expect(assets.fetch).not.toHaveBeenCalled();
  });

  it("POST /api/logout limpia la cookie y responde 204 con y sin cookie", async () => {
    const { env } = makeEnv();
    const variants: Array<Record<string, string>> = [{}, { Cookie: await cookieHeader() }];
    for (const headers of variants) {
      const response = await worker.fetch(
        request("/api/logout", { method: "POST", headers }),
        env,
      );
      const cookie = response.headers.get("Set-Cookie") ?? "";
      expect(response.status).toBe(204);
      expect(cookie).toContain(`${SESSION_COOKIE}=;`);
      expect(cookie).toContain("Max-Age=0");
      expect(response.headers.get("Cache-Control")).toBe("no-store");
      expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    }
  });
});

describe("configuración de secretos", () => {
  it("responde 500 JSON con cabeceras si los secretos faltan o son inválidos, sin tocar ASSETS ni R2", async () => {
    const brokenCases: Array<[string, Partial<Env>]> = [
      ["ACCESS_PIN_HASH vacío", { ACCESS_PIN_HASH: "" }],
      ["ACCESS_PIN_HASH inválido", { ACCESS_PIN_HASH: "abc" }],
      ["SESSION_SECRET vacío", { SESSION_SECRET: "" }],
      ["SESSION_SECRET corto", { SESSION_SECRET: "corto" }],
    ];
    for (const [label, override] of brokenCases) {
      const { env, assets, limiter } = makeEnv(override);
      const fetchMock = mockR2(new Response("{}"));
      const requests = [
        request("/"),
        request("/brand/logo.png"),
        request("/api/catalog", { headers: { Cookie: `${SESSION_COOKIE}=9999999999.AAAA` } }),
        loginRequest(PIN),
        request("/robots.txt"),
        request("/api/logout", { method: "POST" }),
      ];
      for (const req of requests) {
        const response = await worker.fetch(req, env);
        expect(response.status, label).toBe(500);
        expect(await response.json(), label).toEqual({ error: "server_misconfigured" });
        expect(response.headers.get("X-Robots-Tag"), label).toBe(NOINDEX_VALUE);
        expect(response.headers.get("Content-Type"), label).toContain("application/json");
        expect(response.headers.get("Set-Cookie"), label).toBeNull();
      }
      expect(assets.fetch).not.toHaveBeenCalled();
      expect(fetchMock).not.toHaveBeenCalled();
      expect(limiter.limit).not.toHaveBeenCalled();
    }

    const base = makeEnv();
    const missing = { ...base.env } as Partial<Env>;
    delete missing.ACCESS_PIN_HASH;
    delete missing.SESSION_SECRET;
    const response = await worker.fetch(request("/"), missing as Env);
    expect(response.status).toBe(500);
    expect(await response.json()).toEqual({ error: "server_misconfigured" });
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(base.assets.fetch).not.toHaveBeenCalled();
  });
});

describe("login", () => {
  it("con PIN incorrecto responde 401 sin cookie y aplica rate limit por IP", async () => {
    const { env, limiter } = makeEnv();
    const response = await worker.fetch(
      loginRequest("87654321", { headers: { "CF-Connecting-IP": "1.2.3.4" } }),
      env,
    );

    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({ error: "invalid_pin" });
    expect(response.headers.get("Set-Cookie")).toBeNull();
    expect(limiter.limit).toHaveBeenCalledWith({ key: "1.2.3.4" });
  });

  it("responde 400 con JSON roto, 400 con PIN de 7 dígitos, 415 sin JSON y 413 si el cuerpo supera 1024 bytes", async () => {
    const { env } = makeEnv();
    const cases: Array<[Request, number, string]> = [
      [loginRequest(undefined, { body: "{" }), 400, "invalid_request"],
      [loginRequest("1234567"), 400, "invalid_request"],
      [loginRequest(PIN, { contentType: "text/plain" }), 415, "unsupported_media_type"],
      [loginRequest(PIN, { body: "x".repeat(1025) }), 413, "payload_too_large"],
    ];
    for (const [req, status, error] of cases) {
      const response = await worker.fetch(req, env);
      expect(response.status).toBe(status);
      expect(await response.json()).toEqual({ error });
      expect(response.headers.get("Set-Cookie")).toBeNull();
    }
  });

  it("con rate limit agotado responde 429 y Retry-After 60 incluso con PIN correcto", async () => {
    const { env, limiter } = makeEnv();
    limiter.limit.mockResolvedValueOnce({ success: false });
    const response = await worker.fetch(loginRequest(PIN), env);

    expect(response.status).toBe(429);
    expect(await response.json()).toEqual({ error: "rate_limited" });
    expect(response.headers.get("Retry-After")).toBe("60");
    expect(response.headers.get("Set-Cookie")).toBeNull();
  });

  it("con PIN correcto crea una cookie de sesión válida y no-store", async () => {
    const { env } = makeEnv();
    const response = await worker.fetch(loginRequest(PIN), env);
    const cookie = response.headers.get("Set-Cookie") ?? "";

    expect(response.status).toBe(200);
    expect(await response.json()).toEqual({ ok: true });
    expect(cookie).toContain(`${SESSION_COOKIE}=`);
    expect(cookie).toContain("HttpOnly");
    expect(cookie).toContain("SameSite=Lax");
    expect(cookie).toContain(`Max-Age=${30 * 24 * 60 * 60}`);
    expect(cookie).toContain("Secure");
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    const token = parseCookie(cookie, SESSION_COOKIE);
    await expect(verifySessionToken(token, secrets, nowSeconds())).resolves.toBe(true);
  });

  it("en localhost por HTTP no añade Secure a la cookie", async () => {
    const { env } = makeEnv();
    const response = await worker.fetch(
      loginRequest(PIN, { url: "http://localhost:8787/api/login" }),
      env,
    );
    const cookie = response.headers.get("Set-Cookie") ?? "";
    expect(response.status).toBe(200);
    expect(cookie).not.toContain("Secure");
  });
});

describe("acceso autenticado", () => {
  it("GET / con cookie válida sirve ASSETS con cabeceras de seguridad y no-store", async () => {
    const { env, assets } = makeEnv();
    const cookie = await cookieHeader();
    const response = await worker.fetch(request("/", { headers: { Cookie: cookie } }), env);

    expect(response.status).toBe(200);
    expect(await response.text()).toBe("<html>app</html>");
    expect(response.headers.get("Content-Type")).toContain("text/html");
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(response.headers.get("Content-Security-Policy")).toBe(APP_CSP);
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(assets.fetch).toHaveBeenCalledTimes(1);
  });

  it("GET /assets/app.js con cookie conserva Cache-Control de ASSETS y añade X-Robots-Tag", async () => {
    const { env, assets } = makeEnv();
    assets.fetch.mockResolvedValueOnce(
      new Response("console.log(1)", {
        status: 200,
        headers: {
          "Content-Type": "text/javascript",
          "Cache-Control": "public, max-age=31536000, immutable",
        },
      }),
    );
    const response = await worker.fetch(
      request("/assets/app.js", { headers: { Cookie: await cookieHeader() } }),
      env,
    );

    expect(response.status).toBe(200);
    expect(response.headers.get("Cache-Control")).toBe("public, max-age=31536000, immutable");
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(response.headers.get("Content-Security-Policy")).toBe(APP_CSP);
  });

  it("cookie manipulada equivale a no autenticado", async () => {
    const { env, assets } = makeEnv();
    const token = await createSessionToken(nowSeconds(), secrets);
    const [exp, sig] = token.split(".");
    const tampered = `${exp}.${sig[0] === "A" ? "B" : "A"}${sig.slice(1)}`;
    const cookie = `${SESSION_COOKIE}=${tampered}`;

    const page = await worker.fetch(request("/", { headers: { Cookie: cookie } }), env);
    expect(page.status).toBe(200);
    expect(await page.text()).toContain('id="pin"');
    const api = await worker.fetch(request("/api/catalog", { headers: { Cookie: cookie } }), env);
    expect(api.status).toBe(401);
    expect(assets.fetch).not.toHaveBeenCalled();
  });

  it("token expirado equivale a no autenticado", async () => {
    const { env, assets } = makeEnv();
    const expired = await createSessionToken(nowSeconds() - 31 * 24 * 60 * 60, secrets);
    const cookie = `${SESSION_COOKIE}=${expired}`;
    const page = await worker.fetch(request("/", { headers: { Cookie: cookie } }), env);
    expect(await page.text()).toContain('id="pin"');
    const api = await worker.fetch(request("/api/catalog", { headers: { Cookie: cookie } }), env);
    expect(api.status).toBe(401);
    expect(assets.fetch).not.toHaveBeenCalled();
  });
});

describe("catálogo", () => {
  it("GET /api/catalog con cookie llama a R2 y devuelve JSON no-store", async () => {
    const { env, assets } = makeEnv();
    const body = JSON.stringify({ version: "v1", sagas: [] });
    const fetchMock = mockR2(
      new Response(body, { status: 200, headers: { "Content-Type": "application/json" } }),
    );
    const response = await worker.fetch(
      request("/api/catalog", { headers: { Cookie: await cookieHeader() } }),
      env,
    );

    expect(response.status).toBe(200);
    expect(await response.text()).toBe(body);
    expect(response.headers.get("Content-Type")).toContain("application/json");
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock.mock.calls[0][0]).toBe("https://r2.example.test/public-catalog.json");
    expect(assets.fetch).not.toHaveBeenCalled();
  });

  it("si R2 devuelve error responde 502 catalog_unavailable", async () => {
    const { env } = makeEnv();
    mockR2(new Response("boom", { status: 500 }));
    const response = await worker.fetch(
      request("/api/catalog", { headers: { Cookie: await cookieHeader() } }),
      env,
    );
    expect(response.status).toBe(502);
    expect(await response.json()).toEqual({ error: "catalog_unavailable" });
    expect(response.headers.get("X-Robots-Tag")).toBe(NOINDEX_VALUE);
  });

  it("si fetch a R2 rechaza responde 502 catalog_unavailable", async () => {
    const { env } = makeEnv();
    mockR2(new Error("network down"));
    const response = await worker.fetch(
      request("/api/catalog", { headers: { Cookie: await cookieHeader() } }),
      env,
    );
    expect(response.status).toBe(502);
    expect(await response.json()).toEqual({ error: "catalog_unavailable" });
  });
});

describe("streaming de vídeo", () => {
  it("la CSP de la app permite medios same-origin y el proxy de Vercel, no Pixeldrain directo", () => {
    expect(APP_CSP).toContain(`media-src 'self' ${STREAM_PROXY_BASE}`);
    expect(APP_CSP).not.toContain("pixeldrain");
  });
});

describe("rutas y métodos", () => {
  it("GET /api/desconocido con cookie devuelve 404 JSON", async () => {
    const { env, assets } = makeEnv();
    const response = await worker.fetch(
      request("/api/desconocido", { headers: { Cookie: await cookieHeader() } }),
      env,
    );
    expect(response.status).toBe(404);
    expect(await response.json()).toEqual({ error: "not_found" });
    expect(response.headers.get("Cache-Control")).toBe("no-store");
    expect(assets.fetch).not.toHaveBeenCalled();
  });

  it("métodos incorrectos devuelven 405 con Allow", async () => {
    const { env, assets } = makeEnv();
    const loginGet = await worker.fetch(request("/api/login"), env);
    expect(loginGet.status).toBe(405);
    expect(loginGet.headers.get("Allow")).toBe("POST");

    const cookie = await cookieHeader();
    const catalogPost = await worker.fetch(
      request("/api/catalog", { method: "POST", headers: { Cookie: cookie } }),
      env,
    );
    expect(catalogPost.status).toBe(405);
    expect(catalogPost.headers.get("Allow")).toBe("GET");

    const assetDelete = await worker.fetch(
      request("/assets/app.js", { method: "DELETE", headers: { Cookie: cookie } }),
      env,
    );
    expect(assetDelete.status).toBe(405);
    expect(assetDelete.headers.get("Allow")).toBe("GET, HEAD");
    expect(assets.fetch).not.toHaveBeenCalled();
  });
});
