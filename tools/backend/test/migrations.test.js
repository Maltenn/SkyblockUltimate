// The new migrations on a database that already holds data, applied in order as `npm run db:migrate` does.
import { applyD1Migrations } from 'cloudflare:test';
import { expect, it } from 'vitest';
import { housekeeping } from '../src/app.js';
import { admin, call, env, player, signIn } from './helpers.js';

it('keeps what an old database holds, and the backend works on it', async () => {
  const { results } = await env.DB.prepare("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE '_cf_%'").all();
  for (const { name } of results) await env.DB.prepare(`DROP TABLE "${name}"`).run();
  await applyD1Migrations(env.DB, env.TEST_MIGRATIONS.slice(0, 2));

  const p = player();
  const run = (sql, ...args) => env.DB.prepare(sql).bind(...args).run();
  await run('INSERT INTO accounts (uuid, name, created, last_seen) VALUES (?1, ?2, 1, ?3)', p.uuid, p.name, Date.now());
  await run("INSERT INTO auth_nonces (nonce, name, expires) VALUES ('old', 'Someone', 5)");
  await run("INSERT INTO voice_channels (channel_id, name, listing_id, leased_until) VALUES ('123456789012345678', 'Party 1', 'x', 5)");
  await run("INSERT INTO unlocks (uuid, cosmetic_id, source, at) VALUES (?1, 'hat.party_hat', 'event', 1)", p.uuid);
  await run("INSERT INTO audit_log (actor, action, target, detail, at) VALUES ('admin', 'unlock.grant', ?1, NULL, 1)", p.uuid);

  await applyD1Migrations(env.DB, env.TEST_MIGRATIONS);
  // A second run changes nothing.
  await applyD1Migrations(env.DB, env.TEST_MIGRATIONS);

  const token = await signIn(p);
  const { body } = await call('GET', '/v1/privacy/export', { token });
  expect(body.unlocks).toHaveLength(1);
  expect(body.unlockHistory).toEqual([{ action: 'unlock.grant', detail: null, at: 1 }]);
  expect(body.account.created).toBe(1);
  await housekeeping(env);
  const made = await call('POST', '/v1/party/slayer/listings', { token, body: { tier: 'T5', slotsMax: 3, voice: true } });
  expect(made.body.listing.voice.name).toBe('Party 1');
  expect((await admin('POST', '/v1/admin/access', { orderRef: 'M-1', uuid: p.uuid })).status).toBe(201);
  expect((await call('GET', '/v1/access', { token })).body.ownsClient).toBe(true);
});
