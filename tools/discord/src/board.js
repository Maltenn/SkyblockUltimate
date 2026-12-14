// Builds the "live board" Discord message from the repo's GitHub Issues.
// Used by the GitHub Action (scripts/update-board.mjs) and by the /status command.

import { OWNERS, PRIORITIES, labelNames, priorityOf, priorityRank } from './github.js';
import { discordNext, loadQueue, nextFor } from './next.js';

const MAX_PER_SECTION = 12;

function line(issue) {
  const owner = Object.values(OWNERS).find((o) => labelNames(issue).includes(o.name));
  const who = issue.assignees?.length
    ? ` · ${issue.assignees.map((a) => a.login).join(', ')}`
    : owner ? ` · for ${owner.person}` : '';
  const title = issue.title.length > 80 ? issue.title.slice(0, 77) + '...' : issue.title;
  const p = priorityOf(issue);
  return `${p ? PRIORITIES[p].emoji + ' ' : ''}[#${issue.number}](${issue.html_url}) ${title}${who}`;
}

function section(title, items, empty) {
  if (!items.length) return `**${title}**\n_${empty}_`;
  const shown = items.slice(0, MAX_PER_SECTION).map(line);
  const more = items.length > MAX_PER_SECTION ? `\n_...and ${items.length - MAX_PER_SECTION} more_` : '';
  return `**${title}** (${items.length})\n${shown.join('\n')}${more}`;
}

const has = (issue, label) => issue.labels.some((l) => (typeof l === 'string' ? l : l.name) === label);

export function sortIssues(openIn) {
  const open = [...openIn].sort((a, b) => priorityRank(a) - priorityRank(b) || a.number - b.number);
  const doing = open.filter((i) => has(i, 'doing'));
  const todo = open.filter((i) => !has(i, 'doing') && has(i, 'todo'));
  const ideas = open.filter((i) => !has(i, 'doing') && !has(i, 'todo') && has(i, 'idea'));
  const other = open.filter((i) => !has(i, 'doing') && !has(i, 'todo') && !has(i, 'idea'));
  return { doing, todo, ideas, other };
}

export async function buildBoard(gh, repo, now = new Date()) {
  const weekAgo = new Date(now.getTime() - 7 * 24 * 3600 * 1000).toISOString();
  const [open, done, commits, queue] = await Promise.all([gh.openIssues(), gh.closedSince(weekAgo), gh.recentCommits(5), loadQueue(gh)]);
  return renderBoard({ open, done, commits, repo, now, queue });
}

export function renderBoard({ open, done, commits, repo, now = new Date(), queue = null }) {
  const { doing, todo, ideas, other } = sortIssues(open);
  const nextUp = queue
    ? Object.values(OWNERS).map((p) => `__${p.person}__\n${discordNext(p, nextFor(p, open, queue, { anyone: 0 }), { max: 3 })}`)
    : [];
  const parts = [
    ...(nextUp.length ? [`**👉 Next up** (full list: \`/next\`)\n${nextUp.join('\n')}`] : []),
    section('🔨 In progress', doing, 'Nothing in progress. Use /start <number>.'),
    section('📋 To do', [...todo, ...other], 'Nothing planned. Add one with /todo.'),
    section('💡 Ideas', ideas, 'No open ideas. Add one with /idea.'),
    section('✅ Done this week', done, 'Nothing closed in the last 7 days.'),
  ];
  if (commits?.length) {
    const c = commits.map((x) => {
      const msg = x.commit.message.split('\n')[0];
      return `[\`${x.sha.slice(0, 7)}\`](${x.html_url}) ${msg.length > 70 ? msg.slice(0, 67) + '...' : msg} · ${x.commit.author.name}`;
    });
    parts.push(`**🧾 Latest commits on main**\n${c.join('\n')}`);
  }
  let description = parts.join('\n\n');
  if (description.length > 4000) description = description.slice(0, 3990) + '\n...';
  return {
    embeds: [
      {
        title: '📌 Skyblock Ultimate board',
        url: `https://github.com/${repo}/issues`,
        description,
        color: 0x2ea043,
        footer: { text: '🔴 high · 🟡 medium · 🟢 low · /review to sort through it · updates automatically' },
        timestamp: now.toISOString(),
      },
    ],
    allowed_mentions: { parse: [] },
  };
}
