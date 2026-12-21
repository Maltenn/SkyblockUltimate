# Pattern re-audit, 2026-12-21: summary

Second pass of the rule 14 audit, after Marc's 2026-12-17 playtest showed features that passed
their tests but did nothing live. Every `OBSERVED` claim was reopened in the named reference file,
every `UNVERIFIED` key was searched for in every reference mod, reference REGEX-TEST strings were
run against our regexes, and the raw recordings of 2026-12-14 and 2026-12-17 were used as ground
truth where they hold the text. One report per area; this page adds them up.

## Counts

"Promoted" = UNVERIFIED to OBSERVED or VERIFIED. "Hidden reads" = game text compared without a
`TextPattern` (found / moved into a pattern or fixed). Counts are as each report gives them; a few
are approximate (marked ~).

| Area | Checked | Confirmed | Fixed | Relabelled | Promoted | Still unverified | Hidden reads |
| --- | --- | --- | --- | --- | --- | --- | --- |
| [domain](domain.md) (shared readers) | 106 + MenuTypes rows | ~70 | 24 | 10 | 2, plus 9 newly VERIFIED from recordings | ~13 rows (12 Weirdos clauses as one) | 0 / 0 |
| [api](api.md) | 47 | 24 | 9 | 10 | 2 | 5 + 12 Weirdos clauses | 0 / 0 |
| [everyday](everyday.md) | 170 + 2 new | 139 | 34 | 4 | 6 | 21 | 22 / 0 (1 bug fixed in place) |
| [items](items.md) | 201 | 146 | 35 | 15 | 17 | 29 | 27 / 3 |
| [combat](combat.md) | 142 + 1 new | 103 | 23 | 17 | 10 + 1 new | 26 | 34 / 0 |
| [dungeons](dungeons.md) | ~150 | ~100 | 26 | 12 | 18 + 3 new | 21 | 4 / 1 |
| [mining](mining.md) | 93 | 81 | 10 (2 regex, 8 examples) | 1 | 0 | 10 | 14 / 3 |
| [garden and performance](garden-performance.md) | 80 | 73 | 17 (5 regex, 12 examples) | 22 | 1 | 2 + guessed variants in 4 | 27 / 3 |
| [world](world.md) | 79 | 49 | 6 | 0 | 0 | 18 + 3 Dance (api) | 4 / 2 |
| [fishing and foraging](fishing-foraging.md) | 112 + 125 generated | 83 | 17 | 17 | 6 | 21 | 26 / 10 |
| [input and live capture](input-and-live.md) | 25 input paths, capture layer, ~300 island scopes | - | 2 capture, 2 island scope | - | - | see its risk list | - |
| [icon glyphs](glyphs.md) | 996 probed (api + features) | 19 already glyph-safe | 8 regex + 1 new + 14 examples | - | 1 to VERIFIED | 4 (playtest steps) | 3 / 3 |
| **Total** (pattern areas) | **~1,180 + 125 generated** | **~870** | **~200** | **~108** | **~71** | **~180** | **~158 / 22** |

## Top live bugs found and fixed

Each of these passed its unit tests but would have failed (or did fail) on the live server.

- **#507** slayer spawn estimate: the sidebar says `(1,777/10k) Combat`, not `Combat XP`, so the quest had no amount (combat).
- **#510** Zealot card: Bruisers were matched but not counted by default (combat).
- Weather: our tab grammar was invented; real lines are `Thunderstorm: in 7m` in any widget, 13 of 18 events were unknown (everyday).
- Abiphone call prompt never fired: the live line is `✆ RING... RING...  [PICK UP]` (everyday).
- Dungeon class milestones use ❶-❿, not ①-⑩ (everyday).
- Minion helper read zero tab rows: live rows have no word "Minion" (`1x Cobblestone XI [ACTIVE]`) (items).
- Slot labels: evolving bonus, Rancher's Boots speed cap and larva harvests read made-up or wrong lore lines (items).
- Bazaar: co-op order owner is `By: [MVP+] name`, so every co-op order counted as ours (items).
- Booster Cookie timer read only an optional tab widget; now falls back to the tab footer (items).
- `item.rarity_line`: the reader stopped at the first non-rarity line, so Auction House, shop and Bazaar items had no rarity (domain).
- `item.lore.mana_cost` and `sidebar.combat.end_boss_hp`: Hypixel's private-use glyphs (U+E003, U+E010) replaced ✎ and ❤ (domain, combat).
- `chat.dungeon.team_score` missed the ` (NEW RECORD!)` tail; `tab.dungeon.ult_cooldown` and `revive_stones` read Skyblocker's display labels instead of the tab text (dungeons).
- Three Weirdos solved from invented statements; 6 of the 12 real wrong lines did not parse. Now the 18 fixed server lines decide first (dungeons).
- Starts With terminal: items that always glint counted as clicked (dungeons).
- `chat.mining.mayhem_scrap` missed the `MAYHEM! ` prefix; the Crystal Hollows worm is now a **Stoneworm** (mining).
- Goblin Raid timer: `Mining Event` / `Ends in` can be lines of the `Event:` widget, not headers (mining).
- Crop Milestones slot numbers: live tiers are Roman (`Wheat XXIII`) (garden).
- Vacuum Bag: cleaned menu lore leaves two spaces where the icon was (garden).
- Fishing: `⛃ GOOD CATCH!` (U+26C3) never matched; festival and Volcano are read from the tab Event and Area widgets, not the sidebar or a "Volcano" widget (fishing).
- Enigma Souls relied on a guessed "Completed!" lore line; now SkyHanni's rule (found unless "Not completed yet!") (world).
- Chat inserts (profile icons) gave up on any line with a `§` code inside its literal text (input and live).

## Cross-cutting findings

- **Icon glyphs.** Hypixel's resource pack sends private-use characters (U+E010 health, U+E003 mana, U+E028, U+E067 for the location, and more) where ❤, ✎, ❈, ⏣ used to be. Only a few patterns know them; 23 files still use ❤, 27 ✦, 19 ✯. This is the largest single cause of "worked in tests, dead live". Menu, sidebar and tab text is cleaned of these glyphs, tooltip lore, chat, action bar and name tags keep them, so a pattern must accept both forms. The glyph sweep ([glyphs.md](glyphs.md)) fixed the rest it found (Stats Tuning, Bloodfiend steak, Diana tags, Goblin Raid kills, armor stacks, starred-mob render limits) and keeps the old-symbol to glyph table. Still open in domain: double spaces left where cleaning removes a glyph, and the action bar area line (`\uE067 <area>`) that nothing reads yet.
- **ChatDispatcher uses `matcher.matches()`.** A chat pattern must cover the whole line. Any tail or prefix we have not seen (`(NEW RECORD!)`, `MAYHEM! `, trailing padding, a click label) silently drops the line. Every area checked its chat patterns for this; new chat patterns must allow known tails.
- **Chat capture phase.** Capture ran in Fabric's default `ALLOW_GAME` phase, so a line that SkyHanni or Skyblocker hides first never reached us. It now registers its own phase before the default one, for `ALLOW_GAME` and `ALLOW_CHAT`.
- **Override path for `compiled()`.** About 730 feature call sites in 277 files match with `SomePatterns.X.compiled()` directly, which skipped data-repo overrides and the kill switch. `TextPattern.compiled()` now returns the remote expression in force for its key (`TextPattern.applyRemote`, called from `GameSession.setPatternOverrides`). `ItemReader`'s three reads still need a signature change in platform. Tests that set overrides must reset them.
- **Island ids.** `context.island()` is the raw Mod API mode (`dynamic`, `mining_3`, `foraging_1`); our readable ids (`private_island`, `the_park`) only match through `Islands.id`. Fixed in SkyblockCompletions, NavContext, Todos, FullInventory, SlayerAreas, SpecialMobs, MobTypes, Deployables, Equipment, FishingBait (`park` was never a mode) and Weather. Every `@RegisterFeature` scope was right. `mineshaft` as a mode is still unconfirmed.
- **Recordings are thin.** The committed live recordings hold no tab list, no menu contents and no ordinary chat, so those channels are proven by reference mods only.

## Playtest bugs fixed in the same batch (live check still needed)

- **#505** Auction House slot labels ran into each other: platform drew slot text at full size with no width limit. `platform/item/SlotTextFit` now shrinks a label to fit 16 px (down to half size), then trims it.
- **#506** pickup log showed sack compaction as two opposite lines: each `[Sacks]` message is now netted per item, and the leftover base-item removal of a compaction counts in totals without its own row.
- **#507** slayer spawn estimate vanished on Combat XP quests: the live sidebar says `(1,777/10k) Combat` without "XP"; the pattern now takes both.
- **#508** clock card 10 minutes behind the sidebar: the card now uses the sidebar time while it is live and falls back to the calculation.
- **#510** Zealot Bruisers not counted: `combat.zealots.count_bruisers` now defaults to on.

## What still needs a live test

Every key a report lists as still UNVERIFIED now has a check in `/sbu playtest`
(`domain/src/main/resources/skyblockultimate/playtest.json`); no new steps were needed, the checks
were added to the steps that already visit the place. The ones the reports call out:

| Check | Step |
| --- | --- |
| Glacite Mineshaft mode: run `/sbu status` inside a shaft | `mining` / `scrap` |
| Stoneworm name tag (`[Lv5] Stoneworm 5/5❤`?) | `mining` / `scatha` |
| Mining Event tab layout (`Mining Event` / `Ends in` as headers or lines) | `mining` / `commissions`, `goblins` |
| Mineshaft portal chat wording | `mining` / `glacite` |
| Auction House slot labels readable (#505) | `hub` / `auction` |
| Pickup log sack compaction (#506) | `hub` / `earn` |
| SkyBlock clock card against the sidebar (#508) | `hub` / `hud` |
| Server restart line against the sidebar `Server closing` time; Watchdog block; full inventory warning | no step: read from any recording |
| Weather lines on Spider's Den, the Park or Galatea | no step: read from any recording |
| Ragnarock and Fire Freeze action bar text (`-X Mana (Ragnarok)`, `CASTING`), full Ragnarock lore | `hub` / `abilities` |
| Wardrobe empty and locked slots, renamed loadouts, Abiphone menu title | `hub` / `menus` |
| Bazaar order `Expires in` line | `hub` / `bazaar` |
| Maddox phone (answered, unanswered, no reception), RNG Meter with a drop selected | `combat` / `slayer_start` |
| Zealot Bruiser tag in the Hideout, Summoning Eye line | `combat` / `zealots` |
| Fire pillar hit count below 8 | `combat` / `blaze` |
| Kuudra empty drop spot tag | `crimson` / `kuudra` |
| Blood summon lines, Ult ready from the tab `Ultimate:` line, Redstone Warrior and King Midas tags | `dungeons` / `run` |
| Essence tab widget lines in the Dungeon Hub | `dungeons` / `hub` |
| Crop Milestones tab widget; Roman tiers in the menu; Feast crop names | `garden` / `farm`, `farm_events` |
| Party coordinate shares in both forms | `mining` / `hollows` |
| Sea creature catch lines in the Winter, Spooky, Bayou and Hub pools | `fishing` / `rare` |
| Barn creature cap line; festival in the sidebar and the tab Event widget | `fishing` / `festival` |
| Fig and Mangrove sack rows | `foraging` / `trees` |

Also open from the reports: the client game test stopped early (Marc was recording); the new menu
search test is written but not run, and Fabric's test input cannot press Ctrl, so Ctrl+F stays
untested. Text display entities are not captured, and the sound hook also sees locally played
sounds (input and live, risks 4 and 7).

## Client game test after the merge

2026-12-21, on main after #723 (Marc's PC): `./gradlew :platform:runClientGameTest` passed all 512 checks, including the new `InputGameTest` input paths and the rewritten menu search checks. What it cannot cover is listed in [input-and-live.md](input-and-live.md).
