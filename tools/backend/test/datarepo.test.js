// The quest catalogue's download: nothing unsigned, oversized, older or empty may replace a good copy.
import { beforeEach, describe, expect, it } from 'vitest';
import { forgetMemory, questCatalogue, refreshQuests } from '../src/datarepo.js';
import { env, outbound, setHost } from './helpers.js';

const enc = new TextEncoder();
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, '0')).join('');
const QUEST = { id: 'a.one', kind: 'quest', chain: 'a', step: 1, proof: 'live' };

async function gzip(text) {
  const stream = new Blob([enc.encode(text)]).stream().pipeThrough(new CompressionStream('gzip'));
  return new Uint8Array(await new Response(stream).arrayBuffer());
}

async function sign(bytes) {
  const raw = Uint8Array.from(atob(env.TEST_DATA_PRIVATE_KEY), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey('pkcs8', raw, { name: 'Ed25519' }, false, ['sign']);
  return btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.sign({ name: 'Ed25519' }, key, bytes))));
}

/** Serves a correctly signed release; `change` edits the index before signing, `answer` can replace any response. */
async function publish(sequence, quests, { change = () => {}, bundle = {}, answer = () => null } = {}) {
  const packed = await gzip(
    JSON.stringify({ format: 1, sequence, files: { 'datasets/quests/v1/quests.json': { schema: 1, quests } }, ...bundle }),
  );
  const index = {
    format: 1,
    sequence,
    bundle: { name: 'bundle.json.gz', sha256: hex(await crypto.subtle.digest('SHA-256', packed)), size: packed.length },
  };
  change(index);
  const indexBytes = enc.encode(JSON.stringify(index));
  const signature = await sign(indexBytes);
  setHost('https://data.test', async (req) => {
    const { pathname } = new URL(req.url);
    const own = await answer(pathname);
    if (own) return own;
    if (pathname.endsWith('/index.json')) return new Response(indexBytes);
    if (pathname.endsWith('/index.json.sig')) return new Response(signature);
    if (pathname.endsWith('/bundle.json.gz')) return new Response(packed);
    return new Response('not found', { status: 404 });
  });
}

let sequence = 1000;
const stored = () => env.DB.prepare("SELECT sequence, body FROM data_cache WHERE name = 'quests'").first();

describe('quest catalogue download', () => {
  beforeEach(async () => {
    await env.DB.prepare("DELETE FROM data_cache WHERE name = 'quests'").run();
    forgetMemory();
    sequence += 10;
    await publish(sequence, [QUEST]);
    await refreshQuests(env);
    outbound.length = 0;
  });

  it('uses no address from an index that is not well formed', async () => {
    for (const change of [
      (i) => (i.bundle.name = '../../../other/releases/download/x/bundle.json.gz'),
      (i) => (i.sequence = `${sequence + 1}/../../x`),
      (i) => (i.sequence = sequence + 1.5),
      (i) => (i.format = 2),
      (i) => (i.bundle.size = 50 * 1024 * 1024),
      (i) => delete i.bundle,
    ]) {
      outbound.length = 0;
      await publish(sequence + 1, [QUEST], { change });
      await expect(refreshQuests(env)).rejects.toThrow(/index/);
      expect(outbound).toHaveLength(1);
    }
    expect((await stored()).sequence).toBe(sequence);
  });

  it('stops reading an answer that is too large', async () => {
    let sent = 0;
    const endless = () =>
      new Response(
        new ReadableStream({
          pull(c) {
            sent += 65536;
            if (sent > 20 * 1024 * 1024) c.close();
            else c.enqueue(new Uint8Array(65536));
          },
        }),
      );
    await publish(sequence + 1, [QUEST], { answer: (path) => (path.endsWith('/index.json') ? endless() : null) });
    await expect(refreshQuests(env)).rejects.toThrow(/too large/);
    expect(sent).toBeLessThan(1024 * 1024);
  });

  it('gives every download a time limit', async () => {
    await publish(sequence + 1, [QUEST]);
    const real = AbortSignal.timeout;
    const asked = [];
    AbortSignal.timeout = (ms) => (asked.push(ms), real.call(AbortSignal, ms));
    try {
      await refreshQuests(env);
    } finally {
      AbortSignal.timeout = real;
    }
    expect(asked).toHaveLength(3);
    expect(Math.max(...asked)).toBeLessThanOrEqual(30_000);
  });

  it('refuses a bundle made for another release', async () => {
    await publish(sequence + 1, [QUEST], { bundle: { sequence: sequence - 5 } });
    await expect(refreshQuests(env)).rejects.toThrow(/sequence/);
  });

  it('keeps the quests when a release has none or damaged ones', async () => {
    await publish(sequence + 1, []);
    await expect(refreshQuests(env)).rejects.toThrow(/no quests/);
    await publish(sequence + 1, [QUEST, { kind: 'quest' }]);
    await expect(refreshQuests(env)).rejects.toThrow(/quest/);
    await publish(sequence + 1, [{ ...QUEST, requires: 'a.two' }]);
    await expect(refreshQuests(env)).rejects.toThrow(/quest/);
    expect(await stored()).toMatchObject({ sequence });
  });

  it('never puts an older release over a newer one that another refresh stored meanwhile', async () => {
    await publish(sequence + 1, [QUEST], {
      answer: (path) => {
        if (!path.endsWith('/bundle.json.gz')) return null;
        return env.DB.prepare("UPDATE data_cache SET sequence = ?1 WHERE name = 'quests'")
          .bind(sequence + 5)
          .run()
          .then(() => null);
      },
    });
    expect(await refreshQuests(env)).toMatchObject({ updated: false });
    expect((await stored()).sequence).toBe(sequence + 5);
  });

  it('asks once for many requests at the same time, and rests after a failure', async () => {
    await env.DB.prepare("DELETE FROM data_cache WHERE name = 'quests'").run();
    forgetMemory();
    await publish(sequence + 1, [QUEST], { answer: (path) => (path.endsWith('.sig') ? new Response('no', { status: 500 }) : null) });
    const all = await Promise.all(Array.from({ length: 5 }, () => questCatalogue(env)));
    expect(all).toEqual([null, null, null, null, null]);
    const asked = outbound.length;
    expect(asked).toBe(2);
    expect(await questCatalogue(env)).toBe(null);
    expect(outbound).toHaveLength(asked);
  });
});
