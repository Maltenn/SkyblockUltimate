import assert from 'node:assert/strict';
import { test } from 'node:test';
import { PRICES, TITLE, watch } from '../watch.mjs';

const NOW = 1_800_000_000_000;
const HOUR = 3_600_000;

/** Runs the check against a price file and the issues that are open. Returns what it changed on GitHub. */
async function run(file, issues = []) {
  const changes = [];
  await watch({
    token: 't', repo: 'o/r', assignee: 'someone', now: NOW, log: () => {},
    fetchImpl: async (url, { method, body } = {}) => {
      if (url === PRICES) return file;
      if (method === 'GET') return Response.json(issues);
      changes.push([method, url.replace('https://api.github.com/repos/o/r', ''), JSON.parse(body)]);
      return Response.json({});
    },
  });
  return changes;
}
const prices = (hours) => Response.json({ updated: NOW - hours * HOUR, prices: {} });
const open = [{ number: 3, title: 'Other' }, { number: 7, title: TITLE }];

test('says nothing while prices are less than a day old', async () => {
  assert.deepEqual(await run(prices(23.9)), []);
});

test('opens one issue after a day, and no second one', async () => {
  const [[method, path, issue], ...more] = await run(prices(30));
  assert.deepEqual([method, path, issue.title, issue.assignees, more], ['POST', '/issues', TITLE, ['someone'], []]);
  assert.match(issue.body, /30 hours old/);
  assert.deepEqual(await run(prices(50), open), []);
});

test('a missing or damaged file counts as stopped, a GitHub fault does not', async () => {
  for (const file of [new Response('', { status: 404 }), new Response('{'), Response.json({ updated: 'x' })]) {
    assert.match((await run(file))[0][2].body, /missing or damaged/);
  }
  await assert.rejects(run(new Response('', { status: 503 })), /503/);
});

test('closes the issue when prices are fresh again', async () => {
  const changes = await run(prices(0.2), open);
  assert.deepEqual(changes.map(([method, path]) => `${method} ${path}`), ['POST /issues/7/comments', 'PATCH /issues/7']);
  assert.equal(changes[1][2].state, 'closed');
});
