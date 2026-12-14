// Tests run inside the real Workers runtime (workerd, through Miniflare) with a local D1 database
// and the PartyLobby Durable Object. No Cloudflare account or network needed: `npm test`.
import { cloudflareTest, readD1Migrations } from '@cloudflare/vitest-plugin';
import { generateKeyPairSync } from 'node:crypto';
import { defineConfig } from 'vitest/config';

export default defineConfig(async () => {
  const migrations = await readD1Migrations('./migrations');
  // A throwaway data-repo signing key, so tests can publish signed releases.
  const { publicKey, privateKey } = generateKeyPairSync('ed25519');
  return {
    plugins: [
      cloudflareTest({
        wrangler: { configPath: './wrangler.toml' },
        miniflare: {
          bindings: {
            TEST_MIGRATIONS: migrations,
            SESSION_SECRET: 'test-secret-test-secret-test-secret-0123456789',
            ADMIN_TOKEN: 'test-admin-token',
            MOJANG_SESSION_URL: 'https://mojang.test',
            DATA_RELEASES: 'https://data.test/releases',
            DATA_KEYS: publicKey.export({ type: 'spki', format: 'der' }).toString('base64'),
            TEST_DATA_PRIVATE_KEY: privateKey.export({ type: 'pkcs8', format: 'der' }).toString('base64'),
          },
        },
      }),
    ],
    test: { setupFiles: ['./test/setup.js'] },
  };
});
