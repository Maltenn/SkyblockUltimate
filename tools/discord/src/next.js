// "What should I do first?" per person: the ordered queue in docs/next.json, then any other open
// item labelled for that person, then free items for anyone. Used by tools/todo.mjs (`next`), the
// Discord board ("Next up") and /next.
import { LABELS, OWNERS, labelNames, priorityRank } from './github.js';

export const QUEUE_FILE = 'docs/next.json';

const isDoing = (i) => labelNames(i).includes(LABELS.doing.name);
const isIdea = (i) => labelNames(i).includes(LABELS.idea.name) && !labelNames(i).includes(LABELS.todo.name);
const ownerOf = (i) => Object.values(OWNERS).find((o) => labelNames(i).includes(o.name)) ?? null;
const holders = (i) => (i.assignees ?? []).map((a) => a.login.toLowerCase());

export const personFor = (key) => OWNERS[String(key ?? '').toLowerCase()] ?? null;
export const personForLogin = (login) =>
  Object.values(OWNERS).find((o) => o.login.toLowerCase() === String(login ?? '').toLowerCase()) ?? null;

/**
 * Ordered "next up" entries for one person (an OWNERS entry).
 * queue: parsed docs/next.json ({ lucas: [{ issue, step }], marc: [...] }).
 * Each entry: { issue, step, mine (already claimed by them), source: 'queue' | 'owner' | 'anyone' }.
 */
export function nextFor(person, openIssues, queue = {}, { anyone = 3 } = {}) {
  const key = Object.keys(OWNERS).find((k) => OWNERS[k] === person);
  const login = person.login.toLowerCase();
  const byNumber = new Map(openIssues.filter((i) => !i.pull_request).map((i) => [i.number, i]));
  // Someone else holds it: not for this person now.
  const blocked = (i) => holders(i).some((h) => h !== login) || (isDoing(i) && holders(i).length > 0 && !holders(i).includes(login));
  const out = [];
  const seen = new Set();
  const add = (issue, step, source) => {
    if (!issue || seen.has(issue.number) || blocked(issue)) return;
    seen.add(issue.number);
    out.push({ issue, step: step ?? null, mine: holders(issue).includes(login), source });
  };
  for (const e of queue[key] ?? []) add(byNumber.get(e.issue), e.step, 'queue');
  const rest = [...byNumber.values()].sort((a, b) => priorityRank(a) - priorityRank(b) || a.number - b.number);
  for (const i of rest) if (ownerOf(i) === person && !isIdea(i)) add(i, null, 'owner');
  let extra = 0;
  for (const i of rest) {
    if (extra >= anyone) break;
    if (ownerOf(i) || isIdea(i) || isDoing(i) || holders(i).length || !labelNames(i).includes(LABELS.todo.name)) continue;
    if (seen.has(i.number) || blocked(i)) continue;
    add(i, null, 'anyone');
    extra++;
  }
  return out;
}

/** Plain text for a terminal or an assistant. */
export function formatNext(person, entries, repo) {
  if (!entries.length) return `Nothing queued for ${person.person}. Run \`node tools/todo.mjs\` for everything open.`;
  const lines = [`Next for ${person.person} (in order; claim the first one you are not already on):`, ''];
  entries.forEach((e, n) => {
    const tag = e.mine ? ' [yours, in progress]' : e.source === 'anyone' ? ' [anyone]' : '';
    lines.push(`${n + 1}. #${e.issue.number} ${e.issue.title}${tag}`);
    if (e.step) lines.push(`   First step: ${e.step}`);
    lines.push(`   https://github.com/${repo}/issues/${e.issue.number}`);
  });
  const first = entries.find((e) => !e.mine) ?? entries[0];
  lines.push('', first.mine ? `Carry on with #${first.issue.number}.` : `Start: node tools/todo.mjs claim ${first.issue.number} --agent "<your assistant>"`);
  return lines.join('\n');
}

/** Discord text (markdown, links), at most `max` entries. */
export function discordNext(person, entries, { max = 5 } = {}) {
  if (!entries.length) return `_Nothing queued for ${person.person}._`;
  const shown = entries.slice(0, max).map((e, n) => {
    const t = e.issue.title.length > 70 ? e.issue.title.slice(0, 67) + '...' : e.issue.title;
    const tag = e.mine ? ' · 🔨 on it' : e.source === 'anyone' ? ' · anyone' : '';
    return `${n + 1}. [#${e.issue.number}](${e.issue.html_url}) ${t}${tag}${e.step ? `\n   ↳ ${e.step}` : ''}`;
  });
  return shown.join('\n');
}

/** Reads docs/next.json from the repo's main branch (missing or broken file = empty queue). */
export async function loadQueue(gh) {
  try {
    return (await gh.fileJson(QUEUE_FILE)) ?? {};
  } catch {
    return {};
  }
}
