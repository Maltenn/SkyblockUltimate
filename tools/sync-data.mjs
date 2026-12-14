// Refreshes data/, the copy of SkyblockUltimate-Data that is built into the mod jar as its
// offline fallback. Downloads the latest release, checks its Ed25519 signature against the keys
// in core/src/main/resources/skyblockultimate/data-keys.txt and the bundle's SHA-256, then
// rewrites data/datasets/ and data/sequence.txt. Run before a mod release, then commit data/.
//
//   node tools/sync-data.mjs
//
// While the data repository is private this uses the GitHub CLI (`gh`, signed in); once it is
// public it falls back to plain HTTPS.
import { execFileSync } from 'node:child_process';
import { createHash, createPublicKey, verify } from 'node:crypto';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { gunzipSync } from 'node:zlib';

const REPO = 'Maltenn/SkyblockUltimate-Data';
const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const FILES = ['index.json', 'index.json.sig', 'bundle.json.gz'];

async function download() {
  const dir = mkdtempSync(join(tmpdir(), 'sbu-data-'));
  try {
    execFileSync('gh', ['release', 'download', '--repo', REPO, '--dir', dir, ...FILES.flatMap((f) => ['--pattern', f])],
      { stdio: ['ignore', 'ignore', 'pipe'] });
    return Object.fromEntries(FILES.map((f) => [f, readFileSync(join(dir, f))]));
  } catch (e) {
    console.warn(`gh release download failed (${String(e.stderr || e.message).trim()}); trying HTTPS.`);
    const out = {};
    for (const f of FILES) {
      const res = await fetch(`https://github.com/${REPO}/releases/latest/download/${f}`);
      if (!res.ok) throw new Error(`HTTP ${res.status} for ${f}`);
      out[f] = Buffer.from(await res.arrayBuffer());
    }
    return out;
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

const files = await download();
const keys = readFileSync(join(root, 'core/src/main/resources/skyblockultimate/data-keys.txt'), 'utf8')
  .split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('#'))
  .map((k) => createPublicKey({ key: Buffer.from(k, 'base64'), format: 'der', type: 'spki' }));
const signature = Buffer.from(files['index.json.sig'].toString('ascii').trim(), 'base64');
if (!keys.some((k) => verify(null, files['index.json'], k, signature))) {
  throw new Error('index.json is not signed by any key in data-keys.txt');
}
const index = JSON.parse(files['index.json'].toString('utf8'));
const bundle = files['bundle.json.gz'];
if (createHash('sha256').update(bundle).digest('hex') !== index.bundle.sha256) {
  throw new Error('bundle does not match the signed index');
}
const packed = JSON.parse(gunzipSync(bundle).toString('utf8'));
if (packed.sequence !== index.sequence) throw new Error('bundle sequence differs from the index');

const out = join(root, 'data');
rmSync(join(out, 'datasets'), { recursive: true, force: true });
for (const [path, content] of Object.entries(packed.files)) {
  if (!/^datasets\/[a-z]+\/v[1-9][0-9]*\/[A-Za-z0-9_.-]+\.json$/.test(path)) throw new Error(`unexpected path ${path}`);
  mkdirSync(dirname(join(out, path)), { recursive: true });
  writeFileSync(join(out, path), JSON.stringify(content, null, 2) + '\n');
}
writeFileSync(join(out, 'sequence.txt'), `${index.sequence}\n`);
console.log(`data/ now holds release data-${index.sequence} (commit ${index.commit}), ${Object.keys(packed.files).length} files.`);
