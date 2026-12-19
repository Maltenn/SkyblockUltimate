/* Round 8 mock tools (Node, Playwright with the installed Edge).
     node r8-tools.mjs shots  <out dir> [sources dir] [bank.png]   PNGs at 1920 x 1080
     node r8-tools.mjs export <out dir> [sources dir] [bank.png]   one standalone file per page
   The export embeds Hypixel's coin and the bank head for private review: never commit its output. */
import { createRequire } from 'node:module';
import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path'; import { fileURLToPath } from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url)), [mode, out, sources = path.join(here, '../../../../sources'), bank = path.join(sources, 'hypixel-items/heads/personal_bank.png')] = process.argv.slice(2);
const coin = path.join(sources, 'hypixel-pack/assets/hypixel_skyblock/textures/item/uncategorized/100_coin.png');
const mime = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.ttf': 'font/ttf' };
const data = f => `data:${mime[path.extname(f)]};base64,${fs.readFileSync(f).toString('base64')}`;
const art = f => fs.existsSync(f) ? data(f) : ""; // missing: the page draws our stand-in
export const pages = ['r8-pause', 'r8-level', 'r8-fonts', 'r8-motion', 'style-builder'];
export const shots = [['r8-pause.html?clean', 'pause-overhaul'], ['r8-pause.html?clean&look=lite', 'pause-lite'], ['r8-level.html', 'level-overhaul'], ['r8-level.html?look=lite', 'level-lite'],
  ['r8-fonts.html', 'fonts-a'], ['r8-fonts.html?compare', 'fonts-compare'], ['r8-motion.html', 'motion'], ['r8-logo.html', 'logo']];
export function serve() { return new Promise(ok => { const s = http.createServer((rq, rs) => { const u = decodeURIComponent(rq.url.split('?')[0]);
  const f = u.includes('personal_bank.png') ? bank : u.startsWith('/sources/') ? path.join(sources, u.slice(9)) : path.join(here, '../../../..', u);
  fs.readFile(f, (e, d) => { rs.writeHead(e ? 404 : 200, { 'content-type': mime[path.extname(f)] || 'application/octet-stream' }); rs.end(d); }); }).listen(0, () => ok(s)); }); }
export async function browser() { const r = createRequire(process.env.PLAYWRIGHT ? path.join(process.env.PLAYWRIGHT, 'x.js') : import.meta.url); return r('playwright').chromium.launch({ channel: 'msedge' }); }
if (mode === 'export') { fs.mkdirSync(out, { recursive: true });
  for (const p of pages) { let h = fs.readFileSync(path.join(here, `${p}.html`), 'utf8');
    const css = t => t.replace(/url\((fonts\/[^)]+)\)/g, (_, f) => `url(${data(path.join(here, f))})`);
    h = h.replace(/<link rel="stylesheet" href="([^"]+)">/g, (_, f) => `<style>${css(fs.readFileSync(path.join(here, f), 'utf8'))}</style>`).replace(/<style>[\s\S]*?<\/style>/g, css);
    h = h.replace(/<script src="([^"]+)"><\/script>/g, (_, f) => `<script>${fs.readFileSync(path.join(here, f), 'utf8')}</script>`);
    h = h.replace('<body>', () => `<body><script>window.R8_ASSETS=${JSON.stringify({ coin: art(coin), bank: art(bank) })}</script>`);
    fs.writeFileSync(path.join(out, p.replace('r8-', '') + '.html'), h); console.log(p, (h.length / 1024 | 0) + ' KB'); } }
if (mode === 'shots') { fs.mkdirSync(out, { recursive: true }); const s = await serve(), b = await browser(), pg = await b.newPage({ viewport: { width: 1920, height: 1080 } });
  pg.on('console', m => m.type() === 'error' && console.log('console:', m.text())); pg.on('pageerror', e => console.log('page error:', e.stack));
  const only = process.env.ONLY; for (const [u, n] of shots) { if (only && !n.includes(only)) continue; await pg.goto(`http://localhost:${s.address().port}/docs/design/overhaul/mocks/${u}`); await pg.waitForSelector('body[data-ready]', { timeout: 9000 }).catch(() => console.log('not ready', n)); await pg.waitForTimeout(1100); await pg.screenshot({ path: path.join(out, `r8-${n}.png`) }); console.log(n); }
  await b.close(); s.close(); }
