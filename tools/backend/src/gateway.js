// Who is in which voice channel. Discord tells that only over its gateway, a WebSocket that bots normally keep
// open all day. We need it now and then, so this signs in, reads what Discord sends first (each server with its
// channels and the people in them) and leaves again: a second or two, and no bot that must always run.
//
// Discord allows 1,000 sign-ins a day. Only the cron comes here (144 runs a day), and only when a channel is due.

const GATEWAY = 'https://gateway.discord.gg/?v=10&encoding=json';
/** GUILDS and GUILD_VOICE_STATES. Neither has to be switched on in Discord's developer portal. */
const INTENTS = (1 << 0) | (1 << 7);
const DISPATCH = 0;
const IDENTIFY = 2;
const INVALID_SESSION = 9;
const HELLO = 10;
const TIMEOUT_MS = 10 * 1000;

/**
 * @param {string[]} wanted ids of the voice channels to look at
 * @returns {Promise<{rooms: Map<string, {guild: string, afk: string|null, people: {id: string, deaf: boolean}[]}>, complete: boolean}>}
 *   the wanted channels that were found. With `complete`, a missing one does not exist (any more) for the bot;
 *   without it, its server did not answer and nothing is known about it.
 */
export async function lookInside(token, wanted) {
  const res = await fetch(GATEWAY, { headers: { upgrade: 'websocket' }, signal: AbortSignal.timeout(TIMEOUT_MS) });
  const ws = res.webSocket;
  if (!ws) throw new Error(`Discord's gateway answered ${res.status}`);
  const rooms = new Map();
  let waiting = null;
  let timer;
  try {
    return await new Promise((resolve, reject) => {
      const finish = () => resolve({ rooms, complete: waiting?.size === 0 });
      timer = setTimeout(() => (waiting ? finish() : reject(new Error("Discord's gateway did not answer in time"))), TIMEOUT_MS);
      ws.addEventListener('close', (e) => reject(new Error(`Discord's gateway closed with ${e.code}`)));
      ws.addEventListener('error', () => reject(new Error("Discord's gateway broke off")));
      ws.addEventListener('message', ({ data }) => {
        try {
          const { op, t, d } = JSON.parse(data);
          if (op === HELLO) ws.send(JSON.stringify({ op: IDENTIFY, d: identity(token) }));
          else if (op === INVALID_SESSION) reject(new Error("Discord's gateway refused the sign-in"));
          else if (op === DISPATCH && t === 'READY') waiting = new Set(d.guilds.map((g) => g.id));
          else if (op === DISPATCH && t === 'GUILD_CREATE' && !d.unavailable) {
            readGuild(d, wanted, rooms);
            waiting?.delete(d.id);
          } else return;
          if (waiting && (waiting.size === 0 || wanted.every((id) => rooms.has(id)))) finish();
        } catch (e) {
          reject(e);
        }
      });
      ws.accept();
    });
  } finally {
    clearTimeout(timer);
    try {
      ws.close(1000);
    } catch {
      // Closed already.
    }
  }
}

const identity = (token) => ({
  token,
  intents: INTENTS,
  properties: { os: 'cloudflare', browser: 'skyblockultimate', device: 'skyblockultimate' },
  // Or the bot would flash up as online in the member list.
  presence: { status: 'invisible', since: null, activities: [], afk: false },
});

function readGuild(guild, wanted, rooms) {
  for (const { id } of guild.channels ?? []) {
    if (!wanted.includes(id)) continue;
    const people = (guild.voice_states ?? [])
      .filter((v) => v.channel_id === id)
      .map((v) => ({ id: v.user_id, deaf: Boolean(v.self_deaf || v.deaf) }));
    rooms.set(id, { guild: guild.id, afk: guild.afk_channel_id ?? null, people });
  }
}
