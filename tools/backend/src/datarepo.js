// Reads the quest catalogue from SkyblockUltimate-Data's signed releases (docs/data-repo.md):
// index.json signed with Ed25519, bundle.json.gz checked against the index's SHA-256 and size.
// The same checks the mod's DataRepoClient makes; the public keys are the ones in
// core/.../data-keys.txt, set as DATA_KEYS. The cron refreshes it; requests read the D1 copy.

const MAX_BUNDLE = 4 * 1024 * 1024;
const QUEST_FILE = /^datasets\/quests\/v1\/[^/]+\.json$/;
const MEMORY_TTL_MS = 60_000;

let memory = null; // {sequence, quests: Map, loaded}

const b64 = (s) => Uint8Array.from(atob(s.trim()), (c) => c.charCodeAt(0));
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, '0')).join('');

async function get(url) {
  const res = await fetch(url, { headers: { 'user-agent': 'skyblockultimate-backend' } });
  if (!res.ok) throw new Error(`${url}: ${res.status}`);
  return new Uint8Array(await res.arrayBuffer());
}

async function verifySignature(env, indexBytes, sigText) {
  const keys = String(env.DATA_KEYS ?? '')
    .split(/[\s,]+/)
    .filter(Boolean);
  const sig = b64(sigText);
  for (const k of keys) {
    const key = await crypto.subtle.importKey('spki', b64(k), { name: 'Ed25519' }, false, ['verify']);
    if (await crypto.subtle.verify({ name: 'Ed25519' }, key, sig, indexBytes)) return true;
  }
  return false;
}

async function gunzip(bytes) {
  const stream = new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'));
  const reader = stream.getReader();
  const parts = [];
  let size = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.length;
    if (size > MAX_BUNDLE) throw new Error('bundle too large');
    parts.push(value);
  }
  return new TextDecoder().decode(await new Blob(parts).arrayBuffer());
}

/** Only what the server needs to check a completion. */
function slim(q) {
  return { id: q.id, kind: q.kind, chain: q.chain, step: q.step, proof: q.proof, requires: q.requires ?? [], skipOn: q.skipOn ?? [] };
}

/**
 * Fetches the latest release if it is newer than the stored one and stores its quests.
 * Returns {sequence, quests, updated}. Throws when a newer release fails a check (the old copy stays).
 */
export async function refreshQuests(env) {
  const base = env.DATA_RELEASES;
  if (!base) return { sequence: null, quests: 0, updated: false };
  const stored = await env.DB.prepare("SELECT sequence FROM data_cache WHERE name = 'quests'").first('sequence');
  const indexBytes = await get(`${base}/latest/download/index.json`);
  const index = JSON.parse(new TextDecoder().decode(indexBytes));
  if (stored != null && index.sequence <= stored) return { sequence: stored, updated: false };
  const tag = `${base}/download/data-${index.sequence}`;
  const sigText = new TextDecoder().decode(await get(`${tag}/index.json.sig`));
  if (!(await verifySignature(env, indexBytes, sigText))) throw new Error('data index signature does not verify');
  const bundleBytes = await get(`${tag}/${index.bundle.name}`);
  if (bundleBytes.length !== index.bundle.size) throw new Error('bundle size mismatch');
  if (hex(await crypto.subtle.digest('SHA-256', bundleBytes)) !== index.bundle.sha256) throw new Error('bundle hash mismatch');
  const bundle = JSON.parse(await gunzip(bundleBytes));
  const quests = [];
  for (const [path, content] of Object.entries(bundle.files ?? {})) {
    if (!QUEST_FILE.test(path)) continue;
    const file = typeof content === 'string' ? JSON.parse(content) : content;
    for (const q of file.quests ?? []) quests.push(slim(q));
  }
  await env.DB.prepare(
    `INSERT INTO data_cache (name, sequence, body, fetched) VALUES ('quests', ?1, ?2, ?3)
     ON CONFLICT (name) DO UPDATE SET sequence = excluded.sequence, body = excluded.body, fetched = excluded.fetched`,
  )
    .bind(index.sequence, JSON.stringify(quests), Date.now())
    .run();
  memory = null;
  return { sequence: index.sequence, quests: quests.length, updated: true };
}

/** The current quest catalogue: {sequence, quests: Map<id, quest>}, or null before the first load. */
export async function questCatalogue(env) {
  if (memory && Date.now() - memory.loaded < MEMORY_TTL_MS) return memory;
  let row = await env.DB.prepare("SELECT sequence, body FROM data_cache WHERE name = 'quests'").first();
  if (!row) {
    // Fresh deployment: load once instead of waiting for the cron.
    try {
      await refreshQuests(env);
    } catch (e) {
      console.error('quest catalogue', e?.message ?? e);
    }
    row = await env.DB.prepare("SELECT sequence, body FROM data_cache WHERE name = 'quests'").first();
    if (!row) return null;
  }
  const list = JSON.parse(row.body);
  memory = { sequence: row.sequence, quests: new Map(list.map((q) => [q.id, q])), loaded: Date.now() };
  return memory;
}

/** For tests: forget the in-memory copy. */
export function forgetMemory() {
  memory = null;
}
