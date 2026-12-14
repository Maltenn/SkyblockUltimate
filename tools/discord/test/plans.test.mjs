import { test } from 'node:test';
import assert from 'node:assert/strict';
import { syncPlans } from '../src/plans.js';

function fakeDiscord() {
  const calls = [];
  let next = 1000;
  const fn = async (url, init) => {
    calls.push({ method: init.method, url, body: JSON.parse(init.body) });
    if (init.method === 'POST' && url.includes('wait=true')) {
      const id = String(next++);
      return new Response(JSON.stringify({ id, channel_id: id }), { status: 200 });
    }
    return new Response('{}', { status: 200 });
  };
  return { fn, calls };
}

const plans = [
  { id: 'arch', title: 'Architecture', file: 'docs/architecture.md', summary: 'Rules.' },
  { id: 'game', title: 'Game map', file: 'docs/game/README.md', watch: ['docs/game/'], summary: 'Areas.', links: [{ label: 'Extra', url: 'https://x' }] },
  { id: 'money', title: 'Monetization', file: 'docs/monetization.md', summary: 'Later.' },
];
const exists = (f) => f !== 'docs/monetization.md';
const base = { plans, exists, webhook: 'https://discord.com/api/webhooks/1/abc', repo: 'o/r', sha: 'abcdef1234', date: '2026-12-14', log: () => {} };

test('creates one thread per existing plan and skips missing files', async () => {
  const d = fakeDiscord();
  const threads = await syncPlans({ ...base, threads: {}, changed: [], fetchImpl: d.fn });
  assert.deepEqual(Object.keys(threads), ['arch', 'game']);
  const posts = d.calls.filter((c) => c.method === 'POST');
  assert.equal(posts.length, 2);
  assert.equal(posts[0].body.thread_name, 'Architecture');
  assert.match(posts[1].body.embeds[0].description, /\[Extra\]\(https:\/\/x\)/);
});

test('a changed file refreshes its thread and posts an update; others stay quiet', async () => {
  const d = fakeDiscord();
  const threads = { arch: '11', game: '22' };
  await syncPlans({ ...base, threads, changed: ['docs/game/mining.md'], message: 'Add mining notes\n\nbody', fetchImpl: d.fn });
  assert.equal(d.calls.length, 2);
  assert.equal(d.calls[0].method, 'PATCH');
  assert.match(d.calls[0].url, /messages\/22\?thread_id=22$/);
  assert.match(d.calls[1].url, /\?thread_id=22$/);
  assert.match(d.calls[1].body.content, /Updated\*\*: Add mining notes \(\[changes\]\(https:\/\/github.com\/o\/r\/commit\/abcdef1234\)\)/);
});

test('a plan file landing later gets its thread then', async () => {
  const d = fakeDiscord();
  const threads = await syncPlans({ ...base, exists: () => true, threads: { arch: '11', game: '22' }, changed: ['docs/monetization.md'], fetchImpl: d.fn });
  assert.ok(threads.money);
  assert.equal(d.calls.length, 1);
});
