// @vitest-environment node
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";

const root = process.cwd();

describe("index.html sin SEO", () => {
  const html = readFileSync(resolve(root, "index.html"), "utf8");

  it("declara idioma español, noindex, manifest e icono", () => {
    expect(html).toContain('lang="es"');
    expect(html).toMatch(/<meta\s+name="robots"\s+content="[^"]*noindex/);
    expect(html).toContain("noindex, nofollow, noarchive");
    expect(html).toContain("manifest.webmanifest");
    expect(html).toContain('name="theme-color"');
    expect(html).toContain('rel="icon"');
  });

  it("no incluye metadatos de indexación, redes sociales ni service worker", () => {
    expect(html).not.toContain("og:");
    expect(html).not.toContain("twitter:");
    expect(html).not.toMatch(/name=["']description["']/);
    expect(html).not.toContain("keywords");
    expect(html).not.toContain("serviceWorker");
  });
});

describe("manifest.webmanifest", () => {
  const manifest = JSON.parse(
    readFileSync(resolve(root, "public/manifest.webmanifest"), "utf8"),
  ) as {
    name: string;
    short_name: string;
    start_url: string;
    scope: string;
    display: string;
    background_color: string;
    theme_color: string;
    icons: Array<{ src: string; sizes: string; type: string }>;
  };

  it("declara la PWA Nakama instalable con iconos 192 y 512", () => {
    expect(manifest.name).toBe("Nakama");
    expect(manifest.short_name).toBe("Nakama");
    expect(manifest.start_url).toBe("/");
    expect(manifest.scope).toBe("/");
    expect(manifest.display).toBe("standalone");
    expect(manifest.background_color).toBe("#07080A");
    expect(manifest.theme_color).toBe("#07080A");
    expect(manifest.icons).toEqual(
      expect.arrayContaining([
        { src: "/icons/icon-192.png", sizes: "192x192", type: "image/png" },
        { src: "/icons/icon-512.png", sizes: "512x512", type: "image/png" },
      ]),
    );
  });
});
