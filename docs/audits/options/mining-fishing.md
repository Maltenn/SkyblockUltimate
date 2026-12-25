# Mining and fishing: every option of the others (2026-12-25)

Compared one by one against `features/mining` and `features/fishing`: what would somebody who comes from another mod
miss in a feature we already have? Read from their code and our code. Nothing here was checked on Hypixel.

| Mod | Read |
| --- | --- |
| SkyHanni | all of `config/features/mining` and `config/features/fishing`, 348 options |
| Feesh | every settings category, about 220 options |
| Skyblocker | the Mining page and the fishing part of the Helpers page |
| Skysoft | its mining and fishing pages |

Most of it was there already, often as something that works by itself instead of a switch (shaft routes by layout,
hotspots, wormholes, totems, barn timer, Pickobulus, drill fuel).

## Built

1. **Fishing profit reads the sacks** (both). With sacks most loot never reached the inventory and was missing.
2. **Fishing profit knows Feesh's whole loot list**, about 340 items instead of about 50.
3. **Trophy Fish at their fillet, trash gear at the NPC** in the profit (SkyHanni, Feesh).
4. **Choose the creatures of the rare catch alert**, common ones too, or leave one out (Feesh, SkyHanni).
5. **The alert says when it was a Double Hook** (Feesh, SkyHanni).
6. **Bite timer card** (SkyHanni, Feesh). Hidden until added.
7. **Hide repeated Silver**, for Trophy Fish and frogs (SkyHanni).
8. **Alert for every Gold Trophy Fish** (Feesh). Off.
9. **All four tiers, the fillet and how to catch it** under the mouse on the catch line (SkyHanni). The line now also
   keeps Hypixel's colours, which our count had removed.
10. **Double Hook rate** on the Species card (Feesh, SkyHanni).
11. **Odger marked** while fish to fillet are carried (SkyHanni). Ours waits until the fishing is over.
12. **Ascension Rope from the sacks** at the last Cold warning (SkyHanni). Ours follows the level the player set and
    stays quiet when a rope is already in the inventory.
13. **Line to the treasure chest that ends first** (SkyHanni). Ours only with two or more, and blocks hide it.
14. **Metal Detector: seconds per treasure in chat, and stop with all four tools** (SkyHanni). Both off.
15. **Zone names in the Nucleus** (SkyHanni). Off. Ours follow the learned borders and the player's height.
16. **Blocks between two stops of an ordered route** (SkyHanni). Off, only blocks in sight.

## Open: a feature of its own

- ~~Common sea creatures drawn faded (Feesh, SkyHanni).~~ Done: `fishing.quiet_common`, off.
- ~~Names above the items you fished up (Feesh).~~ Done: `fishing.catch_name`.
- ~~Smooth block breaking from the own Mining Speed (Skyblocker).~~ Done: `mining.breakpoints.smooth_cracks`, off. Only the
  crack picture changes.
- Coming mining events of other lobbies (SkyHanni). Needs a server that collects them.
- ~~Lava view on islands other than the Crimson Isle and the Crystal Hollows (SkyHanni).~~ Done for Galatea and the
  private island (2026-12-25). SkyHanni also has Kuudra and the Catacombs, where nobody fishes in lava.
- ~~A key that pauses all trackers at once (Feesh).~~ Done: `everyday.tracker_pause`.

## Open: small

- ~~Categories in the fishing profit (SkyHanni).~~ Done: sums per kind in the details, `fishing.tracker.count_…` leaves one out.
- ~~Hiding the own Chum Bucket (SkyHanni).~~ Done: `fishing.clutter.own_chum`, off.
- ~~A title when a sea creature kills the player (Feesh), and for Worm the Fish (Feesh).~~ Done as small lines in
  `fishing.notices`.
- ~~Share in percent for each of the most caught species (SkyHanni).~~ Done: one row each while the details key is held.

## Not taken

- **Sending catches, deaths or drops to the party by itself.** One press, one message.
- **Boxes around Crystal Nucleus barriers.** The player cannot see barrier blocks.
- **Own text, duration, colour and scale per alert.** Rules, the theme and the HUD editor do that for all alerts.
- **Lines of Hypixel messages to hide, one switch each.** The chat filter has the kinds.
- Options for 1.8, debugging, and counters that only exist to test the mod.
