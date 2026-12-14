// Tests run inside the real Workers runtime (workerd, through Miniflare) with a local D1 database
// and the PartyLobby Durable Object. No Cloudflare account or network needed: `npm test`.
import { cloudflareTest, readD1Migrations } from '@cloudflare/vitest-plugin';
import { defineConfig } from 'vitest/config';

export default defineConfig(async () => {
  const migrations = await readD1Migrations('./migrations');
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
          },
        },
      }),
    ],
    test: { setupFiles: ['./test/setup.js'] },
  };
});
