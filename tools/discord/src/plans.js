// Keeps one Discord forum thread per big plan (docs/plans.json) through a #plans forum webhook.
// New plan file on main -> new thread. Changed plan file -> starter post refreshed + an update reply.

const watched = (plan) => [plan.file, ...(plan.watch ?? [])];
const touches = (plan, changed) => changed.some((f) => watched(plan).some((w) => (w.endsWith('/') ? f.startsWith(w) : f === w)));

export function starter(plan, { repo, sha, date }) {
  const fileUrl = `https://github.com/${repo}/blob/main/${plan.file}`;
  const links = [`[Read it on GitHub](${fileUrl})`, ...(plan.links ?? []).map((l) => `[${l.label}](${l.url})`)];
  return {
    embeds: [{
      title: plan.title.slice(0, 256),
      url: fileUrl,
      description: `${plan.summary}\n\n${links.join(' · ')}`.slice(0, 4000),
      color: 0x1f6feb,
      footer: { text: `${plan.file} · last updated ${date} (${sha.slice(0, 7)}) · discuss below` },
    }],
    allowed_mentions: { parse: [] },
  };
}

/**
 * plans: parsed docs/plans.json; threads: { id: threadId } (mutated and returned);
 * exists(file) -> bool; changed: files changed in this push ([] = only create missing threads).
 */
export async function syncPlans({ plans, threads, exists, changed, webhook, repo, sha, message = '', date, fetchImpl = fetch, log = console.log }) {
  const base = webhook.replace(/\/+$/, '');
  const call = async (method, url, body) => {
    for (let attempt = 0; attempt < 4; attempt++) {
      const res = await fetchImpl(url, { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      if (res.status === 429) {
        const wait = (await res.json().catch(() => ({}))).retry_after ?? 1;
        await new Promise((r) => setTimeout(r, wait * 1000 + 100));
        continue;
      }
      if (!res.ok) throw new Error(`Discord ${method} failed: ${res.status} ${(await res.text()).slice(0, 200)}`);
      return res.status === 204 ? null : res.json();
    }
    throw new Error('Discord: still rate limited');
  };
  const ctx = { repo, sha, date };
  const commitLine = message.split('\n')[0].slice(0, 200);
  for (const plan of plans) {
    if (!exists(plan.file)) {
      log(`skip ${plan.id}: ${plan.file} not on main yet`);
      continue;
    }
    const threadId = threads[plan.id];
    if (!threadId) {
      const msg = await call('POST', `${base}?wait=true`, { ...starter(plan, ctx), thread_name: plan.title.slice(0, 100), username: 'Plans' });
      threads[plan.id] = msg.channel_id;
      log(`created thread for ${plan.id}`);
    } else if (touches(plan, changed)) {
      // In a forum, the starter message has the same id as its thread.
      await call('PATCH', `${base}/messages/${threadId}?thread_id=${threadId}`, starter(plan, ctx));
      await call('POST', `${base}?thread_id=${threadId}`, {
        username: 'Plans',
        content: `📝 **Updated**${commitLine ? `: ${commitLine}` : ''} ([changes](https://github.com/${repo}/commit/${sha}))`,
        allowed_mentions: { parse: [] },
      });
      log(`updated ${plan.id}`);
    }
  }
  return threads;
}
