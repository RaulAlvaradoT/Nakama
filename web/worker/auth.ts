export const SESSION_COOKIE = "nakama_session";
export const SESSION_TTL_SECONDS = 30 * 24 * 60 * 60;

export interface AuthSecrets {
  pinHash: string;
  sessionSecret: string;
}

const encoder = new TextEncoder();

function bytesToHex(bytes: Uint8Array): string {
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function bytesToBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

export async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(value));
  return bytesToHex(new Uint8Array(digest));
}

export function timingSafeEqualHex(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let index = 0; index < a.length; index += 1) {
    diff |= a.charCodeAt(index) ^ b.charCodeAt(index);
  }
  return diff === 0;
}

export async function checkPin(pin: unknown, pinHash: string): Promise<boolean> {
  if (typeof pin !== "string" || !/^\d{8}$/.test(pin)) return false;
  const digest = await sha256Hex(pin);
  return timingSafeEqualHex(digest, pinHash.toLowerCase());
}

async function signingKey(secrets: AuthSecrets): Promise<CryptoKey> {
  const material = await crypto.subtle.digest(
    "SHA-256",
    encoder.encode(`${secrets.sessionSecret}:${secrets.pinHash}`),
  );
  return crypto.subtle.importKey(
    "raw",
    material,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
}

async function sign(value: string, secrets: AuthSecrets): Promise<string> {
  const key = await signingKey(secrets);
  const signature = await crypto.subtle.sign("HMAC", key, encoder.encode(value));
  return bytesToBase64Url(signature);
}

export async function createSessionToken(
  nowSeconds: number,
  secrets: AuthSecrets,
): Promise<string> {
  const expires = nowSeconds + SESSION_TTL_SECONDS;
  const signature = await sign(`v1.${expires}`, secrets);
  return `${expires}.${signature}`;
}

export async function verifySessionToken(
  token: string | null | undefined,
  secrets: AuthSecrets,
  nowSeconds: number,
): Promise<boolean> {
  if (!token) return false;
  const parts = token.split(".");
  if (parts.length !== 2) return false;
  const [expiresPart, signature] = parts;
  if (!/^\d+$/.test(expiresPart) || signature.length === 0) return false;
  const expires = Number(expiresPart);
  if (!Number.isSafeInteger(expires) || expires <= nowSeconds) return false;
  const expected = await sign(`v1.${expires}`, secrets);
  return timingSafeEqualHex(signature, expected);
}

export function parseCookie(header: string | null, name: string): string | null {
  if (!header) return null;
  for (const part of header.split(";")) {
    const separator = part.indexOf("=");
    if (separator < 0) continue;
    const key = part.slice(0, separator).trim();
    if (key === name) return part.slice(separator + 1).trim();
  }
  return null;
}

export function sessionCookie(token: string, secure: boolean): string {
  return `${SESSION_COOKIE}=${token}; HttpOnly; SameSite=Lax; Path=/; Max-Age=${SESSION_TTL_SECONDS}${secure ? "; Secure" : ""}`;
}

export function clearSessionCookie(secure: boolean): string {
  return `${SESSION_COOKIE}=; HttpOnly; SameSite=Lax; Path=/; Max-Age=0${secure ? "; Secure" : ""}`;
}
