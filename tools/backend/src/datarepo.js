// Reads the quest catalogue from SkyblockUltimate-Data's signed releases (docs/data-repo.md):
// index.json signed with Ed25519, bundle.json.gz checked against the index's SHA-256 and size.
// The same checks the mod's DataRepoClient makes; the public keys are the ones in
// core/.../data-keys.txt, set as DATA_KEYS. The cron refreshes it; requests read the D1 copy.

// The limits of core/.../DataLimits.java.
const MAX_INDEX = 16 * 1024;
const MAX_DOWNLOAD = 2 * 1024 * 1024;
const MAX_BUNDLE = 4 * 1024 * 1024;
const TIMEOUT_MS = 20_000;
const QUEST_FILE = /^datasets\/quests\/v1\/[^/]+\.json$/;
const MEMORY_TTL_MS = 60_000;
const QUEST_ID = /^[a-z0-9_.-]{1,128}$/;

let memory = null; // {sequence, quests: Map, loaded}
let nextFirstLoad = 0; // when a request may try the first download again

const b64 = (s) => Uint8Array.from(atob(s.trim()), (c) => c.charCodeAt(0));
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, '0')).join('');

/** Reads a stream up to `limit` bytes. The limit counts what arrives, not what a header promises. */
async function readLimited(stream, limit, what) {
  const reader = stream.getReader();
  const parts = [];
  let size = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.length;
    if (size > limit) {
      await reader.cancel().catch(() => {});
      throw new Error(`${what} too large`);
    }
    parts.push(value);
  }
  return new Uint8Array(await new Blob(parts).arrayBuffer());
}

/** The time limit covers the body too. */
async function get(url, limit) {
  const res = await fetch(url, { headers: { 'user-agent': 'skyblockultimate-backend' }, signal: AbortSignal.timeout(TIMEOUT_MS) });
  if (!res.ok) throw new Error(`${url}: ${res.status}`);
  return readLimited(res.body, limit, url);
}

/**
 * The index, with only well-formed values (as DataIndex.java). Its sequence is needed to find the signature, so it is
 * read before that is checked: nothing here may reach a URL unless it has exactly the expected shape.
 */
function parseIndex(bytes) {
  let index;
  try {
    index = JSON.parse(new TextDecoder().decode(bytes));
  } catch {
    throw new Error('data index does not parse');
  }
  const b = index?.bundle;
  const ok =
    index?.format === 1 &&
    Number.isSafeInteger(index.sequence) && index.sequence >= 1 &&
    typeof b?.name === 'string' && /^[a-z0-9.-]{1,64}$/.test(b.name) &&
    typeof b.sha256 === 'string' && /^[0-9a-f]{64}$/.test(b.sha256) &&
    Number.isSafeInteger(b.size) && b.size >= 1 && b.size <= MAX_DOWNLOAD;
  if (!ok) throw new Error('data index has invalid values');
  return { sequence: index.sequence, bundle: { name: b.name, sha256: b.sha256, size: b.size } };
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
  return new TextDecoder().decode(await readLimited(stream, MAX_BUNDLE, 'bundle'));
}

/** Only what the server needs to check a completion. One damaged quest fails the release, so the old copy stays. */
function slim(q) {
  const requires = q?.requires ?? [];
  if (typeof q?.id !== 'string' || !QUEST_ID.test(q.id) || !Array.isArray(requires) || !requires.every((r) => typeof r === 'string')) {
    throw new Error(`damaged quest in the bundle: ${String(q?.id).slice(0, 128)}`);
  }
  return { id: q.id, kind: q.kind, chain: q.chain, step: q.step, proof: q.proof, requires, skipOn: Array.isArray(q.skipOn) ? q.skipOn : [] };
}

/**
 * Fetches the latest release if it is newer than the stored one and stores its quests.
 * Returns {sequence, quests, updated}. Throws when a newer release fails a check (the old copy stays).
 */
export async function refreshQuests(env) {
  const base = env.DATA_RELEASES;
  if (!base) return { sequence: null, quests: 0, updated: false };
  const stored = await env.DB.prepare("SELECT sequence FROM data_cache WHERE name = 'quests'").first('sequence');
  const indexBytes = await get(`${base}/latest/download/index.json`, MAX_INDEX);
  const index = parseIndex(indexBytes);
  if (stored != null && index.sequence <= stored) return { sequence: stored, updated: false };
  const tag = `${base}/download/data-${index.sequence}`;
  const sigText = new TextDecoder().decode(await get(`${tag}/index.json.sig`, MAX_INDEX));
  if (!(await verifySignature(env, indexBytes, sigText))) throw new Error('data index signature does not verify');
  const bundleBytes = await get(`${tag}/${index.bundle.name}`, MAX_DOWNLOAD);
  if (bundleBytes.length !== index.bundle.size) throw new Error('bundle size mismatch');
  if (hex(await crypto.subtle.digest('SHA-256', bundleBytes)) !== index.bundle.sha256) throw new Error('bundle hash mismatch');
  const bundle = JSON.parse(await gunzip(bundleBytes));
  if (bundle?.format !== 1 || bundle.sequence !== index.sequence) throw new Error('bundle format or sequence differs from its index');
  const quests = [];
  for (const [path, content] of Object.entries(bundle.files ?? {})) {
    if (!QUEST_FILE.test(path)) continue;
    const file = typeof content === 'string' ? JSON.parse(content) : content;
    for (const q of file.quests ?? []) quests.push(slim(q));
  }
  // A catalogue never shrinks to nothing on purpose (BACKEND_ENABLED is the off switch): it would take every
  // player's level away until the next release.
  if (quests.length === 0) {
    const had = await env.DB.prepare("SELECT json_array_length(body) AS n FROM data_cache WHERE name = 'quests'").first('n');
    if (had) throw new Error('the release has no quests; keeping the last ones');
  }
  // Two isolates can refresh at once: the newer release wins, whichever is stored last.
  const { meta } = await env.DB.prepare(
    `INSERT INTO data_cache (name, sequence, body, fetched) VALUES ('quests', ?1, ?2, ?3)
     ON CONFLICT (name) DO UPDATE SET sequence = excluded.sequence, body = excluded.body, fetched = excluded.fetched
     WHERE excluded.sequence > data_cache.sequence`,
  )
    .bind(index.sequence, JSON.stringify(quests), Date.now())
    .run();
  memory = null;
  return { sequence: index.sequence, quests: quests.length, updated: meta.changes > 0 };
}

/** The current quest catalogue: {sequence, quests: Map<id, quest>}, or null before the first load. */
export async function questCatalogue(env) {
  if (memory && Date.now() - memory.loaded < MEMORY_TTL_MS) return memory;
  let row = await env.DB.prepare("SELECT sequence, body FROM data_cache WHERE name = 'quests'").first();
  if (!row) {
    // Fresh deployment: load once instead of waiting for the cron. One request a minute tries, or every request
    // would ask GitHub while it fails. The others do not wait for it: a Worker must not wait for the network
    // answer of another request, which ends when that request does.
    if (Date.now() < nextFirstLoad) return null;
    nextFirstLoad = Date.now() + MEMORY_TTL_MS;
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
  nextFirstLoad = 0;
}
