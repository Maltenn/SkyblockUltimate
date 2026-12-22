# Bug hunt, 2026-12-22: garden, mining, foraging

The feature classes of the three modules were read, newest features first. Every fix has a test that
fails without it. Nothing here was checked on the live server.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `garden.phantomleaf` | Drums heard while walking moved or ruled out the wrong spots | Only a second drum heard at the same place narrows the search (SkyHanni `PhantomleafSolver.kt`) |
| `garden.fortune` | The live Farming Fortune total expired after 30 s when the tab list did not change | The Stats widget is read again before it expires |
| `garden.composter_cost` | The low and at-a-loss warnings came again on every visit to the Garden | Once per refill, remembered per profile |
| `mining.forge` | Slots were saved for all profiles together, so another profile's items showed and alerted | Saved per profile; old slots go to the first profile seen |
| `mining.events` | An event stayed on the panel when its ENDED chat line was missed (server change, mineshaft trip) | The tab list ("Not announced" or another event) or the event's own length ends it (SkyHanni `MiningEventsApi.kt`) |
| `mining.nucleus` | Every trip back into the Crystal Hollows announced crystals found earlier, with the "All five crystals" alert | The first tab reading of a lobby is taken over silently |
| `foraging.hotf` | The rounded tab balance (17.5k) after the exact one from the menu counted as spending and sent `hotf_upgrade_affordable` again | An exact balance stays until the tab shows a real change |
| `foraging.fusion`, `foraging.attributes` | Reading any Hunting Box page forgot what was fused or syphoned from the other pages, so their stock jumped back | Only shards on the page just read start fresh |

## Checked, nothing to fix

- **Garden:** DNA Analyzer, farming weight, mouse lock, contests and medal pace, visitors, stock and log,
  pests, sprays, bait and vacuum, crop milestones and rates, Crop Fever and Harvest Feast, composter
  upgrades, Greenhouse, shops, farm guide, start and lane, rare crops, plots.
- **Mining:** weight, Hollows locations and map, Tunnels map, mineshaft marks, Pickobulus, veins,
  commissions and route, powder, ability, cold, Sky Mall, dailies, Mineshaft pity, scrap, Scatha,
  goblins, gem, corpse, fossil and Nucleus profit, chests, HotM and its costs, compass, Metal Detector,
  Fetchur, Puzzler, Flowstate, breakpoints, spread map, precision, zone borders.
- **Foraging:** clean trees, Terracotta, Park quests, wood rates, tree progress, Sweep, Throwing Axe,
  Hunting Box, shards, lasso, honeyhives, beacon, critters, capsules, Safari, Desert Temple, Queen Ant,
  plants, Floor Drops, Invisibugs, phantoms, Huntrap guard.

Pattern files were only read where a feature raised a question; the 2026-12-21 audit covers them.

## Needs a live check or a decision

- **Contest pace:** with a confirmed Gold the "next" line still counts from the projected bracket.
- **Phantomleaf:** its patterns and sound values have not been seen live.
- **Mining event end:** "Not announced" and the event lengths come from SkyHanni only.
- **Plot borders:** right after a plot teleport the sidebar can still name the old plot, which can be learned
  for the new one for a moment. It corrects itself.

## Second pass: warps

A warp is a new connection: every feature starts again and the profile is unknown for a moment. Each
feature class of the three modules was checked for what must survive that. Every fix has a test that
fails without it. Kept state goes when another profile arrives or the feature is turned off.

| Where | What was wrong | Now |
| --- | --- | --- |
| `garden.visitor_stock` | The shopping list was gone in the Hub, where you buy the items | The list comes along; the first inventory and sack readings after a warp raise no alert |
| `garden.visitor_world` | A rare reward already announced was announced again after every return | Once while that visitor waits |
| `garden.contest` | Coming back inside the warning window repeated the contest warning | Once per contest |
| `garden.pests` | Trap alerts came again on every return | Once until the trap changes |
| `garden.vacuum` | The "ready" notice came again on every return | Once until the vacuum is used |
| `garden.sprays` | A tab list read before the profile repeated the "ends in" warning | Waits for the profile (15 s at most) and its saved warning |
| `garden.composter_cost` | The same, for the low and at-a-loss warnings | Once per refill, also with an early tab list |
| `garden.crop_fever` | A trip away ended the session and its summary | The session goes on; time away does not count |
| `garden.pest_finder` | The plot grid learned from the menu was forgotten | Kept until another profile arrives |
| `garden.weight`, `mining.weight` | A menu correcting the score showed as "+N today" and could pass a milestone | A correction is no gain and no milestone. This was documented behaviour; the docs are changed |
| `mining.forge` | A tab list read before the profile repeated "X ready" | Waits for the profile (15 s at most) and its saved slots |
| `mining.ability` | Chat and tab list could both send the ready alert | Once per use |
| `mining.goblins` | `raids_session` went back to zero | Kept for the session |
| `mining.gem_profit` | With a powder price set, the session's powder fired its coin milestones again | Only newly mined powder does |
| `foraging.queen_ant` | Anthill and queen counts went back to zero (the docs said "on activation") | Kept for the session; the docs are changed |
| `foraging.hotf` | "Upgrade affordable" came again at the first balance reading | Once, until Whispers are spent, the tree is reset or another upgrade is next |
| `foraging.fusion` | The session went back to zero | Kept for the session |
| `foraging.hunting_box` | A search result page was confused with the normal page of that number (not a warp fault) | Search results have a page of their own |

**Checked, nothing to fix:** the sessions of pest, corpse, fossil, Nucleus and gemstone profit, rare
crops, shards, scrap, Mineshafts and treasure chests live in the tracker and survive a warp. Hollows
places, crystals and the explored map survive per lobby. All other feature classes were read too.

**Needs a live check or a decision**

- **Pickaxe ability:** without the tab widget the countdown is lost at a warp. We do not know if the
  server keeps the cooldown.
- **Goblin Raid:** returning from a mineshaft during a raid can show its start and bonus titles again. We do
  not know if another Dwarven Mines server has the same raid.
- **Nucleus run:** a warp in the middle of a run loses that run's clock and costs.
- **Sweep:** the low Sweep warning (off by default) comes once per visit. A test expects that.
- **Honeyhives:** the reminder can come again after a warp, at most every five minutes.
- **Floor Drops, Huntrap guard:** counts start again at a warp. Documented for Floor Drops.
- **Forge after a restart:** if the tab list comes before the profile, "ready" can be said once more.
