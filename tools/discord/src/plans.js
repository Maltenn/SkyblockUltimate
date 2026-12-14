// Keeps one Discord forum thread per big plan (docs/plans.json) through a #plans forum webhook.
// New plan file on main -> new thread. Changed plan file -> starter post refreshed + an update reply.

const watched = (plan) => [plan.file, ...(plan.watch ?? [])];
const touches = (plan, changed) => changed.some((f) => watched(plan).some((w) => (w.endsWith('/') ? f.startsWith(w) : f === w)));

// Markdown from docs/ in a form Discord shows well: no top heading, tables as bullet lines,
// links relative to the doc turned into GitHub links.
export function toDiscord(md, { repo, file }) {
  const dir = file.includes('/') ? file.slice(0, file.lastIndexOf('/') + 1) : '';
  const abs = (target) => {
    if (/^[a-z]+:|^#/i.test(target)) return target;
    const parts = [];
    for (const seg of (dir + target).split('/')) {
      if (seg === '..') parts.pop();
      else if (seg !== '.' && seg !== '') parts.push(seg);
    }
    return `https://github.com/${repo}/blob/main/${parts.join('/')}`;
  };
  const out = [];
  let header = null;
  let inCode = false;
  for (const line of md.replace(/\r/g, '').split('\n')) {
    if (line.startsWith('```')) inCode = !inCode;
    if (inCode || line.startsWith('```')) {
      out.push(line);
      continue;
    }
    if (/^# /.test(line) && !out.length) continue;
    const cells = /^\s*\|.*\|\s*$/.test(line) ? line.trim().slice(1, -1).split('|').map((c) => c.trim()) : null;
    if (cells) {
      if (cells.every((c) => /^:?-+:?$/.test(c))) continue;
      if (!header) {
        header = cells;
        continue;
      }
      out.push(`- **${cells[0]}**: ${cells.slice(1).filter(Boolean).join(' · ')}`);
      continue;
    }
    header = null;
    // Docs wrap lines at ~100 characters; Discord would show every break. Join wrapped lines.
    const prev = out.length ? out[out.length - 1] : '';
    const startsBlock = /^\s*([-*>#]|\d+\.|```)/.test(line);
    if (line.trim() && prev.trim() && !startsBlock && !prev.startsWith('```') && !/^#/.test(prev)) {
      out[out.length - 1] = `${prev} ${line.trim()}`;
      continue;
    }
    out.push(line);
  }
  return out
    .join('\n')
    .replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (_, text, target) => `[${text}](${abs(target)})`)
    .replace(/<(https?:[^>\s]+)>/g, '$1')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

// Splits text into embed-sized pieces at paragraph breaks, within Discord's 6000-character message budget.
function pieces(text, budget, size = 4000) {
  const paras = text.split(/\n\n/);
  const out = [''];
  let used = 0;
  for (const p of paras) {
    const add = (out[out.length - 1] ? 2 : 0) + p.length;
    if (used + add > budget) return { out: out.filter(Boolean), cut: true };
    if (out[out.length - 1].length + add > size) out.push('');
    out[out.length - 1] += (out[out.length - 1] ? '\n\n' : '') + p;
    used += add;
  }
  return { out: out.filter(Boolean), cut: false };
}

/** The thread's first post. With plan.full and the doc's text, the post carries the whole doc. */
export function starter(plan, { repo, sha, date }, content) {
  const fileUrl = `https://github.com/${repo}/blob/main/${plan.file}`;
  const links = [`[Read it on GitHub](${fileUrl})`, ...(plan.links ?? []).map((l) => `[${l.label}](${l.url})`)];
  const footer = { text: `${plan.file} · last updated ${date} (${sha.slice(0, 7)}) · discuss below` };
  const title = plan.title.slice(0, 256);
  if (plan.full && content) {
    const head = `${plan.summary}\n\n${links.join(' · ')}`;
    const { out, cut } = pieces(toDiscord(content, { repo, file: plan.file }), 5600 - title.length - head.length - footer.text.length);
    if (cut) out.push(`_Continued on GitHub: [${plan.file}](${fileUrl})_`);
    return {
      embeds: [
        { title, url: fileUrl, description: head, color: 0x1f6feb },
        ...out.map((d, i, all) => ({ description: d, color: 0x1f6feb, ...(i === all.length - 1 ? { footer } : {}) })),
      ].slice(0, 10),
      allowed_mentions: { parse: [] },
    };
  }
  return {
    embeds: [{ title, url: fileUrl, description: `${plan.summary}\n\n${links.join(' · ')}`.slice(0, 4000), color: 0x1f6feb, footer }],
    allowed_mentions: { parse: [] },
  };
}

/**
 * plans: parsed docs/plans.json; threads: { id: threadId } (mutated and returned);
 * exists(file) -> bool; read(file) -> text (for plans with full: true); changed: files changed in this push ([] = only create missing threads).
 */
export async function syncPlans({ plans, threads, exists, read = () => null, changed, webhook, repo, sha, message = '', date, fetchImpl = fetch, log = console.log }) {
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
    const body = plan.full ? read(plan.file) : null;
    if (!threadId) {
      const msg = await call('POST', `${base}?wait=true`, { ...starter(plan, ctx, body), thread_name: plan.title.slice(0, 100), username: 'Plans' });
      threads[plan.id] = msg.channel_id;
      log(`created thread for ${plan.id}`);
    } else if (touches(plan, changed)) {
      // In a forum, the starter message has the same id as its thread.
      await call('PATCH', `${base}/messages/${threadId}?thread_id=${threadId}`, starter(plan, ctx, body));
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
