# Round 6, every: PR #1469, everyday, performance, platform, core

One pattern is new (`nametag.npc.click`): confirmed. About 45 texts, commands, ids and particles were read beside it.

| Fixed | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `core/keys/WarpHold` | `/warpforge`, `/savethejerrys`, `/travel <place>` and `/joinkuudra` on a key left a cocooned rare mob behind without the question | SkyHanni TransferCooldown.kt, SkyOcean WeatherAlertSystem.kt, Skyblocker JoinInstanceAutocomplete.java; `/travel` only from the wiki | Added to the commands that leave, with tests |
| `core/keys/WarpHold` | `/warp` alone asked "press again to warp", though it only opens a menu | Fast Travel icon, live recording 2026-12-17: `Also accessible via /warp`, `Click to pick location!` | `/warp` and `/travel` without a place go through |
| `docs/performance.md` | Did not say what happens with nicked players | see below | One line |

**Confirmed**

- `/backpack 1` to `/backpack 18` and `/enderchest 1` to `/enderchest 5` stand in the lore of the Storage menu (recording
  2026-12-14). Skyblocker and Skysoft send the same two, SkyHanni knows Ender Chest pages up to 9. A higher number goes out and
  the server answers. If the server has its own `/b` or `/e`, ours stays out (`AliasHost.declared`).
- `CLICK`: whole name tag on recorded NPCs. 195 recorded places have the NPC's feet 0.25 blocks above it, as the code says.
  `CLICK TO BUY`, `TO VOTE`, `TO JOIN` and `TO OPEN` stand on displays and signs, so leaving them out is right.
- An NPC is no version 4 id: SkyHanni MobFilter.kt, Skysoft SkyBlockMobEntityMatcher.kt, SkyOcean, SBO.
- `Slay the boss!` and `Boss slain!`: recorded sidebar. `dungeon` and `kuudra` go through `Islands.id`.
- Cookie Buff in the tab footer (`12 days, 10 hours`), `Duration: 12d 10h 7m 20s` in slot 51: recorded. `Not active! Obtain
  booster cookies from the community`: SkyHanni TabListReader.kt. Product `BOOSTER_COOKIE`.
- `dye_item`: SkyHanni SkyBlockItemModifierUtils.kt. The ids `DYE_SLUDGE`, `DYE_SPIRIT` and `DYE_SPOOKY`: Skysoft's item list.
  The three particle names exist in 26.4. Which dye sends which particle stays unproven.
- The disconnect question, the click target line and the pack policy compare no game text. New tests hold no real names or balances.

**Still unproven:** the particles of the three dyes (row exists), the footer on the last day of a Cookie, `/b` and `/e` as the server's own
commands. No row of the batch can be dropped.

**Noted for others**

- `RenderLimitHook` counts only version 4 ids as players. Feesh (HidePlayersNearBobber.kt) and SBO (Legion.kt) also count version 1, nicked
  players. So a nicked stranger still covers an NPC. Left as it is: the party list knows real names only, so a nicked party member would vanish.
- `everyday.leave_confirm` learns the end of a run from triggers of the dungeons module. With those features off, Disconnect keeps asking after the run.
- No playtest step names `/18`, `/b 1`, the Cookie reminder, the question before a disconnect or the click target line.
