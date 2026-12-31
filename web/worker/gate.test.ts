// @vitest-environment node
import { describe, expect, it } from "vitest";
import { renderGatePage, renderRobotsTxt } from "./gate";

describe("renderGatePage", () => {
  it("incluye la pantalla de PIN, noindex y el nonce sin recursos externos", () => {
    const html = renderGatePage("abc123");
    expect(html).toContain("noindex");
    expect(html).toContain('name="robots"');
    expect(html).toContain('maxlength="8"');
    expect(html).toContain('inputmode="numeric"');
    expect(html).toContain('nonce="abc123"');
    expect(html).toContain("/brand/logo.png");
    expect(html).toContain('class="gate-logo"');
    expect(html).toContain("Acceso privado");
    expect(html).toContain("/api/login");
    expect(html).toContain("location.reload()");
    expect(html).not.toContain("http://");
    expect(html).not.toContain("https://");
    expect(html).toContain("role=\"alert\"");
    expect(html).toContain("PIN incorrecto");
    expect(html).toContain("Demasiados intentos");
  });

  it("genera HTML distinto con otro nonce", () => {
    expect(renderGatePage("abc123")).not.toBe(renderGatePage("xyz789"));
  });
});

describe("renderRobotsTxt", () => {
  it("bloquea todos los rastreadores", () => {
    expect(renderRobotsTxt()).toBe("User-agent: *\nDisallow: /\n");
  });
});
