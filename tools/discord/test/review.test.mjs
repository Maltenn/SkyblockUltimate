import { test } from 'node:test';
import assert from 'node:assert/strict';
import { renderReview, filterIssues, handleReview } from '../src/review.js';
import { github } from '../src/github.js';
import { runCommand } from '../src/worker.js';
import { renderBoard } from '../src/board.js';

const issue = (number, labels, extra = {}) => ({
  number, title: `Issue ${number}`, html_url: `https://github.com/x/y/issues/${number}`,
  body: 'Some text\n\n_Added from Discord by Marc._', labels: labels.map((name) => ({ name })), assignees: [], ...extra,
});

// A tiny GitHub with real state, so a change shows up in the next list.
function fakeGitHub(issues) {
  const store = new Map(issues.map((i) => [i.number, structuredClone(i)]));
  const calls = [];
  const fn = async (url, init = {}) => {
    const m = init.method ?? 'GET';
    const body = init.body ? JSON.parse(init.body) : undefined;
    calls.push({ m, url, body });
    const ok = (d) => new Response(JSON.stringify(d), { status: 200 });
    let r;
    if (url.includes('/issues?state=open')) return ok([...store.values()].filter((i) => i.state !== 'closed'));
    if ((r = url.match(/\/issues\/(\d+)\/comments$/))) return ok({});
    if ((r = url.match(/\/issues\/(\d+)$/))) {
      const i = store.get(Number(r[1]));
      if (m === 'PATCH') {
        if (body.labels) i.labels = body.labels.map((name) => ({ name }));
        if (body.state) i.state = body.state;
      }
      return ok(i);
    }
    if (m === 'POST' && url.endsWith('/issues')) return ok(issue(99, body.labels, { title: body.title }));
    return new Response('nope', { status: 404 });
  };
  return { fn, store, calls, gh: github('t', 'x/y', fn) };
}

const user = { id: '42', name: 'Marc' };
const press = (custom_id, values) => ({ data: { custom_id, values } });
const buttons = (card) => card.components.slice(1).flatMap((r) => r.components);
const button = (card, label) => buttons(card).find((b) => b.label === label);

test('sorts by stage then priority and filters', () => {
  const open = [issue(1, ['idea']), issue(2, ['todo', 'priority: low']), issue(3, ['todo', 'priority: high']), issue(4, ['doing'])];
  assert.deepEqual(filterIssues(open, 'all').map((i) => i.number), [4, 3, 2, 1]);
  assert.deepEqual(filterIssues(open, 'todo').map((i) => i.number), [3, 2]);
  assert.deepEqual(filterIssues(open, 'unrated').map((i) => i.number), [1, 4]);
});

test('renders a card with the right buttons', () => {
  const card = renderReview([issue(1, ['idea']), issue(2, ['todo'])], 'all', 1);
  assert.equal(card.embeds[0].title, '#1 Issue 1'); // to-do sorts before idea
  assert.equal(card.embeds[0].description, 'Some text');
  assert.equal(button(card, 'Make to-do').disabled, false);
  assert.equal(button(card, 'Next').disabled, true);
  assert.equal(button(card, 'Clear').disabled, true);
  assert.ok(card.components.length <= 5);
  assert.ok(card.components.every((row) => row.components.length <= 5));
  for (const b of buttons(card)) assert.ok(b.custom_id.length <= 100);
});

test('empty list shows only the list picker', () => {
  const card = renderReview([], 'idea', 0);
  assert.match(card.content, /Nothing in \*\*Ideas\*\*/);
  assert.equal(card.components.length, 1);
});

test('setting priority keeps the same card and highlights it', async () => {
  const f = fakeGitHub([issue(1, ['todo']), issue(2, ['todo', 'priority: medium'])]);
  const card = await handleReview(press('rv|p-high|todo|1|1'), f.gh, user, {});
  assert.deepEqual(f.store.get(1).labels.map((l) => l.name), ['todo', 'priority: high']);
  assert.equal(card.embeds[0].title, '#1 Issue 1', 'moved to the top, still shown');
  assert.equal(button(card, 'High').style, 3);
  assert.match(card.content, /high/);
});

test('changing priority replaces the old one', async () => {
  const f = fakeGitHub([issue(1, ['idea', 'priority: low'])]);
  await handleReview(press('rv|p-medium|all|0|1'), f.gh, user, {});
  assert.deepEqual(f.store.get(1).labels.map((l) => l.name), ['idea', 'priority: medium']);
  await handleReview(press('rv|p-none|all|0|1'), f.gh, user, {});
  assert.deepEqual(f.store.get(1).labels.map((l) => l.name), ['idea']);
});

test('make to-do, park, and list switching', async () => {
  const f = fakeGitHub([issue(1, ['idea']), issue(2, ['idea'])]);
  let card = await handleReview(press('rv|todo|idea|0|1'), f.gh, user, {});
  assert.deepEqual(f.store.get(1).labels.map((l) => l.name), ['todo']);
  assert.equal(card.embeds[0].title, '#2 Issue 2', 'promoted idea leaves the Ideas list');
  card = await handleReview(press('rv|park|idea|0|2'), f.gh, user, {});
  assert.equal(f.store.get(2).state, 'closed');
  assert.ok(f.calls.some((c) => c.body?.state_reason === 'not_planned'));
  assert.match(card.content, /Nothing in/);
  card = await handleReview(press('rv|filter|idea|0|0', ['todo']), f.gh, user, {});
  assert.equal(card.embeds[0].title, '#1 Issue 1');
});

test('/priority and /idea with priority', async () => {
  const f = fakeGitHub([issue(5, ['todo'])]);
  const env = { GITHUB_TOKEN: 't', GITHUB_REPO: 'x/y', USER_MAP: '{"1":"someone"}' };
  const cmd = (name, o) => ({ member: { user: { id: '1', username: 'm' } }, data: { name, options: Object.entries(o).map(([n, value]) => ({ name: n, value })) } });
  await runCommand(cmd('priority', { number: 5, priority: 'low' }), env, f.fn);
  assert.deepEqual(f.store.get(5).labels.map((l) => l.name), ['todo', 'priority: low']);
  const out = await runCommand(cmd('idea', { title: 'X', priority: 'high' }), env, f.fn);
  assert.deepEqual(f.calls.find((c) => c.m === 'POST' && c.url.endsWith('/issues')).body.labels, ['idea', 'priority: high']);
  assert.match(out.content, /high priority/);
  const review = await runCommand(cmd('review', {}), env, f.fn);
  assert.ok(review.embeds[0].title.startsWith('#5'));
});

test('board shows priority and sorts high first', () => {
  const d = renderBoard({ open: [issue(1, ['todo']), issue(2, ['todo', 'priority: high'])], done: [], commits: [], repo: 'x/y' }).embeds[0].description;
  assert.ok(d.indexOf('🔴 [#2]') < d.indexOf('[#1]'));
});
