// @vitest-environment node
import { createHash } from "node:crypto";
import { describe, expect, it } from "vitest";
import {
  SESSION_COOKIE,
  SESSION_TTL_SECONDS,
  checkPin,
  clearSessionCookie,
  createSessionToken,
  parseCookie,
  sessionCookie,
  sha256Hex,
  timingSafeEqualHex,
  verifySessionToken,
  type AuthSecrets,
} from "./auth";

const PIN = "12345678";
const pinHash = createHash("sha256").update(PIN).digest("hex");
const secrets: AuthSecrets = { pinHash, sessionSecret: "s".repeat(64) };
const now = 1_800_000_000;

describe("sha256Hex", () => {
  it("coincide con el SHA-256 de node:crypto", async () => {
    expect(await sha256Hex(PIN)).toBe(pinHash);
  });
});

describe("timingSafeEqualHex", () => {
  it("compara cadenas iguales y rechaza longitudes o contenidos distintos", () => {
    expect(timingSafeEqualHex("abcd", "abcd")).toBe(true);
    expect(timingSafeEqualHex("abcd", "abce")).toBe(false);
    expect(timingSafeEqualHex("abcd", "abc")).toBe(false);
    expect(timingSafeEqualHex("", "")).toBe(true);
  });
});

describe("checkPin", () => {
  it("acepta solo el PIN correcto de 8 dígitos", async () => {
    await expect(checkPin(PIN, pinHash)).resolves.toBe(true);
    await expect(checkPin("87654321", pinHash)).resolves.toBe(false);
    await expect(checkPin("1234567", pinHash)).resolves.toBe(false);
    await expect(checkPin("123456789", pinHash)).resolves.toBe(false);
    await expect(checkPin("1234abcd", pinHash)).resolves.toBe(false);
    await expect(checkPin("", pinHash)).resolves.toBe(false);
    await expect(checkPin(undefined, pinHash)).resolves.toBe(false);
    await expect(checkPin(12345678, pinHash)).resolves.toBe(false);
  });
});

describe("sesión firmada", () => {
  it("valida un token antes de caducar y lo rechaza al caducar", async () => {
    const token = await createSessionToken(now, secrets);
    await expect(verifySessionToken(token, secrets, now)).resolves.toBe(true);
    await expect(
      verifySessionToken(token, secrets, now + SESSION_TTL_SECONDS - 1),
    ).resolves.toBe(true);
    await expect(
      verifySessionToken(token, secrets, now + SESSION_TTL_SECONDS),
    ).resolves.toBe(false);
  });

  it("rechaza tokens manipulados o ausentes", async () => {
    const token = await createSessionToken(now, secrets);
    const [exp, sig] = token.split(".");
    await expect(verifySessionToken(`${Number(exp) + 1000}.${sig}`, secrets, now)).resolves.toBe(false);
    const first = sig[0] === "A" ? "B" : "A";
    await expect(
      verifySessionToken(`${exp}.${first}${sig.slice(1)}`, secrets, now),
    ).resolves.toBe(false);
    await expect(verifySessionToken("basura", secrets, now)).resolves.toBe(false);
    await expect(verifySessionToken("", secrets, now)).resolves.toBe(false);
    await expect(verifySessionToken(null, secrets, now)).resolves.toBe(false);
    await expect(verifySessionToken(undefined, secrets, now)).resolves.toBe(false);
  });

  it("invalida sesiones al rotar el PIN o el secreto de sesión", async () => {
    const token = await createSessionToken(now, secrets);
    const rotatedPin = { ...secrets, pinHash: createHash("sha256").update("87654321").digest("hex") };
    const rotatedSecret = { ...secrets, sessionSecret: "x".repeat(64) };
    await expect(verifySessionToken(token, rotatedPin, now)).resolves.toBe(false);
    await expect(verifySessionToken(token, rotatedSecret, now)).resolves.toBe(false);
  });
});

describe("cookies", () => {
  it("construye la cookie de sesión con atributos seguros", () => {
    const cookie = sessionCookie("token123", true);
    expect(cookie).toContain(`${SESSION_COOKIE}=token123`);
    expect(cookie).toContain("HttpOnly");
    expect(cookie).toContain("Secure");
    expect(cookie).toContain("SameSite=Lax");
    expect(cookie).toContain("Path=/");
    expect(cookie).toContain(`Max-Age=${SESSION_TTL_SECONDS}`);
    expect(sessionCookie("token123", false)).not.toContain("Secure");
  });

  it("construye la cookie de borrado", () => {
    const cookie = clearSessionCookie(true);
    expect(cookie).toContain(`${SESSION_COOKIE}=`);
    expect(cookie).toContain("Max-Age=0");
    expect(cookie).toContain("HttpOnly");
    expect(cookie).toContain("Secure");
  });

  it("parseCookie extrae la cookie entre varias", () => {
    expect(parseCookie("a=1; nakama_session=abc.def; b=2", SESSION_COOKIE)).toBe("abc.def");
    expect(parseCookie("a=1; b=2", SESSION_COOKIE)).toBeNull();
    expect(parseCookie(null, SESSION_COOKIE)).toBeNull();
  });
});
