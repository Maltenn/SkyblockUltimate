import { test } from 'node:test';
import assert from 'node:assert/strict';
import { triage, claim, finish, release, ClaimError, formatList, nextFor, formatNext } from '../src/todo.js';
import { github } from '../src/github.js';
import { renderBoard } from '../src/board.js';

const issue = (number, labels, assignees = [], extra = {}) => ({
  number, title: `Issue ${number}`, html_url: `https://github.com/x/y/issues/${number}`, state: 'open',
  labels: labels.map((name) => ({ name })), assignees: assignees.map((login) => ({ login })), ...extra,
});

// GitHub with real state; `onAssign` lets a test simulate a rival claiming at the same moment.
function fakeGitHub(issues, { onAssign } = {}) {
  const store = new Map(issues.map((i) => [i.number, structuredClone(i)]));
  const comments = [];
  const fn = async (url, init = {}) => {
    const m = init.method ?? 'GET';
    const body = init.body ? JSON.parse(init.body) : undefined;
    const ok = (d) => new Response(JSON.stringify(d), { status: 200 });
    let r;
    if (url.includes('/issues?state=open')) return ok([...store.values()].filter((i) => i.state !== 'closed'));
    if ((r = url.match(/\/issues\/(\d+)\/comments$/))) { comments.push({ n: Number(r[1]), body: body.body }); return ok({}); }
    if ((r = url.match(/\/issues\/(\d+)\/assignees$/))) {
      const i = store.get(Number(r[1]));
      if (m === 'POST') { i.assignees.push(...body.assignees.map((login) => ({ login }))); onAssign?.(i); }
      else i.assignees = i.assignees.filter((a) => !body.assignees.includes(a.login));
      return ok(i);
    }
    if ((r = url.match(/\/issues\/(\d+)$/))) {
      const i = store.get(Number(r[1]));
      if (m === 'PATCH') {
        if (body.labels) i.labels = body.labels.map((name) => ({ name }));
        if (body.state) i.state = body.state;
      }
      return ok(i);
    }
    return new Response('nope', { status: 404 });
  };
  return { gh: github('t', 'x/y', fn), store, comments };
}

const names = (i) => i.labels.map((l) => l.name).sort();

test('next puts claimed work before personal priorities and shared high items', () => {
  const issues = [
    issue(1, ['todo', 'priority: high']), issue(2, ['todo', 'priority: medium']),
    issue(3, ['todo', 'for-lucas', 'priority: low']), issue(5, ['for-lucas', 'priority: high']),
    issue(4, ['for-lucas', 'priority: high']), issue(6, ['doing'], ['v1dd7']),
    issue(7, ['for-marc', 'priority: high']), issue(8, ['for-lucas'], ['Maltenn']),
    issue(9, ['idea', 'for-lucas']), issue(10, ['doing', 'priority: high']),
    issue(11, ['for-lucas'], [], { pull_request: {} }),
  ];
  const numbers = (limit) => nextFor(issues, 'V1DD7', limit).map((i) => i.number);
  assert.deepEqual(numbers(20), [6, 4, 5, 3, 1]);
  assert.deepEqual(numbers(2), [6, 4]);
});

test('next shows the first sentence and ends with a runnable claim only when work exists', () => {
  const items = [issue(92, ['for-lucas'], [], { body: 'Pick a quest!\nThen another.' }), issue(48, [])];
  const text = formatNext(items, 'v1dd7');
  assert.ok(text.includes('#92 Issue 92 [unrated]\nhttps://github.com/x/y/issues/92\nPick a quest!'));
  assert.doesNotMatch(text, /Then another/);
  assert.match(text, /no description/);
  assert.ok(text.endsWith('node tools/todo.mjs claim 92'));
  assert.doesNotMatch(formatNext([], 'v1dd7'), /claim/);
});

test('triage puts items meant for me first and hides the other person\'s and taken items', () => {
  const t = triage([
    issue(1, ['todo', 'priority: low']),
    issue(2, ['todo', 'for-marc', 'priority: high']),
    issue(3, ['todo', 'for-lucas']),
    issue(4, ['doing'], ['Maltenn']),
    issue(5, ['doing'], ['v1dd7']),
    issue(6, ['idea']),
    issue(7, ['todo', 'priority: high']),
  ], 'v1dd7');
  assert.deepEqual(t.mine.map((i) => i.number), [5]);
  assert.deepEqual(t.claimable.map((i) => i.number), [3, 7, 1]);
  assert.deepEqual(t.taken.map((i) => i.number), [4]);
  assert.deepEqual(t.ideas.map((i) => i.number), [6]);
  assert.deepEqual(t.others.map((i) => i.number), [2]);
  assert.match(formatList(t, 'v1dd7'), /Free to claim/);
});

test('claim assigns, labels doing and comments', async () => {
  const { gh, store, comments } = fakeGitHub([issue(3, ['todo', 'for-lucas'])]);
  await claim(gh, 3, 'v1dd7', { agent: 'Codex' });
  assert.deepEqual(store.get(3).assignees, [{ login: 'v1dd7' }]);
  assert.deepEqual(names(store.get(3)), ['doing', 'for-lucas']);
  assert.match(comments[0].body, /Claimed by @v1dd7 \(working with Codex\)/);
});

test('claim refuses an item someone else has, or one meant for the other person', async () => {
  const { gh } = fakeGitHub([issue(4, ['doing'], ['Maltenn']), issue(2, ['todo', 'for-marc'])]);
  await assert.rejects(claim(gh, 4, 'v1dd7'), ClaimError);
  await assert.rejects(claim(gh, 2, 'v1dd7'), /meant for Marc/);
  await claim(gh, 2, 'v1dd7', { force: true });
});

test('claim backs off when a rival claims at the same moment', async () => {
  const { gh, store } = fakeGitHub([issue(9, ['todo'])], {
    onAssign: (i) => { if (!i.assignees.some((a) => a.login === 'Maltenn')) i.assignees.unshift({ login: 'Maltenn' }); },
  });
  await assert.rejects(claim(gh, 9, 'v1dd7'), /at the same time/);
  assert.deepEqual(store.get(9).assignees, [{ login: 'Maltenn' }]);
});

test('release frees the item and done closes it', async () => {
  const { gh, store } = fakeGitHub([issue(5, ['doing', 'priority: high'], ['v1dd7']), issue(6, ['doing'], ['v1dd7'])]);
  await release(gh, 5, 'v1dd7', 'stuck on the API');
  assert.deepEqual(store.get(5).assignees, []);
  assert.deepEqual(names(store.get(5)), ['priority: high', 'todo']);
  await finish(gh, 6, 'v1dd7', 'PR #90');
  assert.equal(store.get(6).state, 'closed');
  assert.deepEqual(names(store.get(6)), []);
});

test('the Discord board names who an unclaimed item is for', () => {
  const board = renderBoard({ open: [issue(3, ['todo', 'for-lucas'])], done: [], commits: [], repo: 'x/y' });
  assert.match(board.embeds[0].description, /for Lucas/);
});
