import test from "node:test";
import assert from "node:assert/strict";
import { handleStreamRequest } from "../lib/stream.mjs";

const ALLOWED = "https://nakama.raulalvaradot.com";

function request(path, init = {}) {
  return new Request(`https://nakama-stream.vercel.app${path}`, init);
}

function upstreamResponse(body = "abc", headers = {}) {
  return new Response(body, {
    status: 206,
    headers: {
      "Content-Type": "video/mp4",
      "Content-Range": "bytes 0-2/100",
      "Content-Length": "3",
      "Accept-Ranges": "bytes",
      ...headers,
    },
  });
}

test("reenvía Range a Pixeldrain y devuelve 206 con CORS para el origen permitido", async () => {
  let capturedUrl;
  let capturedInit;
  const fetchImpl = async (url, init) => {
    capturedUrl = url;
    capturedInit = init;
    return upstreamResponse();
  };
  const response = await handleStreamRequest(
    request("/api/stream/jjAv2tAf", {
      headers: { Origin: ALLOWED, Range: "bytes=0-2" },
    }),
    { fetchImpl },
  );

  assert.equal(capturedUrl, "https://pixeldrain.com/api/file/jjAv2tAf");
  assert.equal(capturedInit.method, "GET");
  assert.deepEqual(capturedInit.headers, { Accept: "*/*", Range: "bytes=0-2" });
  assert.equal(JSON.stringify(capturedInit.headers).toLowerCase().includes("cf-worker"), false);
  assert.equal(JSON.stringify(capturedInit.headers).toLowerCase().includes("sec-fetch"), false);
  assert.equal(response.status, 206);
  assert.equal(await response.text(), "abc");
  assert.equal(response.headers.get("Content-Type"), "video/mp4");
  assert.equal(response.headers.get("Content-Range"), "bytes 0-2/100");
  assert.equal(response.headers.get("Accept-Ranges"), "bytes");
  assert.equal(response.headers.get("Access-Control-Allow-Origin"), ALLOWED);
  assert.equal(response.headers.get("Vary"), "Origin");
  assert.match(response.headers.get("Access-Control-Expose-Headers"), /Content-Range/);
  assert.equal(response.headers.get("Cache-Control"), "private, max-age=3600");
});

test("OPTIONS de un origen permitido responde 204 con cabeceras CORS", async () => {
  const response = await handleStreamRequest(
    request("/api/stream/jjAv2tAf", {
      method: "OPTIONS",
      headers: { Origin: ALLOWED },
    }),
    {},
  );
  assert.equal(response.status, 204);
  assert.equal(response.headers.get("Access-Control-Allow-Origin"), ALLOWED);
  assert.equal(response.headers.get("Access-Control-Allow-Methods"), "GET, HEAD, OPTIONS");
  assert.equal(response.headers.get("Access-Control-Allow-Headers"), "Range");
});

test("un origen no permitido responde 403 y no llama a Pixeldrain", async () => {
  let called = false;
  const fetchImpl = async () => {
    called = true;
    return upstreamResponse();
  };
  const response = await handleStreamRequest(
    request("/api/stream/jjAv2tAf", { headers: { Origin: "https://evil.example" } }),
    { fetchImpl },
  );
  assert.equal(response.status, 403);
  assert.deepEqual(await response.json(), { error: "forbidden_origin" });
  assert.equal(response.headers.get("Access-Control-Allow-Origin"), null);
  assert.equal(called, false);
});

test("sin Origin (curl) permite la petición sin cabecera CORS", async () => {
  const response = await handleStreamRequest(request("/api/stream/jjAv2tAf"), {
    fetchImpl: async () => upstreamResponse(),
  });
  assert.equal(response.status, 206);
  assert.equal(response.headers.get("Access-Control-Allow-Origin"), null);
});

test("un id inválido responde 400 y no llama a Pixeldrain", async () => {
  let called = false;
  const response = await handleStreamRequest(request("/api/stream/bad-id!"), {
    fetchImpl: async () => {
      called = true;
      return upstreamResponse();
    },
  });
  assert.equal(response.status, 400);
  assert.deepEqual(await response.json(), { error: "invalid_request" });
  assert.equal(called, false);
});

test("un método distinto de GET/HEAD/OPTIONS responde 405", async () => {
  const response = await handleStreamRequest(
    request("/api/stream/jjAv2tAf", { method: "POST", headers: { Origin: ALLOWED } }),
    { fetchImpl: async () => upstreamResponse() },
  );
  assert.equal(response.status, 405);
  assert.equal(response.headers.get("Allow"), "GET, HEAD, OPTIONS");
});

test("403/500/red de Pixeldrain se convierten en 502 stream_unavailable", async () => {
  for (const outcome of [
    new Response('{"value":"hotlink_detected"}', { status: 403 }),
    new Response("boom", { status: 500 }),
    new Error("network down"),
  ]) {
    const response = await handleStreamRequest(
      request("/api/stream/jjAv2tAf", { headers: { Origin: ALLOWED } }),
      {
        fetchImpl: async () => {
          if (outcome instanceof Error) throw outcome;
          return outcome;
        },
      },
    );
    assert.equal(response.status, 502);
    assert.deepEqual(await response.json(), { error: "stream_unavailable" });
    assert.equal(response.headers.get("Access-Control-Allow-Origin"), ALLOWED);
  }
});

test("416 de Pixeldrain se propaga con Content-Range", async () => {
  const response = await handleStreamRequest(
    request("/api/stream/jjAv2tAf", {
      headers: { Origin: ALLOWED, Range: "bytes=999-1000" },
    }),
    {
      fetchImpl: async () =>
        new Response(null, {
          status: 416,
          headers: { "Content-Range": "bytes */100" },
        }),
    },
  );
  assert.equal(response.status, 416);
  assert.equal(response.headers.get("Content-Range"), "bytes */100");
});

test("HEAD devuelve cabeceras sin cuerpo", async () => {
  const response = await handleStreamRequest(
    request("/api/stream/jjAv2tAf", { method: "HEAD", headers: { Origin: ALLOWED } }),
    { fetchImpl: async () => upstreamResponse() },
  );
  assert.equal(response.status, 206);
  assert.equal(response.body, null);
  assert.equal(response.headers.get("Content-Length"), "3");
});
