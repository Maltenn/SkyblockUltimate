import assert from 'node:assert/strict';
import { afterEach, test } from 'node:test';
import worker from '../worker.js';

const real = globalThis.fetch;
afterEach(() => { globalThis.fetch = real; });
const env = { DATA_REPO: 'owner/data', GITHUB_TOKEN: 'made-up' };

test('starts the prices workflow on main, once', async () => {
  const calls = [];
  globalThis.fetch = async (url, init) => { calls.push([url, init]); return new Response(null, { status: 204 }); };
  await worker.scheduled({}, env);
  assert.equal(calls.length, 1);
  const [url, init] = calls[0];
  assert.equal(url, 'https://api.github.com/repos/owner/data/actions/workflows/prices.yml/dispatches');
  assert.equal(init.method, 'POST');
  assert.equal(init.headers.authorization, 'Bearer made-up');
  assert.deepEqual(JSON.parse(init.body), { ref: 'main' });
});

test('a refusal fails the run and does not name the token', async () => {
  globalThis.fetch = async () => new Response('no', { status: 403 });
  await assert.rejects(worker.scheduled({}, env), error => error.message.includes('403') && !error.message.includes('made-up'));
});
