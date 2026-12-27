import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..', '..');
const targetDir = path.resolve(__dirname, '..', 'public', 'assets');

const assetMap = [
  ['app/src/main/res/drawable-nodpi/board_hard_gold.jpg', 'board_hard_gold.jpg'],
  ['app/src/main/res/drawable-nodpi/board_hard_silver.jpg', 'board_hard_silver.jpg'],
  ['app/src/main/res/drawable-nodpi/medium_board_wood.jpg', 'medium_board_wood.jpg']
];

fs.mkdirSync(targetDir, { recursive: true });

for (const [srcRel, destName] of assetMap) {
  const srcPath = path.join(rootDir, srcRel);
  const destPath = path.join(targetDir, destName);
  if (fs.existsSync(srcPath)) {
    fs.copyFileSync(srcPath, destPath);
  }
}
