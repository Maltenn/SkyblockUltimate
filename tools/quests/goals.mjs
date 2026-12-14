// The fixed list of quest goal types: what Lucas can put in the sheet's "goal" column, what the
// "target" and "amount" columns mean for each, and how the mod can confirm it (proof).
//
// proof:
//   state  the game shows the current state, so progress made before the mod was installed counts
//          (menu: true means the player has to open that menu once)
//   live   the mod only sees it when it happens, so it counts from install on
//   self   nothing the game shows confirms it; the player ticks it. Never counts for cosmetic
//          progression (decision 6.2)
//
// docs/progression/quest-sheet.md and docs/progression/provable-quests.md describe every type;
// a test checks that both list all of them.

export const SKILLS = [
  'combat', 'farming', 'fishing', 'mining', 'foraging', 'enchanting', 'alchemy', 'carpentry',
  'taming', 'hunting', 'runecrafting', 'social',
];

export const SLAYERS = {
  zombie: ['revenant', 'revenant horror'],
  spider: ['tarantula', 'tarantula broodfather'],
  wolf: ['sven', 'sven packmaster'],
  enderman: ['voidgloom', 'voidgloom seraph'],
  blaze: ['inferno', 'inferno demonlord'],
  vampire: ['riftstalker', 'riftstalker bloodfiend'],
};

/** Values the mod already reads (docs/game-state.md), plus menu-read ones marked as such. */
export const VALUES = {
  purse: 'sidebar', bits: 'sidebar', copper: 'sidebar', motes: 'sidebar', north_stars: 'sidebar',
  gems: 'tab list', bank: 'tab list', magical_power: 'Accessory Bag menu',
  mage_reputation: 'tab list (Crimson Isle)', barbarian_reputation: 'tab list (Crimson Isle)',
};

export const MUSEUM_CATEGORIES = ['any', 'weapons', 'armor_sets', 'rarities'];

/**
 * target.kind says how the target is checked and normalised (see targets.mjs); null means the
 * goal has no target. amount.what is the meaning shown in docs and errors.
 */
export const GOALS = {
  skill_level: {
    target: { kind: 'skill' }, amount: { what: 'skill level' },
    proof: 'state', menu: true,
    source: 'Your Skills menu (or the tab list Skills widget, if the player shows it); level-ups live from chat',
  },
  collection_tier: {
    target: { kind: 'item' }, amount: { what: 'collection tier' },
    proof: 'state', menu: true,
    source: 'Collections menu, per category and per item (Progress to ... lore)',
  },
  skyblock_level: {
    target: null, amount: { what: 'SkyBlock level' },
    proof: 'state', menu: false,
    source: 'Tab list "SB Level: [n]" (always shown, verified)',
  },
  catacombs_level: {
    target: null, amount: { what: 'Catacombs level' },
    proof: 'state', menu: true,
    source: 'Your Skills menu (Dungeoneering) or Mort menus; tab list in the Dungeon Hub',
  },
  slayer_level: {
    target: { kind: 'slayer' }, amount: { what: 'slayer level' },
    proof: 'state', menu: true,
    source: 'Slayer menu at Maddox (or the Batphone), one item per slayer with its level',
  },
  slayer_boss: {
    target: { kind: 'slayer' }, amount: { what: 'boss tier (I = 1)' },
    proof: 'state', menu: true,
    source: 'Slayer menu lore lists boss kills per tier (unverified); live from the "SLAYER QUEST COMPLETE" chat',
  },
  dungeon_floor: {
    target: { kind: 'floor' }, amount: { what: 'completions', default: 1 },
    proof: 'state', menu: true,
    source: 'Catacombs menus (Mort, Party Finder) show completions per floor (unverified); live from the end-of-run chat',
  },
  hotm_tier: {
    target: null, amount: { what: 'Heart of the Mountain tier' },
    proof: 'state', menu: true,
    source: 'Heart of the Mountain menu',
  },
  garden_level: {
    target: null, amount: { what: 'Garden level' },
    proof: 'state', menu: true,
    source: 'Garden Desk menu, Garden tab widget on the Garden (unverified)',
  },
  fairy_souls: {
    target: null, amount: { what: 'Fairy Souls found' },
    proof: 'state', menu: false,
    source: 'Tab list "Fairy Souls: n/267" (verified)',
  },
  museum_donations: {
    target: { kind: 'museum', optional: true }, amount: { what: 'items donated' },
    proof: 'state', menu: true,
    source: 'Your Museum menu, donated count per category',
  },
  bestiary_tier: {
    target: { kind: 'id' }, amount: { what: 'family tier' },
    proof: 'state', menu: true,
    source: 'Bestiary menu, per area and family',
  },
  minion_craft: {
    target: { kind: 'id' }, amount: { what: 'minion tier (I = 1)' },
    proof: 'state', menu: true,
    source: 'Crafted Minions menu',
  },
  unlock_warp: {
    target: { kind: 'warp' }, amount: null,
    proof: 'state', menu: true,
    source: 'Fast Travel menu shows which warps are unlocked',
  },
  value_at_least: {
    target: { kind: 'value' }, amount: { what: 'minimum value' },
    proof: 'state', menu: false,
    source: 'Sidebar or tab list value (current value only: spending it later does not undo the quest)',
  },
  obtain_item: {
    target: { kind: 'item' }, amount: { what: 'how many', default: 1 },
    proof: 'state', menu: false,
    source: 'Inventory, armour, equipment, open storage and Museum; only items the player still has',
  },
  kill_mob: {
    target: { kind: 'id' }, amount: { what: 'kills' },
    proof: 'live', menu: false,
    source: 'Counted while playing (kill attribution, Bestiary deltas). Prefer bestiary_tier, which counts past kills',
  },
  kill_boss: {
    target: { kind: 'id' }, amount: { what: 'kills', default: 1 },
    proof: 'live', menu: false,
    source: 'Boss chat and loot messages while playing (dragons, Arachne, Kuudra, Magma Boss ...)',
  },
  visit_area: {
    target: { kind: 'island' }, amount: null,
    proof: 'live', menu: false,
    source: 'Hypixel Mod API location plus sidebar area; cheap to repeat, so a returning player just goes there',
  },
  talk_npc: {
    target: { kind: 'id' }, amount: null,
    proof: 'live', menu: false,
    source: '"[NPC] Name:" chat when the player talks to the NPC; can be repeated for most NPCs',
  },
  chat_event: {
    target: { kind: 'pattern' }, amount: { what: 'times', default: 1 },
    proof: 'live', menu: false,
    source: 'A keyed chat pattern from the pattern catalogue (for example a commission or a trophy fish)',
  },
  manual: {
    target: null, amount: null,
    proof: 'self', menu: false,
    source: 'The player ticks it; nothing in the game confirms it',
  },
};

export const GOAL_IDS = Object.keys(GOALS);
