import { exports } from 'cloudflare:workers';
import { expect, it } from 'vitest';

// Goes through the real entry module, as Cloudflare loads it (it may export only handlers).
it('serves requests through the deployed entry point', async () => {
  const r = await exports.default.fetch('https://api.test/v1/health');
  expect(r.status).toBe(200);
  expect(await r.json()).toMatchObject({ ok: true });
});

it('exports only handlers and classes from the entry module (workerd refuses anything else)', async () => {
  const entry = await import('../src/index.js');
  for (const [name, value] of Object.entries(entry)) {
    const ok = name === 'default' ? typeof value === 'object' : typeof value === 'function';
    expect(ok, `export ${name}`).toBe(true);
  }
});
