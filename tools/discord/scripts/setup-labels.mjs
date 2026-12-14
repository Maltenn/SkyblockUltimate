// Creates the idea / todo / doing labels on the repo if they are missing.
import { github, LABELS } from '../src/github.js';

const gh = github(process.env.GITHUB_TOKEN, process.env.GITHUB_REPO);
const existing = new Set((await gh.call('GET', `/repos/${process.env.GITHUB_REPO}/labels?per_page=100`)).map((l) => l.name));
for (const label of Object.values(LABELS)) {
  if (existing.has(label.name)) console.log(`exists: ${label.name}`);
  else {
    await gh.call('POST', `/repos/${process.env.GITHUB_REPO}/labels`, label);
    console.log(`created: ${label.name}`);
  }
}
