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

/** Why a listing can be reported. Presets only: a report is no place for more free text. */
export const REPORT_REASONS = {
  bad_language: 'Insults, slurs or sexual words',
  contact_details: 'Asks for or shares contact details',
  unsafe_adult: 'Makes a child feel unsafe',
  bullying: 'Bullying or threats',
  scam: 'Scam or real money',
  bad_name: 'Offensive player name',
  voice: 'Behaviour in the voice channel',
  other: 'Something else',
};

/** The lobby (Durable Object) of an activity. */
export const lobby = (env, activity) => env.LOBBIES.get(env.LOBBIES.idFromName(activity));
