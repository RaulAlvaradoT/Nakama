import {
  SESSION_COOKIE,
  checkPin,
  clearSessionCookie,
  createSessionToken,
  parseCookie,
  sessionCookie,
  verifySessionToken,
} from "./auth";
import { fetchPublicCatalog } from "./catalog";
import { renderGatePage, renderRobotsTxt } from "./gate";
import { applySecurityHeaders, gateCsp, jsonResponse } from "./http";
import type { Env } from "./types";

const MAX_LOGIN_BODY_BYTES = 1024;
const PIN_HASH_PATTERN = /^[0-9a-f]{64}$/i;
const MIN_SESSION_SECRET_LENGTH = 32;

function secretsConfigError(env: Env): boolean {
  return (
    typeof env.ACCESS_PIN_HASH !== "string" ||
    !PIN_HASH_PATTERN.test(env.ACCESS_PIN_HASH) ||
    typeof env.SESSION_SECRET !== "string" ||
    env.SESSION_SECRET.trim().length < MIN_SESSION_SECRET_LENGTH
  );
}

function nowSeconds(): number {
  return Math.floor(Date.now() / 1000);
}

function secretsOf(env: Env) {
  return { pinHash: env.ACCESS_PIN_HASH, sessionSecret: env.SESSION_SECRET };
}

function isLocalHttp(url: string): boolean {
  return url.startsWith("http://localhost") || url.startsWith("http://127.0.0.1");
}

function makeNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function methodNotAllowed(allow: string): Response {
  return jsonResponse({ error: "method_not_allowed" }, 405, { Allow: allow });
}

function gateResponse(): Response {
  const nonce = makeNonce();
  const headers = new Headers({
    "Content-Type": "text/html; charset=utf-8",
    "Cache-Control": "no-store",
  });
  applySecurityHeaders(headers, gateCsp(nonce));
  return new Response(renderGatePage(nonce), { status: 200, headers });
}

async function handleLogin(request: Request, env: Env): Promise<Response> {
  if (request.method !== "POST") return methodNotAllowed("POST");

  const contentType = (request.headers.get("Content-Type") ?? "")
    .split(";")[0]
    .trim()
    .toLowerCase();
  if (contentType !== "application/json") {
    return jsonResponse({ error: "unsupported_media_type" }, 415);
  }

  const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
  const { success } = await env.LOGIN_RATE_LIMITER.limit({ key: ip });
  if (!success) {
    return jsonResponse({ error: "rate_limited" }, 429, { "Retry-After": "60" });
  }

  const declaredLength = Number(request.headers.get("Content-Length") ?? "0");
  if (Number.isFinite(declaredLength) && declaredLength > MAX_LOGIN_BODY_BYTES) {
    return jsonResponse({ error: "payload_too_large" }, 413);
  }

  const text = await request.text();
  if (new TextEncoder().encode(text).byteLength > MAX_LOGIN_BODY_BYTES) {
    return jsonResponse({ error: "payload_too_large" }, 413);
  }

  let payload: unknown;
  try {
    payload = JSON.parse(text);
  } catch {
    return jsonResponse({ error: "invalid_request" }, 400);
  }
  if (typeof payload !== "object" || payload === null || Array.isArray(payload)) {
    return jsonResponse({ error: "invalid_request" }, 400);
  }

  const pin = (payload as { pin?: unknown }).pin;
  if (typeof pin !== "string" || !/^\d{8}$/.test(pin)) {
    return jsonResponse({ error: "invalid_request" }, 400);
  }
  if (!(await checkPin(pin, env.ACCESS_PIN_HASH))) {
    return jsonResponse({ error: "invalid_pin" }, 401);
  }

  const token = await createSessionToken(nowSeconds(), secretsOf(env));
  const secure = !isLocalHttp(request.url);
  return jsonResponse(
    { ok: true },
    200,
    { "Set-Cookie": sessionCookie(token, secure) },
  );
}

function handleLogout(request: Request): Response {
  if (request.method !== "POST") return methodNotAllowed("POST");
  const headers = new Headers({
    "Cache-Control": "no-store",
    "Set-Cookie": clearSessionCookie(!isLocalHttp(request.url)),
  });
  applySecurityHeaders(headers);
  return new Response(null, { status: 204, headers });
}

async function handleCatalog(env: Env): Promise<Response> {
  let upstream: Response;
  try {
    upstream = await fetchPublicCatalog(env);
  } catch {
    return jsonResponse({ error: "catalog_unavailable" }, 502);
  }
  if (!upstream.ok) {
    return jsonResponse({ error: "catalog_unavailable" }, 502);
  }
  const body = await upstream.arrayBuffer();
  const headers = new Headers({
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
  });
  applySecurityHeaders(headers);
  return new Response(body, { status: 200, headers });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (secretsConfigError(env)) {
      return jsonResponse({ error: "server_misconfigured" }, 500);
    }
    const url = new URL(request.url);
    const path = url.pathname;

    if (path === "/robots.txt") {
      if (request.method !== "GET" && request.method !== "HEAD") {
        return methodNotAllowed("GET, HEAD");
      }
      const headers = new Headers({
        "Content-Type": "text/plain; charset=utf-8",
        "Cache-Control": "no-store",
      });
      applySecurityHeaders(headers);
      return new Response(request.method === "HEAD" ? null : renderRobotsTxt(), {
        status: 200,
        headers,
      });
    }

    if (path === "/brand/logo.png") {
      if (request.method !== "GET" && request.method !== "HEAD") {
        return methodNotAllowed("GET, HEAD");
      }
      const asset = await env.ASSETS.fetch(request);
      const headers = new Headers(asset.headers);
      applySecurityHeaders(headers);
      headers.set("Cache-Control", "public, max-age=86400");
      return new Response(request.method === "HEAD" ? null : asset.body, {
        status: asset.status,
        headers,
      });
    }

    if (path === "/api/login") return handleLogin(request, env);
    if (path === "/api/logout") return handleLogout(request);

    const token = parseCookie(request.headers.get("Cookie"), SESSION_COOKIE);
    const authenticated = await verifySessionToken(token, secretsOf(env), nowSeconds());
    if (!authenticated) {
      if (path.startsWith("/api/")) {
        return jsonResponse({ error: "unauthorized" }, 401);
      }
      return gateResponse();
    }

    if (path === "/api/catalog") {
      if (request.method !== "GET") return methodNotAllowed("GET");
      return handleCatalog(env);
    }

    if (path.startsWith("/api/")) {
      return jsonResponse({ error: "not_found" }, 404);
    }

    if (request.method !== "GET" && request.method !== "HEAD") {
      return methodNotAllowed("GET, HEAD");
    }

    const assetResponse = await env.ASSETS.fetch(request);
    const headers = new Headers(assetResponse.headers);
    applySecurityHeaders(headers);
    if (path === "/" || path.endsWith(".html")) {
      headers.set("Cache-Control", "no-store");
    }
    return new Response(request.method === "HEAD" ? null : assetResponse.body, {
      status: assetResponse.status,
      statusText: assetResponse.statusText,
      headers,
    });
  },
};
