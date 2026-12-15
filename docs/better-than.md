# Better, not equal: where we stand against SkyHanni, Skyblocker and SBO

Marc's bar (2026-12-14, CLAUDE.md rule 11): every feature must beat the best existing version, not
just match it. This page is the honest running audit of what has shipped. Sources: our studies in
[docs/mods/](mods/) (SkyHanni 9.8.0, Skyblocker main, SBO 0.8.1). Update it with every feature PR.

Verdicts: **ahead** (we already do something none of them do, or do it clearly better),
**level** (about the same), **behind** (theirs is better today).

## Across everything

| Topic | Verdict | Why | To get ahead |
| --- | --- | --- | --- |
| Settings screen | level | `/sbu settings`: every switch and setting in one searchable list, changes apply at once, colour swatches (2026-12-14). Theirs have descriptions per option | Descriptions, a live preview of each widget beside its settings, per-island overrides |
| Checked in the real game | **behind** | Theirs run on the live server daily; our milestones 2 to 6 are tested on replays and wiki text only | Recordings (#48, #60, #103, #113), then replay tests from them |
| Customization | **ahead** | Any value can become a widget, rules turn any trigger into an alert, layouts per island with share strings; theirs are fixed widgets with options | Keep every new feature publishing values and triggers |
| Text that survives updates | **ahead** | Every pattern has a key, examples and a confidence label, fixable from the signed data repository without a release (SkyHanni has repo patterns; Skyblocker does not) | Keep |
| Look | **ahead** | Design system (docs/design-system.md, 2026-12-14): one card anatomy for every widget with header, chips, right-aligned values and meters; tones that mean something; widgets fade, rise and glide; HUD editor with a control bar, contextual actions and a shortcuts card instead of help text. Skyblocker's tab HUD is still richer. 2026-12-15 density first: by default 3 cards of 1 or 2 rows under 8 % of the screen, cards fade out 10 s after their last change (warnings stay), a held key shows every row; none of the three has a quiet-by-default HUD | A tab-list HUD built from typed values; status bars; check on Hypixel |

| Menus and inventory look | **ahead** (on look), level (on filler) | Menu look (2026-12-15, design-language.md 9.4 and 9.5): lit indigo panels with a key light, chest and inventory as front and supporting sheets, 17 px wells that recede when empty, a lit hover well behind the item instead of the white square, a rarity tint on the well floor (never mistaken for durability), navigation as raised controls in their real slots, Inter titles with a page indicator. Skyblocker and SkyHanni only hide filler or tint slots over the vanilla texture | Fill the `menus` data set so confirmed filler hides; search field in the title row; storage, wardrobe and AH replacement screens |
| Game menus (title, pause, options) | **ahead** | Game menus (2026-12-15, design-language.md 9.1 to 9.3): the title screen, a four-button pause menu with More, and every vanilla screen (buttons, sliders, fields, tabs, lists, key binds) in the same look as the HUD, each hook falling back to vanilla on its own. None of the three restyles these screens | Text inside edit boxes and world/server/pack list rows still in the game font; key conflicts in `danger` with `!`; a hover glow pass on lists |

## By milestone

| Area (ours) | Verdict | Best rival today | What we lack | To get ahead |
| --- | --- | --- | --- | --- |
| Everyday HUD: clock, event timers, coin and skill trackers, chat alerts, chat rules | level | Skyblocker chat rules (hide, replace, action bar, toast, sound); SkyHanni custom scoreboard and chat filter | SkyHanni's long list of filter categories, action bar output, custom scoreboard | 2026-12-14: rules can `hide` or `replace` lines with conditions over any value (Skyblocker's rules have no conditions), and a hidden line still feeds every feature and rule; seven filter categories. Next: more categories, action bar output, a scoreboard from typed values (#121) |
| Prices and items | level | Skyblocker: 1/3-day average BIN, craft cost, estimated value, about 28 slot texts, chest and sack value, recipe book, storage overlay, inventory search | Craft cost, star (essence) value, more slot texts (they have about 28, we have 11), AH helpers | Done 2026-12-14 and ahead of theirs: 1d/3d BIN as manipulation-resistant medians on one line; menu value panel with top items, merged counts, sacks/minions/wardrobe/pets; search with ids, `-word`, value filters (`>1m`), match count, kept across pages; estimated value with the parts on one line, largest first, also used for chest value. Next: craft cost, stars, slot texts (#117) |
| Slayers | level | SkyHanni damage indicator (DPS, time to kill, phases) and slayer profit tracker; Skyblocker per-boss helpers | Token drops from sacks in profit, RNG meter, Riftstalker mechanics | 2026-12-14: profit (drops priced minus quest cost, per hour, per profile) on the slayer panel itself, drop alerts with the price, miniboss alerts with the name, Voidgloom hits and Inferno attunement in the panel, DPS and time to kill beside the health. Ahead once sack tokens land (#118) |
| Fishing | level | SkyHanni trophy fish, bobber and bite timer, sea creature tracker | Per-creature breakdown, fishing profit | 2026-12-14: one panel with catches, catches/h, catches since the last rare and which, trophy total with a "New" alert for every first fish/tier, bobber time and bite in the same line. Next: per-creature counts, profit (#119) |
| Waypoints and highlights | level | Skyblocker shared waypoints, fairy souls | Fairy souls (#103), sharing | Ghost guide (#69) is the "ahead" answer |
| Garden | behind | SkyHanni visitors with prices and craftable hints, farming HUD (BPS, coins/h), fortune, pest waypoints, plot borders | Visitor offer value (#107), fortune, milestone ETA, pest locations | 2026-12-14: crops/h, crops/s and coins/h (better of NPC and Bazaar) as one line in the Garden panel, which already beats theirs on clarity. Next: milestone ETA, visitor value (#120, #107) |
| Mining | level | SkyHanni mining event tracker, HotM display, commission highlights; Skyblocker commission and powder widgets, Crystal Hollows waypoints | Commission mob highlight, HotM and Sky Mall, Crystal Hollows and Glacite tools, fossil solver | 2026-12-14: one panel with commissions (meter and time left at your pace, which nobody shows), powder per hour that ignores spending, ability cooldown learned from your own cycle, events; Forge timers on every island, saved across restarts. Next: highlights, HotM, Hollows and Glacite tools (docs/mining.md) |
| Dungeons | behind | Skyblocker room detection with secret waypoints, map, every puzzle and terminal, Croesus profit | Map and secrets, solvers, terminals, chest profit (#113) | Score HUD already shows "secrets still needed" and full-speed time left, which theirs do not; add solvers and chest profit |
| Performance | ahead on paper | SkyHanni particle hider and hide far/dead entities; Skyblocker compact damage | Not measured yet | Measure (docs/performance.md); only then call it ahead |

Every "behind" row has an issue on the board with the label `todo`.
