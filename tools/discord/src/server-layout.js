// The Discord server layout that scripts/setup-server.mjs builds. Edit here, then re-run the script:
// it only adds what is missing and never deletes channels you made yourself.

export const P = {
  VIEW: 1n << 10n,
  SEND: 1n << 11n,
  REACT: 1n << 6n,
  CREATE_THREADS: 1n << 35n,
  SEND_IN_THREADS: 1n << 38n,
  CONNECT: 1n << 20n,
};

export const ROLES = [
  { key: 'dev', name: 'Developer', color: 0x2ea043, hoist: true, mentionable: true },
  { key: 'tester', name: 'Tester', color: 0x1f6feb, hoist: true, mentionable: true },
];

// Access presets. "everyone" is the @everyone role.
const PUBLIC_READONLY = { everyone: { deny: ['SEND', 'CREATE_THREADS'] }, dev: { allow: ['SEND'] } };
const DEV_ONLY = { everyone: { deny: ['VIEW'] }, dev: { allow: ['VIEW'] } };
const DEV_AND_TESTERS = { everyone: { deny: ['VIEW'] }, dev: { allow: ['VIEW'] }, tester: { allow: ['VIEW'] } };
const FEED = { deny: ['SEND', 'CREATE_THREADS'] }; // webhook-only channels

export const TEXT = 0, VOICE = 2, FORUM = 15;

export const LAYOUT = [
  {
    name: '📌 Start here',
    access: PUBLIC_READONLY,
    channels: [
      { name: 'welcome', topic: 'What this server is and how it works. Read the pinned message.', guide: 'welcome' },
      { name: 'announcements', topic: 'Releases and big news. Developers post, everyone reads.' },
    ],
  },
  {
    name: '💬 Community',
    channels: [
      { name: 'general', topic: 'Anything about the mod or Skyblock.', adopt: true },
      { name: 'off-topic', topic: 'Everything else.' },
      { name: 'Hangout', type: VOICE, adopt: 'General' },
    ],
  },
  {
    name: '🛠️ Development',
    access: DEV_ONLY,
    channels: [
      { name: 'board', topic: 'Live to-do board, updated automatically from GitHub Issues. Read-only.', extra: { everyone: FEED, dev: FEED }, webhook: 'Board' },
      { name: 'activity', topic: 'Every push, pull request and issue on GitHub. Read-only.', extra: { everyone: FEED, dev: FEED }, webhook: 'GitHub' },
      { name: 'dev-chat', topic: 'Day-to-day talk about the code: who is doing what, questions, quick decisions.' },
      { name: 'commands', topic: 'Use /idea /todo /start /done /next /status here. See the pinned cheat sheet.', guide: 'commands' },
      {
        name: 'ideas',
        type: FORUM,
        topic: 'One post per idea, to talk it through. When it is ready, run /idea or /todo inside the post to track it on GitHub.',
        tags: ['Foundation', 'Feature', 'QoL', 'UI / Config', 'Dungeons', 'Slayers', 'Mining', 'Farming', 'Economy', 'Diana / Events', 'Accepted', 'Parked'],
        fallbackTopic: 'Ideas to talk through. When one is ready, run /idea or /todo to track it on GitHub.',
      },
      {
        name: 'plans',
        type: FORUM,
        topic: 'One post per big plan (architecture, roadmap, backend, monetization...). Posted and updated automatically from docs/ on GitHub. Discuss in the post.',
        tags: ['Plan', 'Design', 'Research', 'Business', 'Decided'],
        fallbackTopic: 'Big plans from docs/ on GitHub, posted and updated automatically.',
        webhook: 'Plans',
      },
      {
        name: 'research',
        type: FORUM,
        topic: 'One post per finding: how other mods do something, Hypixel changes, API notes. Write the result into docs/ too.',
        tags: ['SkyHanni', 'Skyblocker', 'SBO', 'Hypixel update', 'API', 'Fabric / MC', 'Performance'],
        fallbackTopic: 'Findings about other mods, Hypixel and the API. Write the result into docs/ too.',
      },
      { name: 'Dev Voice', type: VOICE },
      { name: 'Pair Programming', type: VOICE },
    ],
  },
  {
    name: '🧪 Testing',
    access: DEV_AND_TESTERS,
    channels: [
      { name: 'builds', topic: 'Test builds of the mod. Developers post, testers download.', extra: { everyone: { deny: ['SEND'] }, tester: { deny: ['SEND'] }, dev: { allow: ['SEND'] } } },
      {
        name: 'bug-reports',
        type: FORUM,
        topic: 'One post per bug: what you did, what happened, mod version, and logs or a screenshot.',
        tags: ['Crash', 'Wrong info', 'Visual', 'Performance', 'Config', 'Confirmed', 'Fixed'],
        fallbackTopic: 'Bugs: what you did, what happened, mod version, logs or a screenshot.',
      },
      { name: 'test-feedback', topic: 'How a build feels to play with. Ideas from testers welcome.' },
    ],
  },
];

export const GUIDES = {
  welcome: `# Welcome to Skyblock Ultimate
One client mod for Hypixel SkyBlock, built by two friends (and a couple of Claudes).

**Where things are**
📌 **Start here**: this guide and #announcements.
💬 **Community**: #general, #off-topic, Hangout voice.
🛠️ **Development** (Developers): #board is the live to-do list, #activity is the GitHub feed, #dev-chat for talk, #commands for the bot, #ideas, #plans and #research are forums (one post per topic; #plans fills itself from the docs on GitHub).
🧪 **Testing** (Developers + Testers): #builds, #bug-reports, #test-feedback.

**How work is tracked**
GitHub Issues are the source of truth. Ideas are issues labelled \`idea\`, planned work \`todo\`, work in progress \`doing\`; closing an issue means it is done. #board updates by itself whenever that changes.

**The flow**
1. Got an idea? Open a post in #ideas and talk it through.
2. Worth keeping? Run \`/idea\` (or \`/todo\` if it is planned) in the post.
3. Starting on it? \`/start number\`. Finished? \`/done number note\`.
4. Code goes through a pull request on GitHub; #activity shows it.

Repo: https://github.com/Maltenn/SkyblockUltimate (private). Docs: \`docs/\`, setup of this server: \`docs/discord.md\`.`,
  commands: `# Bot commands
\`/idea title [details]\`: save an idea (GitHub issue labelled idea)
\`/todo title [details]\`: add a to-do
\`/todo from_idea:12\`: turn idea #12 into a to-do
\`/start number\`: mark an issue in progress, and assign you
\`/done number [note]\`: close an issue as done
\`/status\`: show the board here
\`/next\`: what to do first, in order (yours, or \`for:Lucas\` / \`for:Marc\`)

The numbers are GitHub issue numbers; #board lists them. Commands work in any channel, this one just keeps the noise out of #dev-chat.`,
};
