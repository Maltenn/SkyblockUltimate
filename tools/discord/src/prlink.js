// Every pull request names its issue, so the board and the "next" lists stay true without anyone
// remembering to claim or close by hand. Used by .github/workflows/pr-issue.yml (tools/pr-issue.mjs).
import { LABELS, labelNames } from './github.js';

const CLOSES = /\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s*:?\s+#(\d+)/gi;
const PART = /\b(?:part of|refs?|see|for)\s+#(\d+)/gi;
const NO_ISSUE = /^\s*no issue\s*:\s*\S.{3,}/im;

/** What a PR body says about issues: { closes: [n], partOf: [n], noIssue: bool }. */
export function parseLinks(body = '') {
  const text = body ?? '';
  const nums = (re) => [...new Set([...text.matchAll(re)].map((m) => Number(m[1])))];
  const closes = nums(CLOSES);
  return { closes, partOf: nums(PART).filter((n) => !closes.includes(n)), noIssue: NO_ISSUE.test(text) };
}

export const HELP = [
  'Name the issue this PR works on, in the PR description (not only the title):',
  '- `Closes #12` when merging finishes it (GitHub closes the issue on merge),',
  '- `Part of #12` when it is one step of a bigger item,',
  '- `No issue: <why>` for a tiny fix that needs none.',
  'No issue yet? `node tools/todo.mjs new "Title"` makes one. See CLAUDE.md "Start here".',
].join('\n');

/**
 * Checks a PR and claims its issues for the author: each linked open issue that nobody holds is
 * assigned to the author and labelled `doing`. Returns { ok, messages }.
 */
export async function checkPr(gh, pr, { claim = true } = {}) {
  const links = parseLinks(pr.body);
  const messages = [];
  const all = [...links.closes, ...links.partOf];
  if (!all.length && !links.noIssue) return { ok: false, messages: [`This PR names no issue.\n${HELP}`] };
  if (!all.length) return { ok: true, messages: ['No issue (explained in the description).'] };
  const author = pr.user.login;
  let ok = true;
  for (const n of all) {
    let issue;
    try {
      issue = await gh.getIssue(n);
    } catch {
      ok = false;
      messages.push(`#${n} does not exist.`);
      continue;
    }
    if (issue.pull_request) {
      ok = false;
      messages.push(`#${n} is a pull request, not an issue.`);
      continue;
    }
    const holders = (issue.assignees ?? []).map((a) => a.login);
    if (issue.state === 'closed') {
      messages.push(`#${n} is already closed${links.closes.includes(n) ? '; reopen it if this PR still finishes it' : ''}.`);
      continue;
    }
    if (holders.length && !holders.some((h) => h.toLowerCase() === author.toLowerCase())) {
      messages.push(`#${n} is claimed by @${holders.join(', @')}, not @${author}: agree with them before merging.`);
      continue;
    }
    if (!claim) continue;
    const names = labelNames(issue);
    try {
      if (!holders.length) await gh.addAssignees(n, [author]);
      if (!names.includes(LABELS.doing.name)) {
        await gh.updateIssue(n, { labels: [...names.filter((l) => l !== LABELS.idea.name), LABELS.doing.name] });
      }
      if (!holders.length || !names.includes(LABELS.doing.name)) {
        await gh.comment(n, `🔨 Claimed for @${author} by PR #${pr.number}${links.closes.includes(n) ? ' (closes this on merge)' : ''}.`);
        messages.push(`Claimed #${n} for @${author}.`);
      } else {
        messages.push(`#${n} is @${author}'s and in progress.`);
      }
    } catch (e) {
      // A pull request from a fork runs with a read-only token: the link still counts.
      if (!/ failed: 403 /.test(e.message)) throw e;
      messages.push(`#${n} is linked. This run may not claim it (a pull request from a fork): a maintainer can.`);
    }
  }
  return { ok, messages };
}
