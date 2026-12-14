#!/usr/bin/env node
// The project's to-do list (GitHub Issues), for people and AI assistants. Node 22+, no install.
// Auth: GITHUB_TOKEN, or the GitHub CLI if you are logged in (`gh auth login`).
//
//   node tools/todo.mjs next [lucas|marc]     START HERE: what to do first, in order, with the first step
//   node tools/todo.mjs                       what is claimed by you, free to claim, taken
//   node tools/todo.mjs --all                 also ideas and items meant for the other person
//   node tools/todo.mjs show 12               one item with its description and comments
//   node tools/todo.mjs claim 12 [--agent "Codex"] [--force]
//   node tools/todo.mjs note 12 "what changed, what is left"
//   node tools/todo.mjs release 12 "why"      give it back
//   node tools/todo.mjs done 12 "PR #90"      close with a link to the PR or decision
//   node tools/todo.mjs new "Title" [--body "..."] [--idea] [--for lucas|marc] [--priority high|medium|low]
//
// Rules for using it: CLAUDE.md, "Start here". Discord's #board and #activity follow on their own.
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { github } from './discord/src/github.js';
import { QUEUE_FILE, formatNext, loadQueue, nextFor, personFor, personForLogin } from './discord/src/next.js';
import { ClaimError, claim, create, finish, formatLine, formatList, note, release, triage } from './discord/src/todo.js';

const REPO = process.env.GITHUB_REPO || 'Maltenn/SkyblockUltimate';

function token() {
  if (process.env.GITHUB_TOKEN) return process.env.GITHUB_TOKEN;
  try {
    return execFileSync('gh', ['auth', 'token'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
  } catch {
    console.error('No GitHub login found. Run `gh auth login` (GitHub CLI) once, or set GITHUB_TOKEN.');
    process.exit(2);
  }
}

function parse(argv) {
  const flags = {};
  const rest = [];
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (!a.startsWith('--')) rest.push(a);
    else if (['--all', '--force', '--idea'].includes(a)) flags[a.slice(2)] = true;
    else flags[a.slice(2)] = argv[++i];
  }
  return { cmd: rest[0] ?? 'list', args: rest.slice(1), flags };
}

const num = (s) => {
  const n = Number(String(s ?? '').replace(/^#/, ''));
  if (!Number.isInteger(n) || n <= 0) {
    console.error('Give an issue number, like 12 or #12.');
    process.exit(2);
  }
  return n;
};
const need = (text, what) => {
  if (!text) {
    console.error(`Say ${what} in quotes after the number.`);
    process.exit(2);
  }
  return text;
};

const { cmd, args, flags } = parse(process.argv.slice(2));
const gh = github(token(), REPO);
const login = process.env.SBU_GITHUB_LOGIN || (await gh.me()).login;
const url = (n) => `https://github.com/${REPO}/issues/${n}`;

try {
  switch (cmd) {
    case 'next': {
      const person = personFor(args[0]) ?? personForLogin(login);
      if (!person) throw new ClaimError(`No list for @${login}. Use: node tools/todo.mjs next lucas (or marc).`);
      // The queue from this checkout if there is one (it may be newer than main), else from GitHub.
      const local = fileURLToPath(new URL(`../${QUEUE_FILE}`, import.meta.url));
      const queue = existsSync(local) ? JSON.parse(readFileSync(local, 'utf8')) : await loadQueue(gh);
      console.log(formatNext(person, nextFor(person, await gh.openIssues(), queue), REPO));
      break;
    }
    case 'list':
      console.log(formatList(triage(await gh.openIssues(), login), login, { all: !!flags.all }));
      break;
    case 'show': {
      const n = num(args[0]);
      const issue = await gh.getIssue(n);
      const comments = await gh.call('GET', `/repos/${REPO}/issues/${n}/comments?per_page=100`);
      console.log(`${formatLine(issue)}\n${issue.state === 'closed' ? 'CLOSED\n' : ''}${url(n)}\n\n${issue.body ?? '(no description)'}`);
      for (const c of comments) console.log(`\n--- @${c.user.login}, ${c.created_at.slice(0, 16).replace('T', ' ')}\n${c.body}`);
      break;
    }
    case 'claim': {
      const n = num(args[0]);
      const { issue, already } = await claim(gh, n, login, { agent: flags.agent, force: !!flags.force });
      console.log(already ? `You already have #${n}.` : `Claimed #${n}: ${issue.title}\n${url(n)}`);
      console.log('Next: branch from main, do the work, write it down in docs/, open a PR, then `done`.');
      break;
    }
    case 'note':
      await note(gh, num(args[0]), login, need(args[1], 'the note'));
      console.log(`Noted on #${args[0]}.`);
      break;
    case 'release':
      await release(gh, num(args[0]), login, args[1]);
      console.log(`Gave back #${args[0]}; it is free to claim again.`);
      break;
    case 'done':
      await finish(gh, num(args[0]), login, need(args[1], 'the PR link or decision'));
      console.log(`Closed #${args[0]}.`);
      break;
    case 'new': {
      const owner = flags.for ? String(flags.for).toLowerCase() : null;
      if (owner && !['lucas', 'marc'].includes(owner)) throw new ClaimError('--for takes lucas or marc.');
      if (flags.priority && !['high', 'medium', 'low'].includes(flags.priority)) throw new ClaimError('--priority takes high, medium or low.');
      const issue = await create(gh, need(args[0], 'the title'), { body: flags.body, idea: !!flags.idea, owner, priority: flags.priority, login });
      console.log(`Opened #${issue.number}: ${issue.html_url}`);
      break;
    }
    default:
      console.error(`Unknown command "${cmd}". Commands: next, list, show, claim, note, release, done, new. See the top of tools/todo.mjs.`);
      process.exit(2);
  }
} catch (e) {
  if (e instanceof ClaimError) {
    console.error(e.message);
    process.exit(1);
  }
  throw e;
}
