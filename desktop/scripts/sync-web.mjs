import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const srcDir = path.resolve(__dirname, '..', '..', 'web', 'dist');
const destDir = path.resolve(__dirname, '..', 'web-dist');

if (!fs.existsSync(srcDir)) {
  console.error(`Missing web build at ${srcDir}. Run "npm run build" in ../web first.`);
  process.exit(1);
}

fs.rmSync(destDir, { recursive: true, force: true });
fs.cpSync(srcDir, destDir, { recursive: true });
console.log(`Synced web bundle from ${srcDir} to ${destDir}`);
