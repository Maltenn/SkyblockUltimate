import { test } from 'node:test';
import assert from 'node:assert/strict';
import { parseLinks, checkPr } from '../src/prlink.js';
import { github } from '../src/github.js';

test('parseLinks reads closes, part-of and no-issue lines', () => {
  assert.deepEqual(parseLinks('Closes #48. Also fixes #12 and part of #7'), { closes: [48, 12], partOf: [7], noIssue: false });
  assert.deepEqual(parseLinks('Resolves: #3\nRefs #3'), { closes: [3], partOf: [], noIssue: false });
  assert.equal(parseLinks('No issue: typo in a doc').noIssue, true);
  assert.equal(parseLinks('No issue:').noIssue, false);
  assert.deepEqual(parseLinks(null), { closes: [], partOf: [], noIssue: false });
});

function fake(issues) {
  const store = new Map(issues.map((i) => [i.number, structuredClone(i)]));
  const comments = [];
  const fn = async (url, init = {}) => {
    const m = init.method ?? 'GET';
    const body = init.body ? JSON.parse(init.body) : undefined;
    const ok = (d) => new Response(JSON.stringify(d), { status: 200 });
    let r;
    if ((r = url.match(/\/issues\/(\d+)\/comments$/))) { comments.push(body.body); return ok({}); }
    if ((r = url.match(/\/issues\/(\d+)\/assignees$/))) { const i = store.get(Number(r[1])); i.assignees.push(...body.assignees.map((login) => ({ login }))); return ok(i); }
    if ((r = url.match(/\/issues\/(\d+)$/))) {
      const i = store.get(Number(r[1]));
      if (!i) return new Response('{}', { status: 404 });
      if (m === 'PATCH' && body.labels) i.labels = body.labels.map((name) => ({ name }));
      return ok(i);
    }
    return new Response('{}', { status: 404 });
  };
  return { gh: github('t', 'x/y', fn), store, comments };
}
const iss = (number, labels, assignees = [], state = 'open') => ({ number, state, labels: labels.map((name) => ({ name })), assignees: assignees.map((login) => ({ login })) });
const pr = (body) => ({ number: 150, body, user: { login: 'v1dd7' } });

test('a PR without an issue fails with help', async () => {
  const { gh } = fake([]);
  const r = await checkPr(gh, pr('Some change'));
  assert.equal(r.ok, false);
  assert.match(r.messages[0], /Closes #12/);
});

test('a PR claims its free issue for the author', async () => {
  const { gh, store, comments } = fake([iss(48, ['todo', 'for-lucas'])]);
  const r = await checkPr(gh, pr('Closes #48'));
  assert.equal(r.ok, true);
  assert.deepEqual(store.get(48).assignees, [{ login: 'v1dd7' }]);
  assert.deepEqual(store.get(48).labels.map((l) => l.name), ['todo', 'for-lucas', 'doing']);
  assert.match(comments[0], /Claimed for @v1dd7 by PR #150 \(closes this on merge\)/);
  // A second run (PR edited) does not comment again.
  await checkPr(gh, pr('Closes #48'));
  assert.equal(comments.length, 1);
});

test('a PR from a fork passes although its token may not claim the issue', async () => {
  const fn = async (url, init = {}) =>
    (init.method ?? 'GET') === 'GET'
      ? new Response(JSON.stringify(iss(48, ['todo'])), { status: 200 })
      : new Response('{"message":"Resource not accessible by integration"}', { status: 403 });
  const r = await checkPr(github('t', 'x/y', fn), { ...pr('Closes #48'), user: { login: 'stranger' } });
  assert.equal(r.ok, true);
  assert.match(r.messages[0], /#48 is linked/);
});

test('someone else\'s issue is a warning, a missing one fails', async () => {
  const { gh, store } = fake([iss(5, ['doing'], ['Maltenn'])]);
  const r = await checkPr(gh, pr('Part of #5, closes #999'));
  assert.equal(r.ok, false);
  assert.match(r.messages.join('\n'), /claimed by @Maltenn/);
  assert.match(r.messages.join('\n'), /#999 does not exist/);
  assert.deepEqual(store.get(5).assignees, [{ login: 'Maltenn' }]);
});
