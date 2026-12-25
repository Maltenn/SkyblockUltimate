// The changes Discord can make to an issue. Shared by the slash commands and the /review menu.
import { LABELS, PRIORITIES, labelNames } from './github.js';
import { plain } from './text.js';

const without = (names, drop) => names.filter((n) => !drop.includes(n));
const uniq = (a) => [...new Set(a)];
const STAGES = [LABELS.idea.name, LABELS.todo.name, LABELS.doing.name];
const PRIORITY_NAMES = Object.values(PRIORITIES).map((p) => p.name);

export const link = (issue) => `[#${issue.number} ${plain(issue.title)}](<${issue.html_url}>)`;

export async function setPriority(gh, number, level) {
  const issue = await gh.getIssue(number);
  const labels = without(labelNames(issue), PRIORITY_NAMES);
  if (level && level !== 'none') labels.push(PRIORITIES[level].name);
  return gh.updateIssue(number, { labels: uniq(labels) });
}

export async function makeTodo(gh, number) {
  const issue = await gh.getIssue(number);
  return gh.updateIssue(number, { labels: uniq([...without(labelNames(issue), STAGES), LABELS.todo.name]) });
}

export async function start(gh, number, user, userMap = {}) {
  const issue = await gh.getIssue(number);
  const holders = (issue.assignees ?? []).map((a) => a.login);
  if (issue.state !== 'closed' && holders.length && !holders.some((h) => h.toLowerCase() === userMap[user.id]?.toLowerCase())) {
    throw new Error(`#${number} is already claimed by ${holders.join(', ')}. Pick another item, or agree with them first.`);
  }
  const patch = { labels: uniq([...without(labelNames(issue), STAGES), LABELS.doing.name]), state: 'open' };
  if (userMap[user.id]) patch.assignees = [userMap[user.id]];
  const updated = await gh.updateIssue(number, patch);
  await gh.comment(number, `🔨 ${user.name} started on this (from Discord).`);
  return updated;
}

export async function done(gh, number, user, note) {
  const issue = await gh.getIssue(number);
  await gh.comment(number, `✅ Done${note ? `: ${note}` : '.'} (${user.name}, from Discord)`);
  return gh.updateIssue(number, { state: 'closed', state_reason: 'completed', labels: without(labelNames(issue), [LABELS.doing.name]) });
}

// Close without doing it. It can be reopened on GitHub at any time.
export async function park(gh, number, user) {
  await gh.comment(number, `💤 Parked by ${user.name} from Discord: not planned for now. Reopen to bring it back.`);
  return gh.updateIssue(number, { state: 'closed', state_reason: 'not_planned' });
}
