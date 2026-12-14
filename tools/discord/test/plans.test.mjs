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

test('a guide (full: true) carries the whole doc, Discord-friendly, within the message limit', async () => {
  const { starter, toDiscord } = await import('../src/plans.js');
  const md = '# Title\n\nSee [the other guide](other.md) and [rules](../../CLAUDE.md).\n\n| A | B | C |\n| --- | --- | --- |\n| x | y | z |\n\n```\n| not | a table |\n```\n';
  const text = toDiscord(md, { repo: 'o/r', file: 'docs/guides/a.md' });
  assert.ok(!text.startsWith('# Title'));
  assert.match(text, /\(https:\/\/github\.com\/o\/r\/blob\/main\/docs\/guides\/other\.md\)/);
  assert.match(text, /\(https:\/\/github\.com\/o\/r\/blob\/main\/CLAUDE\.md\)/);
  assert.match(text, /- \*\*x\*\*: y · z/);
  assert.match(text, /\| not \| a table \|/);
  const plan = { id: 'g', title: 'Guide', file: 'docs/guides/a.md', summary: 'S', full: true };
  const long = Array.from({ length: 60 }, (_, i) => `Paragraph ${i} ${'word '.repeat(30)}`).join('\n\n');
  const msg = starter(plan, { repo: 'o/r', sha: 'abcdef1234', date: '2026-12-14' }, long);
  const total = msg.embeds.reduce((n, e) => n + (e.title?.length ?? 0) + (e.description?.length ?? 0) + (e.footer?.text.length ?? 0), 0);
  assert.ok(total <= 6000, `total ${total}`);
  assert.ok(msg.embeds.every((e) => e.description.length <= 4096));
  assert.match(msg.embeds.at(-1).description, /Continued on GitHub/);
});

test('wrapped doc lines are joined for Discord, lists and code stay', async () => {
  const { toDiscord } = await import('../src/plans.js');
  const md = 'One line\nwrapped here.\n\n1. Item\n   continues.\n2. Next\n- bullet\n\n```\na\nb\n```\n## Head\nText';
  assert.equal(toDiscord(md, { repo: 'o/r', file: 'x.md' }), 'One line wrapped here.\n\n1. Item continues.\n2. Next\n- bullet\n\n```\na\nb\n```\n## Head\nText');
});
