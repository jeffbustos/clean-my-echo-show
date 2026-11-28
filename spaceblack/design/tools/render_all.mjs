// render_all.mjs — render every Space Black screen in src/screens.html to an exact 960 x 480 PNG (Linux/macOS counterpart of render.ps1).
// Usage: node tools/render_all.mjs [outDir=previews/screens] [id ...]
// Needs Playwright with Chromium. Fonts and textures load from local files.
import { createRequire } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';
import path from 'node:path';
import fs from 'node:fs';

const { chromium } = createRequire(import.meta.url)('playwright'); // resolves a local or NODE_PATH install
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const out = path.resolve(root, process.argv[2] || 'previews/screens');
const only = process.argv.slice(3);
fs.mkdirSync(out, { recursive: true });
const page0 = pathToFileURL(path.join(root, 'src/screens.html')).href;

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 960, height: 480 }, deviceScaleFactor: 1 });
await page.goto(page0);
const ids = only.length ? only : await page.evaluate(() => Object.keys(window.SB_SCREENS));
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
for (const id of ids) {
  await page.goto(page0 + '?s=' + id);
  await page.evaluate(() => document.fonts.ready);
  // clipping check: any text element whose content overflows its box
  const clipped = await page.evaluate(() => [...document.querySelectorAll('.layer *')]
    .filter((e) => e.children.length === 0 && e.textContent.trim() && (e.scrollWidth > e.clientWidth + 1) && getComputedStyle(e).overflow !== 'visible')
    .map((e) => e.textContent.trim().slice(0, 30)));
  const file = path.join(out, id + '.png');
  await page.screenshot({ path: file });
  console.log(id.padEnd(20), fs.statSync(file).size, 'B', clipped.length ? ' CLIPPED: ' + clipped.join(' | ') : '');
}
await browser.close();
if (errors.length) { console.error('page errors:', errors); process.exit(1); }
