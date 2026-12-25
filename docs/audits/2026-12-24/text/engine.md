# Game text audit 2026-12-24: engine

Scope: `domain`, `core`, `platform`, `features/performance`, `features/social`, and every menu title in `MenuTypes`.
Proof: our own recordings first, then the reference mods read from source.

| | |
| --- | --- |
| Listed patterns checked | 41 |
| Confirmed by a recording or a reference mod | 39 |
| Pattern faults fixed (listed or found beside the list) | 3 |
| Relabelled | 1 (`sidebar.guest_title`: UNVERIFIED to OBSERVED) |
| Source could not be confirmed | 1 (`sidebar.combat.magma_bar`) |
| Hidden reads with a fault | 1, fixed |

One of the 41 (`mob.name`) matched the text but lost the boss mark; it is one of the three faults.

## Fixes

| Key or file | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `mob.name`, `MobReader` | `Mob.boss()` needed `☠` or `﴾`. Live slayer tags have neither: `[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤` over `Player1's SLAYER BOSS`. No slayer boss was ever a boss, so the boss card, the Voidgloom, Blaze and Revenant guides, fight times and slayer cleanup stayed off. | recordings 2026-12-14 and 2026-12-17 (over 350 owner lines, no `☠`) | A boss is known by the owner line, by a slayer name with its tier, or by the new `mob.boss_line` (`BOSS`, Arachne). `SLAYER MINIBOSS` is no boss. The old forms still count. |
| `mob.combat.slayer_skull` (combat) | Same missing `☠`: the death of a boss could count as a kill to farm, for "kills left" and the wrong slayer warning. | same recordings, SkyHanni MobFilter.kt | Also matches `X's SLAYER BOSS` and `SLAYER MINIBOSS`. |
| `menu.bazaar_item` | Any title with an arrow was a Bazaar product page: `Stats ➜ Crit Damage`, `Crit Damage ➜ Flat Bonuses`, `Tasks ➜ Core`, `(1/3) Guide ➜ Professional`. The Bazaar tab lit up and Bazaar cards could open there. | menu titles in the recordings; `The Hex ➜ Reforges`, `Core ➜ Bank Upgrades` and others in SkyHanni and Skyblocker | Those first words and endings are excluded. All recorded Bazaar titles still match. |
| `DistancePlan` (performance, hidden read) | The words that keep a far name tag had `☠` but no slayer line. | same recordings | Added `slayer boss` and `slayer miniboss`. |

The tests use the recorded forms. `PatternCatalogTest` now accepts `live recording <date>` as the source of an observed
pattern: text from a recording of ours that is not one of the scrubbed test recordings.

## Menu titles

Every title recorded so far was run through `MenuTypes`. After the fix each one gets the right type or none. Titles without
a recording that a named reference mod reads: Vesuvius, dungeon and Kuudra rewards, Starts With, View Stash, Lift, Network
Relay, Witches Stew, Coral's fish, Island NPCs, Enchanted Clock, Exp Sharing. Seen in our raw recordings, but not in the
scrubbed test recordings, so still labelled OBSERVED: create and manage auctions, effects, quiver, bags, sack, crop
milestones, Chocolate Factory, Catacombs Gate, Ender Chest and backpacks.

## Hidden reads checked without a fault

Sidebar, tab list, boss bar and item card styles, sign and prompt handling, island modes, dungeon map
reads, the whip, tree and axe particle signatures, Stereo Pants, Horsezooka, smooth teleport items, status icons, particle
groups, Discord presence, guard menus, the stash line and the Sludge commission.

## Notes

- `sidebar.combat.magma_bar`: `▎` in the sidebar is credited to SkyHanni `ScoreboardPattern.kt`, which is not in our local
  copy. There only `DamageIndicatorManager.kt` reads `▎`, on a name tag. Label kept, needs a recording. The source of the
  other lines in `MagmaPatterns` is the same file.
- The bare title `The End ➜ Zealot` (Skyblocker, a bestiary page) looks like a Bazaar product. Fixed since: outside the
  Bazaar's own sections a title counts only when the items are a Bazaar page's (Buy Instantly, Go Back "To Bazaar").
- A live Bloodfiend is now a boss too: the slayer card shows "Boss health" with the time left for it instead of its own
  "Health" row, as the card was built to do.
- Slayer cleanup and the special mob marks work with real bosses for the first time. They need a look in a live fight.
