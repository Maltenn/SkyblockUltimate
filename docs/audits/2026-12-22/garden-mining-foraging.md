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

- **Weights:** a menu reading that corrects the farming or mining weight shows as "+N today" and can pass a
  milestone though nothing was farmed. Documented, so left alone. Decision: should corrections count?
- **Contest pace:** with a confirmed Gold the "next" line still counts from the projected bracket.
- **Phantomleaf:** its patterns and sound values have not been seen live.
- **Mining event end:** "Not announced" and the event lengths come from SkyHanni only.
- **Contest alert:** leaving and re-entering the Garden inside the warning window repeats it.
- **Plot borders:** right after a plot teleport the sidebar can still name the old plot, which can be learned
  for the new one for a moment. It corrects itself.
- **Pickaxe ability:** if the tab list says ready before the chat line, the ready alert can come twice.
- **Hunting Box search:** a search result page is told apart from a normal page only by its number, so after a
  search the stock of a fused shard on the same page number can be off until its page is read again.
