# Round 6, dun: bug sweep, boss rooms, Melody, run log, Croesus keys

Pull requests #1450, #1459, #1473 and the dungeons part of #1469. Four mods outside `sources/` were read on GitHub for this (NoammAddons,
NoFrills, devonian, DRT; the state of 2026-12-25), because the new patterns name them.

New patterns: 5. Confirmed 3 (`melody_call`, and `crystal_picked` and `maxor_stunned`, both relabelled OBSERVED), fixed 2.
Hidden reads found: 1, fixed. New unproven rows: none.

| Where | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.dungeon.f7.crystals_active`, now `title.dungeon.f7.crystals_active` | "1/2 Energy Crystals are now active!" was awaited in chat. The one mod that reads it reads a subtitle. "Place your crystal" then ended only through the hotbar, and a hotbar read missed left it up for 25 seconds | NoammAddons `F7Titles.kt` (`ClientboundSetSubtitleTextPacket`) | Read from titles; the feature test sends a subtitle |
| `menu.croesus.completed` | Only "... ago" counted as the changing line of a run. DRT also expects a date there; such a run was taken for another run and its key mark came back | DRT `CroesusRunSelectionTest.java`, `CroesusRunSelection.java` (its test string, not a recording) | Any text after `Completed:`; tested through Croesus |
| `chat.dungeon.f7.crystal_picked` | The reference leaves the end of the line open, ours did not | NoammAddons `MaxorsCrystals.kt` | Open end |
| `SpeedrunRoles` | The item name Energy Crystal was compared in the code | NoammAddons `MaxorsCrystals.kt` | `item.dungeon.energy_crystal`, looked for only while you carry one |

**Confirmed.** Every phase line of `BossRoom` (Skyblocker `DungeonSplitsWidget.java`, Odin `SplitsManager.kt`, SkyHanni `DungeonBossApi.kt`). Master
floors use the same lines. "All this, for nothing..." comes on F7 too, as the last line, and opens the dragons on M7 only, as our code has it.
Melody: default wordings of Odin (33%, 67%), NoFrills, NoammAddons and devonian's list all match, in thirds and quarters. Other wordings stay
silent on purpose. Leaps are counted by where players stand; no text is read. Own deaths begin with "You". Locked chest and lever lines: SkyHanni
`DungeonHighlightClickedBlocks.kt`, Odin `SecretClicked.kt`. Croesus: status lines, page title, chest list title, "Already opened!" and the party lines
(Odin, SkyHanni, devonian, NoFrills, DRT). Splits and #1473 changed no text.

**#1450.** The tab's second bank account (`Bank: a / b`) is in our recordings on several islands, SkyHanni names it the personal one, and `...` while loading
stays unknown. Profile modes, Crafted Minions pages (recorded, three pages) and interest lines are as read before. Arachne, SpawnOwners,
Critters, ParkQuests, HollowsLocations, Montezuma, Three Weirdos and the Jerry marker changed only in when or through what they show.

**Drop rows** in `unproven.tsv`: `dungeons.roles` (crystals and Maxor, read live by NoammAddons) and `dungeons.tick_timers` `storm_crushed` (NoammAddons `F7Titles.kt`; the code
says OBSERVED already). In `dungeons.relics` only the places are open: the chat line is in NoammAddons `M7Relics.kt`.

No real names, balances or ids found in the four changes. Tests: `:features:dungeons:test`.
