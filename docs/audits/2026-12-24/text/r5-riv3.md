# Round 5, riv3: chat, sidebar, net worth, Magical Power, to-dos, warps (2026-12-25)

New text of the thread branch in everyday, social, performance, `api/` and `domain/`, checked against every page and line of
Marc's recordings (replayed through every feature, no errors) and the reference mods.

Fixed 4, label or source corrected 2, still unproven where a player would notice 5 (rows for `unproven.tsv`), hidden reads none
found. The other new text was confirmed; the larger groups are listed under "Proven".

## Fixes

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.filter.order_setup` | Never matched: the game writes `[Bazaar]` before the line, so "Hide Bazaar order lines" hid nothing from orders | recording 2026-12-14, SkyHanni BazaarOrderApi.kt | The tag is optional; three examples |
| `chat.profile_icons.public`, `.channel` | A profile badge between name and colon (`Name ♲: hi`) made the sender unknown: no player tag on Ironman, Bingo and Stranded players | SkyHanni PlayerChatManager.kt (`Name ♲ is holding`; the same badge before a colon is not recorded) | Badges and faction, up to two; test in `PlayerTagsTest` |
| `chat.filter.blocked_actions` | "This menu has been throttled! Please slow down..." stayed | recording 2026-12-14 (22 times) | Line added |
| `AbilityCooldowns.NOT_REDUCED` | A Mage's Wither Shield was timed too short | SkyHanni ItemAbility.kt | Added, with a test |
| `everyday.networth.bag` | Sources named files that do not have the title | recording (Potion Bag), Feesh BaitUtils.kt (Fishing Bag) | "Bait Bag" and page numbers are UNVERIFIED |
| `menu.magical_power.abiphone_contacts` | Only a mod was named | recording 2026-12-14 (`Your contacts: 15/85`) | Source added |

## Proven

- **Senders:** every recorded player and Guild line gives its name; `[NPC]`, `[BOSS]` and system lines give none.
- **Sidebar:** 1,845 recorded sidebars; the server is read in every one with lines, with no false colours or room layouts. The Mineshaft layout and
  the Effigies row are read by SkyHanni (Effigies also by Skyblocker), not recorded.
- **Magical Power:** recorded accessories give 1,283 and 15 contacts add 7: 1,290, the game's own number.
- **Net worth:** Potion Bag, Quiver and Personal Vault pages add their items. Three Hunting Box pages give 68 kinds, the game's count.
  No recorded page shows an essence balance, so that part is not replayed.
- **To-do import:** of SkyHanni's 24 community codes (SkyHanni-REPO) 21 import and 3 are refused with a reason (two read the tab list, one
  repeats hourly). The NEU prefix is the one SkyHanni reads.
- **Warps:** all 38 scroll ids, names and requirements equal NotEnoughUpdates-REPO; every recorded Fast Travel name is known.

## Logic, for others

- `everyday.tab_widgets`: in a lobby, groups of player names become sections without an icon. Older than this branch.
