// Creates the idea / todo / doing labels on the repo if they are missing.
import { github, LABELS, PRIORITIES } from '../src/github.js';

const gh = github(process.env.GITHUB_TOKEN, process.env.GITHUB_REPO);
const existing = new Set((await gh.call('GET', `/repos/${process.env.GITHUB_REPO}/labels?per_page=100`)).map((l) => l.name));
for (const { emoji, rank, ...label } of [...Object.values(LABELS), ...Object.values(PRIORITIES)]) {
  if (existing.has(label.name)) console.log(`exists: ${label.name}`);
  else {
    await gh.call('POST', `/repos/${process.env.GITHUB_REPO}/labels`, label);
    console.log(`created: ${label.name}`);
  }
}
