// Skyblock Ultimate online backend (docs/backend.md). Versioned JSON API under /v1.
// Optional for the mod: everything in the game keeps working when this is down or switched off.
// The entry module may export only handlers and Durable Object classes; the code is in app.js.

import { handle, housekeeping, isDailyRun } from './app.js';

export { PartyLobby } from './lobby.js';

export default {
  fetch: handle,
  async scheduled(controller, env, ctx) {
    ctx.waitUntil(housekeeping(env, controller.scheduledTime, isDailyRun(controller.scheduledTime)));
  },
};
