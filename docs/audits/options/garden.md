# Garden options compared with the rivals (2026-12-25)

Every option of the rivals' Garden settings was held against our code. The question was what somebody who
moves over would miss in a feature we already have. Nothing below was checked on the live server.

| Rival | Options compared |
| --- | --- |
| SkyHanni, `config/features/garden` with all subfolders | 487 |
| Skyblocker, `FarmingCategory` | about 14 |
| Skysoft, `FarmingFeatureConfig` | about 17 |

About half of SkyHanni's list is text layout, colours, sounds, one number per crop, or rank goals.

## Built

1. **Best crop by coins per hour**, from your own pace and what came along with it. A click on the panel title
   goes through the three orders. SkyHanni needs its separate Money per Hour list for this.
2. **Crop Milestones menu:** crops and time left to tier 46 under each crop, and the average tier.
3. **Mooshroom Cow:** the next Mushroom tier beside the crop you farm.
4. **Visitor queue:** when it is full, when the next visitor waits behind a full queue, one quiet line then.
5. **Visitor offers:** time to farm the request yourself (also through crafting) and what you pay per Brass.
6. **Composter inputs:** a click gets what still fits out of the sacks, or opens its Bazaar page.
7. **Composter on every island:** one line when it runs dry, and an optional card with the time left.
8. **Contest summary:** one chat line at the end with crops, bracket and blocks per second.
9. **Personal best:** how much Fortune it added.
10. **Farming Toolkit:** a small crop picture on each tool. SkyHanni replaces the tool; ours keeps both visible.
11. **Pest outlines:** the pest of your contest crop, or of the playing vinyl, has its own colour.
12. **Sprayonator in hand:** the plot you stand in is outlined.
13. **Phillip's bonus over:** one line when pests wait in the vacuum.
14. **DNA Analyzer:** no tooltips over the strands.

Everything is on by default except the Composter card, because each speaks only when there is something to do.

## Open

- **Leaderboards** (rank, player ahead, overtake time, rank goals, offline change): need our backend.
- **Own movement keys while farming:** popular in SkyHanni, a new feature with input handling. Not in parity.md.
- ~~**Carrolyn helper** (what to fetch for the permanent bonuses): a new feature.~~ Built: `items.carrolyn`.
- **No breaking of crops with a wrong item in hand:** our click guard knows no block breaking.
- **Asking before a visitor is refused or accepted at a loss:** waits for Marc (docs/review-sheet.md).
- ~~**Visitor and pest chat hiding, average pest spawn time, own pest cooldown, repeated pest warning, contest
  calendar, Greenhouse layouts.**~~ Built. Average and measured cooldown: `garden.pest_cooldown.pace`.
- ~~**Contest reminder while the game is in the background:** needs a system notification.~~ Built without one:
  `everyday.sounds.flash` flashes the taskbar icon.
- **Fortune breakdown on the tool itself:** ours is in the Fortune menu. A second place waits until it is asked for.

## Deliberately not taken

- Garden levels and milestones past the last one: the game has none, and the numbers are made up.
- Keys that accept an offer, empty a trap or turn clicks into middle clicks: they act for the player.
- Warp chains that save the spawn first: two commands from one press.
- A see-through game window, text order lists, compact variants, sound pickers per alert, copying of wrong
  data for a developer, a button to a website.
- Separate switches for what ours does by itself: merge seeds, include Bountiful, round amounts down, hide with
  no crops, wait times after switching tools.
- Burrowing Spores alert: `garden.rare_crops.alert` already covers it.
