import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const scriptDir = path.dirname(fileURLToPath(import.meta.url));
const webDir = path.resolve(scriptDir, "..");
const repoRoot = path.resolve(webDir, "..");
const drawableDir = path.join(repoRoot, "android", "app", "src", "main", "res", "drawable-nodpi");
const fontDir = path.join(repoRoot, "android", "app", "src", "main", "res", "font");
const brandDir = path.join(repoRoot, "assets", "source", "brand");
const publicDir = path.join(webDir, "public");

function fail(message) {
  console.error(`sync-assets: ${message}`);
  process.exit(1);
}

function copyMatching(sourceDir, pattern, destDir) {
  if (!fs.existsSync(sourceDir)) fail(`falta el directorio ${sourceDir}`);
  const files = fs
    .readdirSync(sourceDir)
    .filter((name) => pattern.test(name))
    .sort();
  if (files.length === 0) fail(`no hay archivos ${pattern} en ${sourceDir}`);
  fs.mkdirSync(destDir, { recursive: true });
  for (const file of files) {
    fs.copyFileSync(path.join(sourceDir, file), path.join(destDir, file));
  }
  return files.length;
}

function copyFile(source, dest) {
  if (!fs.existsSync(source)) fail(`falta ${source}`);
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.copyFileSync(source, dest);
}

const covers = copyMatching(
  drawableDir,
  /^public_saga_.*\.webp$/,
  path.join(publicDir, "covers"),
);
const avatars = copyMatching(
  drawableDir,
  /^avatar_.*\.webp$/,
  path.join(publicDir, "avatars"),
);
copyFile(
  path.join(fontDir, "bebas_neue.ttf"),
  path.join(publicDir, "fonts", "bebas-neue.ttf"),
);
copyFile(
  path.join(drawableDir, "logo_nakama.png"),
  path.join(publicDir, "brand", "logo.png"),
);
copyFile(
  path.join(brandDir, "icon-192.png"),
  path.join(publicDir, "icons", "icon-192.png"),
);
copyFile(
  path.join(brandDir, "icon-512.png"),
  path.join(publicDir, "icons", "icon-512.png"),
);

console.log(
  `sync-assets: ${covers} portadas, ${avatars} avatares, fuente, logo e iconos copiados a web/public`,
);
