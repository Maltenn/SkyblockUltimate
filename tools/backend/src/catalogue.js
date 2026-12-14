// The cosmetics the server knows (docs/backend.md §6). Placeholder items until the art is decided
// (decision 2.6); later this moves to a signed manifest in SkyblockUltimate-Data with assets on R2.
//
// unlock:
//   free     everyone may equip it
//   granted  only after a server-side grant (/v1/admin/unlocks): confirmed quests, events,
//            supporter items. Nothing a client merely reports unlocks anything (decision 6.2).
//
// Never a cape or cape-like item for sale (Minecraft Usage Guidelines); capes here are earned only.

export const SLOTS = ['cape', 'back', 'hat', 'name_color', 'hud_theme', 'badge'];

/** @type {{id: string, slot: string, unlock: 'free' | 'granted', name: string}[]} */
export const COSMETICS = [
  { id: 'name_color.gold', slot: 'name_color', unlock: 'free', name: 'Gold name' },
  { id: 'name_color.aqua', slot: 'name_color', unlock: 'free', name: 'Aqua name' },
  { id: 'hud_theme.night', slot: 'hud_theme', unlock: 'free', name: 'Night HUD theme' },
  { id: 'hat.party_hat', slot: 'hat', unlock: 'granted', name: 'Party hat' },
  { id: 'back.ghost_lantern', slot: 'back', unlock: 'granted', name: 'Ghost lantern' },
  { id: 'cape.founder', slot: 'cape', unlock: 'granted', name: 'Founder cape (earned, never sold)' },
  { id: 'badge.supporter', slot: 'badge', unlock: 'granted', name: 'Supporter badge' },
];

const BY_ID = new Map(COSMETICS.map((c) => [c.id, c]));

export const cosmetic = (id) => BY_ID.get(id);
