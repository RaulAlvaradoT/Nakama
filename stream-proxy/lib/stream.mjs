export const DEFAULT_ALLOWED_ORIGINS = [
  "https://nakama.raulalvaradot.com",
  "https://nakama-web.ingraulalvarado.workers.dev",
  "http://localhost:5173",
  "http://127.0.0.1:5173",
];

const FILE_ID_PATTERN = /^[A-Za-z0-9]+$/;

function jsonResponse(body, status, cors = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...cors,
    },
  });
}

function corsHeadersFor(origin, allowedOrigins) {
  if (!origin) return {};
  if (!allowedOrigins.has(origin)) return null;
  return {
    "Access-Control-Allow-Origin": origin,
    Vary: "Origin",
    "Access-Control-Allow-Methods": "GET, HEAD, OPTIONS",
    "Access-Control-Allow-Headers": "Range",
    "Access-Control-Expose-Headers":
      "Content-Length, Content-Range, Accept-Ranges, Content-Type",
    "Access-Control-Max-Age": "86400",
  };
}

function extractFileId(pathname) {
  const match = pathname.match(/\/stream\/([^/]+)\/?$/);
  if (!match) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch {
    return null;
  }
}

export async function handleStreamRequest(request, options = {}) {
  const fetchImpl = options.fetchImpl ?? fetch;
  const allowedOrigins = options.allowedOrigins
    ? new Set(options.allowedOrigins)
    : new Set(DEFAULT_ALLOWED_ORIGINS);

  const origin = request.headers.get("origin");
  const cors = corsHeadersFor(origin, allowedOrigins);
  if (origin && cors === null) {
    return jsonResponse({ error: "forbidden_origin" }, 403);
  }

  if (request.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: cors });
  }

  if (request.method !== "GET" && request.method !== "HEAD") {
    return jsonResponse({ error: "method_not_allowed" }, 405, {
      ...cors,
      Allow: "GET, HEAD, OPTIONS",
    });
  }

  const url = new URL(request.url);
  const fileId = extractFileId(url.pathname);
  if (!fileId || !FILE_ID_PATTERN.test(fileId)) {
    return jsonResponse({ error: "invalid_request" }, 400, cors);
  }

  const upstreamHeaders = { Accept: "*/*" };
  const range = request.headers.get("range");
  if (range) upstreamHeaders.Range = range;

  let upstream;
  try {
    upstream = await fetchImpl(`https://pixeldrain.com/api/file/${fileId}`, {
      method: "GET",
      headers: upstreamHeaders,
      redirect: "follow",
    });
  } catch {
    return jsonResponse({ error: "stream_unavailable" }, 502, cors);
  }

  if (upstream.status === 416) {
    const headers = {
      ...cors,
      "Cache-Control": "private, max-age=0",
      "Content-Range": upstream.headers.get("content-range") ?? "bytes */*",
    };
    return new Response(null, { status: 416, headers });
  }

  if (upstream.status !== 200 && upstream.status !== 206) {
    return jsonResponse({ error: "stream_unavailable" }, 502, cors);
  }

  const headers = {
    ...cors,
    "Cache-Control": "private, max-age=3600",
  };
  for (const name of [
    "content-type",
    "content-length",
    "content-range",
    "accept-ranges",
    "last-modified",
    "etag",
  ]) {
    const value = upstream.headers.get(name);
    if (value) headers[name] = value;
  }
  if (!headers["content-type"]) headers["content-type"] = "video/mp4";
  if (!headers["accept-ranges"]) headers["accept-ranges"] = "bytes";

  return new Response(request.method === "HEAD" ? null : upstream.body, {
    status: upstream.status,
    headers,
  });
}
