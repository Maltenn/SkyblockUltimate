// The to-do list as seen by a person or an AI assistant working in the repo (tools/todo.mjs).
// Claiming an item = assign yourself + label `doing` + a comment, so two people or agents never
// work on the same issue. Shared rules: CLAUDE.md, "Start here".
import { LABELS, OWNERS, PRIORITIES, labelNames, priorityOf, priorityRank } from './github.js';

const STAGES = [LABELS.idea.name, LABELS.todo.name, LABELS.doing.name];
const uniq = (a) => [...new Set(a)];
const without = (names, drop) => names.filter((n) => !drop.includes(n));

export const ownerOf = (issue) => Object.values(OWNERS).find((o) => labelNames(issue).includes(o.name)) ?? null;
export const ownerForLogin = (login) =>
  Object.values(OWNERS).find((o) => o.login.toLowerCase() === String(login).toLowerCase()) ?? null;

const isDoing = (i) => labelNames(i).includes(LABELS.doing.name);
const isTodo = (i) => labelNames(i).includes(LABELS.todo.name);
const isIdea = (i) => labelNames(i).includes(LABELS.idea.name);
const assignedTo = (i, login) => (i.assignees ?? []).some((a) => a.login.toLowerCase() === login.toLowerCase());

/**
 * Splits open issues for `login`:
 * - mine: claimed by me (assigned to me), in progress or not
 * - claimable: to-dos nobody has claimed and that are not meant only for the other person
 * - taken: in progress by someone else (do not touch)
 * - ideas: not planned yet (discuss before building)
 */
export function triage(openIssues, login) {
  const me = ownerForLogin(login);
  const sorted = [...openIssues]
    .filter((i) => !i.pull_request)
    .sort((a, b) => {
      // Items meant for me first, then items for anyone, then by priority and number.
      const rank = (i) => (ownerOf(i) === null ? 1 : ownerOf(i) === me ? 0 : 2);
      return rank(a) - rank(b) || priorityRank(a) - priorityRank(b) || a.number - b.number;
    });
  const mine = sorted.filter((i) => assignedTo(i, login));
  const taken = sorted.filter((i) => !assignedTo(i, login) && (isDoing(i) || i.assignees?.length));
  const free = sorted.filter((i) => !isDoing(i) && !i.assignees?.length);
  const forOther = (i) => ownerOf(i) && ownerOf(i) !== me;
  const claimable = free.filter((i) => !isIdea(i) && (isTodo(i) || !labelNames(i).some((n) => STAGES.includes(n))) && !forOther(i));
  const ideas = free.filter((i) => isIdea(i) && !isTodo(i) && !forOther(i));
  const others = free.filter((i) => !isIdea(i) && forOther(i));
  return { mine, claimable, taken, ideas, others };
}

export function nextFor(openIssues, login, limit = 5) {
  const { mine, claimable } = triage(openIssues, login);
  const free = claimable.filter((i) => ownerOf(i) || priorityOf(i) === 'high');
  return [...mine, ...free].slice(0, limit);
}

export function formatNext(items, login, { discord = false } = {}) {
  const heading = `Next for ${ownerForLogin(login)?.person ?? login}`;
  if (!items.length) return `${heading}\nNo recommended items right now.`;
  // Leave room for two five-item lists within Discord's 6,000 characters across embeds.
  const clip = (s, max) => discord && s.length > max ? s.slice(0, max - 1) + '…' : s;
  const lines = items.map((i) => {
    const body = i.body?.trim().replace(/\s+/g, ' ') || '(no description)';
    const sentence = body.split(/(?<=[.!?])\s+/, 1)[0];
    const status = assignedTo(i, login) ? ', claimed' : '';
    return `#${i.number} ${clip(i.title, 150)} [${priorityOf(i) ?? 'unrated'}${status}]\n${i.html_url}\n${clip(sentence, 240)}`;
  });
  return [heading, ...lines, `node tools/todo.mjs claim ${items[0].number}`].join('\n\n');
}

export function formatLine(issue) {
  const p = priorityOf(issue);
  const owner = ownerOf(issue);
  const tags = [
    p ? `${PRIORITIES[p].emoji} ${p}` : null,
    isDoing(issue) ? 'doing' : isTodo(issue) ? 'todo' : isIdea(issue) ? 'idea' : null,
    owner ? `for ${owner.person}` : null,
    issue.assignees?.length ? `@${issue.assignees.map((a) => a.login).join(', @')}` : null,
  ].filter(Boolean);
  return `#${String(issue.number).padEnd(4)} ${issue.title}  [${tags.join(' · ')}]`;
}

export function formatList({ mine, claimable, taken, ideas, others }, login, { all = false } = {}) {
  const block = (title, items, empty, max = all ? Infinity : 15) => {
    if (!items.length) return `${title}\n  (${empty})`;
    const shown = items.slice(0, max).map((i) => `  ${formatLine(i)}`);
    if (items.length > max) shown.push(`  ...and ${items.length - max} more (use --all)`);
    return `${title} (${items.length})\n${shown.join('\n')}`;
  };
  const parts = [
    `To-do list for @${login}`,
    block('Claimed by you', mine, 'nothing yet'),
    block('Free to claim (run: node tools/todo.mjs claim <number>)', claimable, 'nothing free'),
    block('Taken by someone else: do not work on these', taken, 'none'),
  ];
  if (all) {
    parts.push(block('Ideas (not planned yet: discuss before building)', ideas, 'none'));
    parts.push(block("Meant for the other person (ask before taking)", others, 'none'));
  } else {
    parts.push(`Plus ${ideas.length} ideas and ${others.length} items meant for the other person: --all shows them.`);
  }
  return parts.join('\n\n');
}

export class ClaimError extends Error {}

/** Claims an issue for `login`, refusing if someone else already has it. */
export async function claim(gh, number, login, { agent, force = false } = {}) {
  const issue = await gh.getIssue(number);
  if (issue.pull_request) throw new ClaimError(`#${number} is a pull request, not a to-do.`);
  if (issue.state === 'closed') throw new ClaimError(`#${number} is closed (done). Reopen it on GitHub first if it needs more work.`);
  const others = (issue.assignees ?? []).filter((a) => a.login.toLowerCase() !== login.toLowerCase());
  if (others.length && !force) {
    throw new ClaimError(`#${number} is already claimed by @${others.map((a) => a.login).join(', @')}. Pick another item, or agree with them first.`);
  }
  const owner = ownerOf(issue);
  if (owner && owner !== ownerForLogin(login) && !force) {
    throw new ClaimError(`#${number} is meant for ${owner.person} (${owner.name}). Ask them first, then rerun with --force.`);
  }
  if (assignedTo(issue, login) && isDoing(issue)) return { issue, already: true };
  await gh.addAssignees(number, [login]);
  const updated = await gh.updateIssue(number, { labels: uniq([...without(labelNames(issue), STAGES), LABELS.doing.name]) });
  await gh.comment(number, `🔨 Claimed by @${login}${agent ? ` (working with ${agent})` : ''}. Branch and PR to follow.`);
  // Someone else may have claimed it in the same second: check again and back off if so.
  const after = await gh.getIssue(number);
  const rivals = (after.assignees ?? []).filter((a) => a.login.toLowerCase() !== login.toLowerCase());
  if (rivals.length && !force) {
    await gh.removeAssignees(number, [login]);
    await gh.comment(number, `↩️ @${login} backed off: @${rivals.map((a) => a.login).join(', @')} claimed this at the same time.`);
    throw new ClaimError(`#${number} was claimed by @${rivals.map((a) => a.login).join(', @')} at the same time. Left it to them.`);
  }
  return { issue: updated, already: false };
}

/** Posts a progress or handoff note; the issue stays claimed. Shows in Discord #activity. */
export const note = (gh, number, login, text) => gh.comment(number, `📝 Progress from @${login}: ${text}`);

/** Gives an item back: unassign, drop `doing`, back to `todo`, with the reason. */
export async function release(gh, number, login, reason) {
  const issue = await gh.getIssue(number);
  await gh.removeAssignees(number, [login]);
  await gh.updateIssue(number, { labels: uniq([...without(labelNames(issue), STAGES), LABELS.todo.name]) });
  await gh.comment(number, `↩️ @${login} gave this back${reason ? `: ${reason}` : '.'} It is free to claim again.`);
}

/** Closes an item as done, with a link to the PR or decision. */
export async function finish(gh, number, login, link) {
  const issue = await gh.getIssue(number);
  await gh.comment(number, `✅ Done by @${login}: ${link}`);
  return gh.updateIssue(number, { state: 'closed', state_reason: 'completed', labels: without(labelNames(issue), [LABELS.doing.name]) });
}

/** Opens a new to-do (or idea), optionally meant for one person. */
export function create(gh, title, { body = '', idea = false, owner = null, priority = null, login } = {}) {
  const labels = [idea ? LABELS.idea.name : LABELS.todo.name];
  if (owner) labels.push(OWNERS[owner].name);
  if (priority) labels.push(PRIORITIES[priority].name);
  return gh.createIssue(title, `${body}${body ? '\n\n' : ''}_Added by @${login} with tools/todo.mjs._`, labels);
}
