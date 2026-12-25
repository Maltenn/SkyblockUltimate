import { beforeEach, describe, expect, it } from 'vitest';
import { housekeeping } from '../src/app.js';
import { forgetMemory, refreshQuests } from '../src/datarepo.js';
import { call, env, player, setHost, signIn } from './helpers.js';

const PROFILE = 'aaaabbbbccccddddeeeeffff00001111';

const QUESTS = [
  { id: 'start.hub', kind: 'quest', chain: 'start', step: 1, proof: 'live', goal: { type: 'visit_area', target: 'hub' } },
  { id: 'start.farming_5', kind: 'quest', chain: 'start', step: 2, proof: 'state', goal: { type: 'skill_level', target: 'farming', amount: 5 } },
  { id: 'start.wheat_3', kind: 'quest', chain: 'start', step: 3, proof: 'state', goal: { type: 'collection_tier', target: 'WHEAT', amount: 3 } },
  { id: 'start.tick', kind: 'quest', chain: 'side', step: 1, proof: 'self', goal: { type: 'manual' } },
  { id: 'ach.souls_50', kind: 'achievement', chain: 'achievements', step: 1, proof: 'state', goal: { type: 'fairy_souls', amount: 50 } },
  { id: 'ach.needs_hub', kind: 'achievement', chain: 'achievements', step: 2, proof: 'live', requires: ['start.hub'], goal: { type: 'manual' } },
];

const enc = new TextEncoder();
const b64 = (bytes) => btoa(String.fromCharCode(...new Uint8Array(bytes)));
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, '0')).join('');

async function gzip(text) {
  const stream = new Blob([enc.encode(text)]).stream().pipeThrough(new CompressionStream('gzip'));
  return new Uint8Array(await new Response(stream).arrayBuffer());
}

/** Publishes a signed release like SkyblockUltimate-Data's publish workflow does. */
async function publish(sequence, quests, { badSignature = false, badHash = false } = {}) {
  const bundleBytes = await gzip(
    JSON.stringify({ format: 1, sequence, files: { 'datasets/quests/v1/quests.json': { schema: 1, chains: [], quests } } }),
  );
  const index = {
    format: 1,
    sequence,
    bundle: {
      name: 'bundle.json.gz',
      sha256: badHash ? '0'.repeat(64) : hex(await crypto.subtle.digest('SHA-256', bundleBytes)),
      size: bundleBytes.length,
    },
  };
  const indexBytes = enc.encode(JSON.stringify(index, null, 2));
  const key = await crypto.subtle.importKey(
    'pkcs8',
    Uint8Array.from(atob(env.TEST_DATA_PRIVATE_KEY), (c) => c.charCodeAt(0)),
    { name: 'Ed25519' },
    false,
    ['sign'],
  );
  const sig = await crypto.subtle.sign({ name: 'Ed25519' }, key, badSignature ? enc.encode('other') : indexBytes);
  const files = {
    '/releases/latest/download/index.json': indexBytes,
    [`/releases/download/data-${sequence}/index.json.sig`]: enc.encode(`${b64(sig)}\n`),
    [`/releases/download/data-${sequence}/bundle.json.gz`]: bundleBytes,
  };
  setHost('https://data.test', async (req) => {
    const body = files[new URL(req.url).pathname];
    return body ? new Response(body) : new Response('not found', { status: 404 });
  });
}

let sequence = 100;

async function freshCatalogue(quests = QUESTS) {
  sequence++;
  await publish(sequence, quests);
  const r = await refreshQuests(env);
  forgetMemory();
  return r;
}

async function signedInWithProfile() {
  const token = await signIn(player());
  await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
  return token;
}

const done = (token, questId, via) => call('PUT', `/v1/profiles/${PROFILE}/quests/${questId}`, { token, body: { via } });

describe('quest catalogue from the data repository', () => {
  beforeEach(async () => {
    await freshCatalogue();
  });

  it('loads the quests of a signed release once', async () => {
    const again = await refreshQuests(env);
    expect(again.updated).toBe(false);
    const r = await freshCatalogue();
    expect(r).toMatchObject({ updated: true, quests: QUESTS.length });
  });

  it('keeps the old catalogue when a release fails its checks', async () => {
    await publish(sequence + 1, [], { badSignature: true });
    await expect(refreshQuests(env)).rejects.toThrow(/signature/);
    await publish(sequence + 1, [], { badHash: true });
    await expect(refreshQuests(env)).rejects.toThrow(/hash/);
    // The cron swallows the failure and the stored copy stays.
    await housekeeping(env);
    forgetMemory();
    const token = await signedInWithProfile();
    expect((await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body.catalogue).toBe(sequence);
  });
});

describe('quest progress', () => {
  beforeEach(async () => {
    await freshCatalogue();
  });

  it('records provable quests per profile with flat XP', async () => {
    const token = await signedInWithProfile();
    expect((await done(token, 'start.hub', 'live')).status).toBe(201);
    expect((await done(token, 'start.farming_5', 'sync')).status).toBe(201);
    // Again: no change, no error.
    expect((await done(token, 'start.hub', 'live')).status).toBe(200);
    const p = (await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body;
    expect(p).toMatchObject({ quests: 2, achievements: 0, xp: 200, level: 0, xpIntoLevel: 200, xpPerLevel: 1000 });
    expect(p.done.map((d) => d.questId)).toEqual(['start.hub', 'start.farming_5']);
  });

  it('keeps profiles apart', async () => {
    const token = await signedInWithProfile();
    const other = '99998888777766665555444433332222';
    await call('PUT', `/v1/profiles/${other}`, { token, body: {} });
    await done(token, 'start.hub', 'live');
    expect((await call('GET', `/v1/profiles/${other}/progress`, { token })).body.quests).toBe(0);
  });

  it('never stores quests the mod cannot prove', async () => {
    const token = await signedInWithProfile();
    expect((await done(token, 'start.tick', 'live')).body.error).toBe('not_provable');
  });

  it('accepts sync only for quests the game state shows', async () => {
    const token = await signedInWithProfile();
    expect((await done(token, 'start.hub', 'sync')).body.error).toBe('live_only');
    expect((await done(token, 'start.hub', 'maybe')).status).toBe(400);
  });

  it('needs prerequisites: the requires list and the step before in the chain', async () => {
    const token = await signedInWithProfile();
    const r = await done(token, 'start.wheat_3', 'sync');
    expect(r.status).toBe(409);
    expect(r.body.missing).toEqual(['start.farming_5']);
    expect((await done(token, 'ach.needs_hub', 'live')).body.missing).toEqual(['start.hub', 'ach.souls_50']);
  });

  it('is not blocked by a step that can never be stored', async () => {
    const step = (n, extra) => ({ id: `mix.s${n}`, kind: 'quest', chain: 'mix', step: n, proof: 'state', goal: {}, ...extra });
    await freshCatalogue([step(1), step(2, { proof: 'self' }), step(3), step(4, { skipOn: ['ironman'] }), step(5)]);
    const token = await signIn(player());
    const mode = (gameMode) => call('PUT', `/v1/profiles/${PROFILE}`, { token, body: { gameMode } });
    await mode('normal');
    // Step 2 is ticked by the player, so step 3 needs what step 2 needs.
    expect((await done(token, 'mix.s3', 'sync')).body.missing).toEqual(['mix.s1']);
    await done(token, 'mix.s1', 'sync');
    expect((await done(token, 'mix.s3', 'sync')).status).toBe(201);
    expect((await done(token, 'mix.s5', 'sync')).body.missing).toEqual(['mix.s4']);
    await mode('ironman');
    expect((await done(token, 'mix.s5', 'sync')).status).toBe(201);
  });

  it('takes the same completion sent twice at once', async () => {
    const token = await signedInWithProfile();
    const both = await Promise.all([done(token, 'start.hub', 'live'), done(token, 'start.hub', 'live')]);
    expect(both.every((r) => r.status < 300)).toBe(true);
    expect((await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body.quests).toBe(1);
  });

  it('records achievements without XP until #93 decides', async () => {
    const token = await signedInWithProfile();
    await done(token, 'ach.souls_50', 'sync');
    const p = (await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body;
    expect(p).toMatchObject({ quests: 0, achievements: 1, xp: 0 });
  });

  it('refuses unknown quests and unregistered profiles', async () => {
    const token = await signIn(player());
    expect((await done(token, 'start.hub', 'live')).body.error).toBe('no_profile');
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
    expect((await done(token, 'start.nope', 'live')).status).toBe(404);
  });

  it('counts levels from flat XP', async () => {
    const many = Array.from({ length: 12 }, (_, i) => ({ id: `big.q${i}`, kind: 'quest', chain: `c${i}`, step: 1, proof: 'state', goal: {} }));
    await freshCatalogue(many);
    const token = await signedInWithProfile();
    for (const q of many) await done(token, q.id, 'sync');
    expect((await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body).toMatchObject({ xp: 1200, level: 1, xpIntoLevel: 200 });
  });

  it('caps live completions per hour', async () => {
    const many = Array.from({ length: 61 }, (_, i) => ({ id: `live.q${i}`, kind: 'quest', chain: `l${i}`, step: 1, proof: 'live', goal: {} }));
    await freshCatalogue(many);
    const token = await signedInWithProfile();
    for (let i = 0; i < 60; i++) expect((await done(token, many[i].id, 'live')).status).toBe(201);
    expect((await done(token, many[60].id, 'live')).status).toBe(429);
  });

  it('is part of the privacy export, and goes with the profile or account', async () => {
    const token = await signedInWithProfile();
    await done(token, 'start.hub', 'live');
    expect((await call('GET', '/v1/privacy/export', { token })).body.quests).toHaveLength(1);
    await call('DELETE', `/v1/profiles/${PROFILE}`, { token });
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
    expect((await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body.quests).toBe(0);
  });
});
