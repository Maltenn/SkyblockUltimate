// Run by .github/workflows/pr-issue.yml on every pull request: fails when the PR names no issue,
// and claims the linked issues for the PR's author. Needs GITHUB_TOKEN, GITHUB_REPOSITORY, PR_NUMBER.
import { appendFileSync } from 'node:fs';
import { github } from './discord/src/github.js';
import { checkPr } from './discord/src/prlink.js';

const { GITHUB_TOKEN, GITHUB_REPOSITORY: repo, PR_NUMBER, GITHUB_STEP_SUMMARY } = process.env;
const gh = github(GITHUB_TOKEN, repo);
const pr = await gh.call('GET', `/repos/${repo}/pulls/${PR_NUMBER}`);
const { ok, messages } = await checkPr(gh, pr, { claim: pr.state === 'open' && !pr.draft });
const text = messages.join('\n');
console.log(text);
if (GITHUB_STEP_SUMMARY) appendFileSync(GITHUB_STEP_SUMMARY, `### Linked issue\n${text}\n`);
if (!ok) {
  console.log(`::error title=Link this PR to its issue::${messages[0].split('\n')[0]}`);
  process.exit(1);
}
