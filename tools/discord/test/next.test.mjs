import { test } from 'node:test';
import assert from 'node:assert/strict';
import { nextFor, formatNext, discordNext, personFor } from '../src/next.js';
import { renderBoard } from '../src/board.js';
import { runCommand } from '../src/worker.js';

const issue = (number, labels, assignees = []) => ({
  number, title: `Issue ${number}`, html_url: `https://github.com/x/y/issues/${number}`, state: 'open',
  labels: labels.map((name) => ({ name })), assignees: assignees.map((login) => ({ login })),
});
const lucas = personFor('lucas');
const open = [
  issue(126, ['todo', 'for-lucas', 'priority: high']),
  issue(48, ['todo', 'for-lucas', 'priority: high']),
  issue(60, ['todo', 'for-lucas', 'priority: medium']),
  issue(61, ['todo', 'for-lucas', 'priority: high']),
  issue(80, ['todo', 'for-marc'], ['Maltenn']),
  issue(113, ['todo'], ['Maltenn']),
  issue(7, ['todo', 'priority: high']),
  issue(8, ['idea']),
  issue(9, ['doing'], ['v1dd7']),
];
const queue = { lucas: [{ issue: 126, step: 'Set up' }, { issue: 999, step: 'closed' }, { issue: 113, step: 'Record' }, { issue: 60, step: 'Check' }, { issue: 9 }] };

test('next follows the queue, skips closed and taken items, then owner items, then a few for anyone', () => {
  const e = nextFor(lucas, open, queue);
  assert.deepEqual(e.map((x) => x.issue.number), [126, 60, 9, 48, 61, 7]);
  assert.equal(e[0].step, 'Set up');
  assert.equal(e.find((x) => x.issue.number === 9).mine, true);
  assert.equal(e.at(-1).source, 'anyone');
  assert.match(formatNext(lucas, e, 'x/y'), /Start: node tools\/todo\.mjs claim 126/);
  assert.match(discordNext(lucas, e, { max: 2 }), /^1\. \[#126\].*\n   ↳ Set up\n2\. \[#60\]/);
});

test('the board shows next up for both people', () => {
  const board = renderBoard({ open, done: [], commits: [], repo: 'x/y', queue });
  assert.match(board.embeds[0].description, /👉 Next up[\s\S]*__Lucas__\n1\. \[#126\][\s\S]*__Marc__/);
});

test('/next answers for the person asked, reading the queue from the repo', async () => {
  const fetchImpl = async (url) => {
    if (url.includes('/contents/docs/next.json')) return new Response(JSON.stringify({ content: btoa(JSON.stringify(queue)) }));
    if (url.includes('/issues?state=open')) return new Response(JSON.stringify(open));
    return new Response('nope', { status: 404 });
  };
  const msg = await runCommand({ data: { name: 'next', options: [{ name: 'for', value: 'lucas' }] }, member: { user: { id: '1', username: 'm' } } },
    { GITHUB_TOKEN: 't', GITHUB_REPO: 'x/y', USER_MAP: '{"1":"someone"}' }, fetchImpl);
  assert.match(msg.embeds[0].title, /Next for Lucas/);
  assert.match(msg.embeds[0].description, /#126/);
});
