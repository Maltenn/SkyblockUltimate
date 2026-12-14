// Slash command definitions, registered once with scripts/register-commands.mjs.
const STRING = 3, INTEGER = 4;

export const COMMANDS = [
  {
    name: 'idea',
    description: 'Save an idea as a GitHub issue (label: idea)',
    options: [
      { type: STRING, name: 'title', description: 'Short title', required: true, max_length: 200 },
      { type: STRING, name: 'details', description: 'More detail (optional)', required: false, max_length: 1500 },
    ],
  },
  {
    name: 'todo',
    description: 'Add a to-do, or promote an idea to a to-do',
    options: [
      { type: STRING, name: 'title', description: 'Short title for a new to-do', required: false, max_length: 200 },
      { type: STRING, name: 'details', description: 'More detail (optional)', required: false, max_length: 1500 },
      { type: INTEGER, name: 'from_idea', description: 'Issue number of an idea to turn into a to-do', required: false, min_value: 1 },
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
  { name: 'status', description: 'Show the current board: in progress, to do, ideas, done this week' },
];
