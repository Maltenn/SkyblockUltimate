// Builds the Discord server from src/server-layout.js through the Discord REST API.
// Adds what is missing; never deletes a channel that has messages or that you created yourself.
import { LAYOUT, ROLES, GUIDES, P, TEXT, VOICE, FORUM } from './server-layout.js';

const API = 'https://discord.com/api/v10';
const CATEGORY = 4;

export function discord(token, fetchImpl = fetch) {
  return async function call(method, path, body, reason = 'Skyblock Ultimate server setup') {
    for (let attempt = 0; attempt < 5; attempt++) {
      const res = await fetchImpl(`${API}${path}`, {
        method,
        headers: {
          Authorization: `Bot ${token}`,
          'User-Agent': 'DiscordBot (skyblockultimate-setup, 1.0)',
          'X-Audit-Log-Reason': reason,
          ...(body ? { 'Content-Type': 'application/json' } : {}),
        },
        body: body ? JSON.stringify(body) : undefined,
      });
      if (res.status === 429) {
        const wait = (await res.json().catch(() => ({}))).retry_after ?? 1;
        await new Promise((r) => setTimeout(r, wait * 1000 + 100));
        continue;
      }
      if (!res.ok) {
        const err = new Error(`Discord ${method} ${path}: ${res.status} ${(await res.text()).slice(0, 300)}`);
        err.status = res.status;
        throw err;
      }
      return res.status === 204 ? null : res.json();
    }
    throw new Error(`Discord ${method} ${path}: still rate limited`);
  };
}

const bits = (names = []) => names.reduce((a, n) => a | P[n], 0n);

function overwrites(access = {}, extra = {}, roleIds) {
  const merged = {};
  for (const src of [access, extra])
    for (const [who, { allow = [], deny = [] }] of Object.entries(src)) {
      const m = (merged[who] ??= { allow: new Set(), deny: new Set() });
      for (const a of allow) { m.allow.add(a); m.deny.delete(a); }
      for (const d of deny) { m.deny.add(d); m.allow.delete(d); }
    }
  return Object.entries(merged)
    .filter(([who]) => roleIds[who])
    .map(([who, m]) => ({ id: roleIds[who], type: 0, allow: String(bits([...m.allow])), deny: String(bits([...m.deny])) }));
}

const same = (a, b) => a.toLowerCase() === b.toLowerCase();

/**
 * apply=false only reports what would change.
 * Returns { actions: string[], webhooks: { Board?: url, GitHub?: url } }.
 */
export async function setupServer({ token, guildId, apply = false, community = false, developerIds = [], testerIds = [], fetchImpl = fetch, log = console.log }) {
  const call = discord(token, fetchImpl);
  const actions = [];
  const webhooks = {};
  const act = async (text, fn) => {
    actions.push(text);
    log(`${apply ? '•' : '[dry run]'} ${text}`);
    return apply ? fn() : null;
  };

  const guild = await call('GET', `/guilds/${guildId}`);
  const me = await call('GET', '/users/@me');
  log(`Server: ${guild.name}`);
  let hasCommunity = guild.features.includes('COMMUNITY');

  // Roles
  const roles = await call('GET', `/guilds/${guildId}/roles`);
  const roleIds = { everyone: guildId };
  for (const r of ROLES) {
    const found = roles.find((x) => same(x.name, r.name));
    if (found) roleIds[r.key] = found.id;
    else {
      const created = await act(`create role ${r.name}`, () =>
        call('POST', `/guilds/${guildId}/roles`, { name: r.name, color: r.color, hoist: r.hoist, mentionable: r.mentionable, permissions: '0' }));
      roleIds[r.key] = created?.id ?? `new-${r.key}`;
    }
  }
  for (const [ids, key] of [[developerIds, 'dev'], [testerIds, 'tester']])
    for (const uid of ids)
      await act(`give ${ROLES.find((r) => r.key === key).name} to user ${uid}`, () =>
        call('PUT', `/guilds/${guildId}/members/${uid}/roles/${roleIds[key]}`));

  // Channels
  let channels = await call('GET', `/guilds/${guildId}/channels`);
  const created = {};
  const usedIds = new Set();
  let position = 0;

  for (const cat of LAYOUT) {
    let catCh = channels.find((c) => c.type === CATEGORY && same(c.name, cat.name));
    if (!catCh) {
      catCh = (await act(`create category ${cat.name}`, () =>
        call('POST', `/guilds/${guildId}/channels`, { name: cat.name, type: CATEGORY, position: position, permission_overwrites: overwrites(cat.access, {}, roleIds) }))) ?? { id: `new-${cat.name}` };
    }
    position++;
    usedIds.add(catCh.id);

    for (const ch of cat.channels) {
      const type = ch.type ?? TEXT;
      const wantForum = type === FORUM;
      const realType = wantForum && !hasCommunity ? TEXT : type;
      const inCat = channels.find((c) => c.parent_id === catCh.id && same(c.name, ch.name.replace(/ /g, type === VOICE ? ' ' : '-')));
      let found = inCat;
      // Adopt Discord's default #general / General voice instead of making a duplicate.
      if (!found && ch.adopt) {
        const oldName = ch.adopt === true ? ch.name : ch.adopt;
        const old = channels.find((c) => c.type === type && same(c.name, oldName) && !usedIds.has(c.id));
        if (old) {
          await act(`move ${old.name} into ${cat.name}${old.name !== ch.name ? ` and rename it ${ch.name}` : ''}`, () =>
            call('PATCH', `/channels/${old.id}`, { parent_id: catCh.id, name: ch.name, lock_permissions: true }));
          found = old;
        }
      }
      if (!found) {
        const body = {
          name: ch.name,
          type: realType,
          parent_id: catCh.id,
          permission_overwrites: overwrites(cat.access, ch.extra, roleIds),
        };
        if (realType !== VOICE) body.topic = realType === FORUM ? ch.topic : (ch.fallbackTopic ?? ch.topic);
        if (realType === FORUM) {
          body.available_tags = ch.tags.map((name) => ({ name }));
          body.default_reaction_emoji = { emoji_name: '👍' };
        }
        const note = wantForum && realType === TEXT ? ' (as a text channel, because forums need Community: run with --community to get a forum)' : '';
        found = (await act(`create ${realType === VOICE ? 'voice' : realType === FORUM ? 'forum' : 'text'} channel ${ch.name} in ${cat.name}${note}`, () =>
          call('POST', `/guilds/${guildId}/channels`, body))) ?? { id: `new-${ch.name}`, type: realType };
      }
      usedIds.add(found.id);
      created[ch.name] = found;

      // Forums need a Community server. Turn it on as soon as its two required channels exist,
      // so the forums later in the layout are created as real forums.
      if (community && !hasCommunity && created.welcome && created['dev-chat']) {
        try {
          await act('turn on Community (needed for forums): verification level Low, scan media from all members, rules channel #welcome, Discord notices in #dev-chat', () =>
            call('PATCH', `/guilds/${guildId}`, {
              features: [...guild.features, 'COMMUNITY'],
              verification_level: Math.max(1, guild.verification_level),
              explicit_content_filter: 2,
              rules_channel_id: created.welcome.id,
              public_updates_channel_id: created['dev-chat'].id,
            }));
          hasCommunity = true;
        } catch (err) {
          log(`Could not turn on Community, so forums become text channels: ${err.message}`);
          community = false;
        }
      }

      if (ch.webhook) {
        const existing = String(found.id).startsWith('new-') ? [] : await call('GET', `/channels/${found.id}/webhooks`);
        let hook = existing.find((w) => w.name === ch.webhook && w.token);
        if (!hook) hook = await act(`create webhook "${ch.webhook}" in #${ch.name}`, () => call('POST', `/channels/${found.id}/webhooks`, { name: ch.webhook }));
        if (hook?.token) webhooks[ch.webhook] = `https://discord.com/api/webhooks/${hook.id}/${hook.token}`;
      }
      if (ch.guide) {
        const pins = String(found.id).startsWith('new-') ? { items: [] } : await call('GET', `/channels/${found.id}/messages/pins`);
        const already = (pins.items ?? []).some((p) => p.message.author.id === me.id);
        if (!already)
          await act(`post and pin the ${ch.guide} guide in #${ch.name}`, async () => {
            const msg = await call('POST', `/channels/${found.id}/messages`, { content: GUIDES[ch.guide], allowed_mentions: { parse: [] } });
            await call('PUT', `/channels/${found.id}/messages/pins/${msg.id}`);
          });
      }
    }
  }

  // Remove Discord's default "Text Channels" / "Voice Channels" categories once they are empty.
  channels = apply ? await call('GET', `/guilds/${guildId}/channels`) : channels;
  for (const def of channels.filter((c) => c.type === CATEGORY && /^(text|voice) channels$/i.test(c.name))) {
    const children = channels.filter((c) => c.parent_id === def.id && !usedIds.has(c.id));
    const willBeEmpty = apply ? children.length === 0 : children.every((c) => usedIds.has(c.id));
    if (willBeEmpty) await act(`delete the empty default category ${def.name}`, () => call('DELETE', `/channels/${def.id}`));
  }

  return { actions, webhooks, channelIds: Object.fromEntries(Object.entries(created).map(([k, v]) => [k, v.id])) };
}
