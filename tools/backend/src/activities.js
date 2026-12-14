// What the party finder lists (docs/backend.md §7). Dungeons and Kuudra keep using Hypixel's own
// Party Finder; the mod links to it instead of copying it. Carries are their own type.

export const ACTIVITIES = {
  slayer: 'Slayer bosses',
  diana: 'Diana (Mythological Ritual)',
  fishing: 'Fishing and sea creatures',
  mining: 'Mining events and commissions',
  garden: 'Garden and farming',
  rift: 'The Rift',
  carries: 'Carries',
  other: 'Anything else',
};

/** Preset tags, preferred over free text. */
export const TAGS = ['chill', 'fast', 'learning', 'experienced', 'new_players', 'voice', 'no_mic_ok', 'afk_ok'];

export const isActivity = (a) => typeof a === 'string' && Object.hasOwn(ACTIVITIES, a);
