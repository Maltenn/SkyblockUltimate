// Slash command definitions, registered once with scripts/register-commands.mjs.
import { OWNERS } from './github.js';
const STRING = 3, INTEGER = 4;

const PRIORITY = {
  type: STRING, name: 'priority', description: 'How important it is', required: false,
  choices: [
    { name: '🔴 High', value: 'high' },
    { name: '🟡 Medium', value: 'medium' },
    { name: '🟢 Low', value: 'low' },
  ],
};

export const COMMANDS = [
  {
    name: 'next',
    description: 'Show recommended work in order, privately',
    options: [{
      type: STRING, name: 'who', description: 'Whose list to show', required: false,
      choices: Object.entries(OWNERS).map(([value, owner]) => ({ name: owner.person, value })),
    }],
  },
  {
    name: 'idea',
    description: 'Save an idea as a GitHub issue (label: idea)',
    options: [
      { type: STRING, name: 'title', description: 'Short title', required: true, max_length: 200 },
      { type: STRING, name: 'details', description: 'More detail (optional)', required: false, max_length: 1500 },
      PRIORITY,
    ],
  },
  {
    name: 'todo',
    description: 'Add a to-do, or promote an idea to a to-do',
    options: [
      { type: STRING, name: 'title', description: 'Short title for a new to-do', required: false, max_length: 200 },
      { type: STRING, name: 'details', description: 'More detail (optional)', required: false, max_length: 1500 },
      { type: INTEGER, name: 'from_idea', description: 'Issue number of an idea to turn into a to-do', required: false, min_value: 1 },
      PRIORITY,
    ],
  },
  {
    name: 'start',
    description: 'Mark an issue as in progress (and assign you, if mapped)',
    options: [{ type: INTEGER, name: 'number', description: 'Issue number', required: true, min_value: 1 }],
  },
  {
    name: 'done',
    description: 'Close an issue as done',
    options: [
      { type: INTEGER, name: 'number', description: 'Issue number', required: true, min_value: 1 },
      { type: STRING, name: 'note', description: 'What was done (optional)', required: false, max_length: 1500 },
    ],
  },
  {
    name: 'priority',
    description: 'Set how important an issue is',
    options: [
      { type: INTEGER, name: 'number', description: 'Issue number', required: true, min_value: 1 },
      { ...PRIORITY, required: true, choices: [...PRIORITY.choices, { name: '⚪ Clear', value: 'none' }] },
    ],
  },
  {
    name: 'review',
    description: 'Go through ideas and to-dos one by one: set priority, promote, start, finish',
    options: [{
      type: STRING, name: 'list', description: 'Which list to start with', required: false,
      choices: [
        { name: 'Everything open', value: 'all' },
        { name: 'Ideas', value: 'idea' },
        { name: 'To do', value: 'todo' },
        { name: 'In progress', value: 'doing' },
        { name: 'No priority yet', value: 'unrated' },
      ],
    }],
  },
  { name: 'status', description: 'Show the current board: in progress, to do, ideas, done this week' },
];
