// The /review menu: walk through open ideas and to-dos one card at a time and act on each with
// buttons (priority, make to-do, start, done, park). Only the person who opened it sees it.
import { LABELS, PRIORITIES, labelNames, priorityOf, priorityRank } from './github.js';
import { setPriority, makeTodo, start, done, park } from './actions.js';

export const FILTERS = {
  all: 'Everything open',
  idea: 'Ideas',
  todo: 'To do',
  doing: 'In progress',
  unrated: 'No priority yet',
};

const ROW = 1, BUTTON = 2, SELECT = 3;
const SECONDARY = 2, SUCCESS = 3, DANGER = 4, PRIMARY = 1;

const stageOf = (issue) => {
  const n = labelNames(issue);
  return n.includes(LABELS.doing.name) ? 'doing' : n.includes(LABELS.todo.name) ? 'todo' : n.includes(LABELS.idea.name) ? 'idea' : 'todo';
};
const STAGE_ORDER = { doing: 0, todo: 1, idea: 2 };
const STAGE_TEXT = { doing: '🔨 In progress', todo: '📋 To do', idea: '💡 Idea' };

export function filterIssues(open, filter) {
  const list = open.filter((i) =>
    filter === 'all' ? true : filter === 'unrated' ? !priorityOf(i) : stageOf(i) === filter);
  return list.sort((a, b) =>
    (filter === 'all' ? STAGE_ORDER[stageOf(a)] - STAGE_ORDER[stageOf(b)] : 0) ||
    priorityRank(a) - priorityRank(b) ||
    a.number - b.number);
}

const id = (action, filter, index, number = 0) => `rv|${action}|${filter}|${index}|${number}`;

function cleanBody(body) {
  const text = (body ?? '').replace(/\n*_Added from Discord by .*?_\s*$/s, '').trim();
  if (!text) return '_No description._';
  return text.length > 700 ? text.slice(0, 697) + '...' : text;
}

export function renderReview(open, filter = 'all', index = 0, notice = '') {
  const list = filterIssues(open, filter);
  const i = Math.max(0, Math.min(index, list.length - 1));
  const filterRow = {
    type: ROW,
    components: [{
      type: SELECT,
      custom_id: id('filter', filter, 0),
      options: Object.entries(FILTERS).map(([value, label]) => ({
        label: `${label} (${filterIssues(open, value).length})`, value, default: value === filter,
      })),
    }],
  };
  if (!list.length) {
    return { content: `${notice ? notice + '\n' : ''}Nothing in **${FILTERS[filter]}**. Pick another list below.`, embeds: [], components: [filterRow] };
  }
  const issue = list[i];
  const n = issue.number;
  const prio = priorityOf(issue);
  const stage = stageOf(issue);
  const pButton = (level) => ({
    type: BUTTON, style: prio === level ? SUCCESS : SECONDARY,
    label: level[0].toUpperCase() + level.slice(1), emoji: { name: PRIORITIES[level].emoji },
    custom_id: id(`p-${level}`, filter, i, n),
  });
  return {
    content: notice,
    embeds: [{
      title: `#${n} ${issue.title}`.slice(0, 256),
      url: issue.html_url,
      description: cleanBody(issue.body),
      color: prio ? parseInt(PRIORITIES[prio].color, 16) : 0x8b949e,
      fields: [
        { name: 'Stage', value: STAGE_TEXT[stage], inline: true },
        { name: 'Priority', value: prio ? `${PRIORITIES[prio].emoji} ${prio}` : '⚪ not set', inline: true },
        { name: 'Assigned', value: issue.assignees?.length ? issue.assignees.map((a) => a.login).join(', ') : 'nobody', inline: true },
      ],
      footer: { text: `${i + 1} of ${list.length} · ${FILTERS[filter]} · sorted by priority` },
    }],
    components: [
      filterRow,
      {
        type: ROW,
        components: [
          { type: BUTTON, style: SECONDARY, label: 'Previous', emoji: { name: '◀️' }, custom_id: id('nav', filter, i - 1, 1), disabled: i === 0 },
          { type: BUTTON, style: SECONDARY, label: 'Next', emoji: { name: '▶️' }, custom_id: id('nav', filter, i + 1, 2), disabled: i >= list.length - 1 },
          { type: BUTTON, style: SECONDARY, label: 'Refresh', emoji: { name: '🔄' }, custom_id: id('nav', filter, i, 3) },
        ],
      },
      {
        type: ROW,
        components: [pButton('high'), pButton('medium'), pButton('low'),
          { type: BUTTON, style: SECONDARY, label: 'Clear', emoji: { name: '⚪' }, custom_id: id('p-none', filter, i, n), disabled: !prio }],
      },
      {
        type: ROW,
        components: [
          { type: BUTTON, style: PRIMARY, label: 'Make to-do', emoji: { name: '📋' }, custom_id: id('todo', filter, i, n), disabled: stage !== 'idea' },
          { type: BUTTON, style: PRIMARY, label: 'Start', emoji: { name: '🔨' }, custom_id: id('start', filter, i, n), disabled: stage === 'doing' },
          { type: BUTTON, style: SUCCESS, label: 'Done', emoji: { name: '✅' }, custom_id: id('done', filter, i, n) },
          { type: BUTTON, style: DANGER, label: 'Park', emoji: { name: '💤' }, custom_id: id('park', filter, i, n) },
        ],
      },
    ],
  };
}

// A button press or list pick on the review card. Returns the updated card.
export async function handleReview(interaction, gh, user, userMap) {
  const [, action, filterIn, indexIn, numIn] = interaction.data.custom_id.split('|');
  let filter = FILTERS[filterIn] ? filterIn : 'all';
  let index = Number(indexIn) || 0;
  const n = Number(numIn);
  let notice = '';
  if (action === 'filter') {
    filter = FILTERS[interaction.data.values?.[0]] ? interaction.data.values[0] : 'all';
    index = 0;
  } else if (action.startsWith('p-')) {
    const level = action.slice(2);
    await setPriority(gh, n, level);
    notice = level === 'none' ? `⚪ Cleared the priority of #${n}.` : `${PRIORITIES[level].emoji} #${n} is now **${level}** priority.`;
  } else if (action === 'todo') {
    await makeTodo(gh, n);
    notice = `📋 #${n} is now a to-do.`;
  } else if (action === 'start') {
    await start(gh, n, user, userMap);
    notice = `🔨 You're on #${n}.`;
  } else if (action === 'done') {
    await done(gh, n, user);
    notice = `✅ Closed #${n} as done.`;
  } else if (action === 'park') {
    await park(gh, n, user);
    notice = `💤 Parked #${n}. Reopen it on GitHub to bring it back.`;
  }
  // Fetch after the change so the card shows the new state. The current card may have left the
  // list (done, parked, promoted out of "Ideas"); the same index then shows the next one.
  const open = await gh.openIssues();
  if (action !== 'nav' && action !== 'filter') {
    const pos = filterIssues(open, filter).findIndex((i) => i.number === n);
    if (pos >= 0) index = pos; // keep showing the card that was just changed
  }
  return renderReview(open, filter, index, notice);
}
