import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const source = path.resolve(__dirname, '../data/catalog.seed.json');
const destination = path.resolve(__dirname, '../android/app/src/main/assets/catalog.seed.json');

if (!fs.existsSync(source)) {
  console.error('No existe data/catalog.seed.json');
  process.exit(1);
}

fs.mkdirSync(path.dirname(destination), { recursive: true });
fs.copyFileSync(source, destination);
console.log(`Catálogo sincronizado: ${source} -> ${destination}`);
