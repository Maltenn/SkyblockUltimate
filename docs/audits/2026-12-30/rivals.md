# What the other mods changed since 25 December (#1699)

Read on 2026-12-30. Every commit that fixes or adds something was opened; builds, formatting and version bumps were judged by their title.
The earlier rounds: [2026-12-25](../2026-12-25/). **Next time start after these:**

| Project | From | Up to | Commits |
| --- | --- | --- | --- |
| SkyHanni (LGPL-2.1: ideas and facts only) | `391e6ec90` | `5a5991c3c` | 28 |
| SkyHanni-REPO (its data, MIT) | `cf1cf3a7` | `0ef140b4` | 11 |
| Skyblocker | `a82a6ab47` | `04735489b` | 7 |
| SBO, branch dev | `bea53ca1` | `97e83964` | 30 |
| Skysoft | `baf58281` | `eb9a53c` | 17 |
| Feesh | `270831e` | `3c03359` | 2 |
| Odin | `925f086` | `925f086` | 0 |
| NotEnoughUpdates-REPO (its data, MIT) | `13ac585c` | `ac01500e` | 5 |

"Had it already" means our code was read next to theirs, not that it was seen live.

## We had the same fault: fixed

| Commit | What it was | Ours now |
| --- | --- | --- |
| SkyHanni 901c2b2 | SkyMart titles its categories "(1/2) SkyMart Farming Essentials" | `ShopPatterns.SKY` reads it. Each further page is kept beside the first instead of replacing it. |
| SkyHanni 4ca824c | The bounces of a Beach Ball were counted from its flight, and wrong in a crowd | The game says the count in the action bar ("Bounces: 8"). We use it as soon as it is there, also while the ball itself is out of sight. |
| SkyHanni-REPO 65460a5 | The giant Beach Ball has a new skin | Both the new and the old one count. |
| SkyHanni-REPO 0ef140b | The Spirit Cave on Galatea is called Restless Cave | Renamed in `/sbu area`. The Spirit Cave in the Park keeps its name. |
| SBO 08c04dd | The election data still has the old mayor for a while, and never lists what Jerry borrowed | `mayor.perk.mythological_ritual.active` said "no" in both cases and switched every Diana helper off. It has no value now until somebody knows. This was the open point of [r6-e](../2026-12-24/sweep/r6-e-issues-engine.md). |
| NEU-REPO c91cc92, 029976c, ac01500 | New recipes for the Fishing Sacks (Lily Pads instead of Pufferfish) and Royal Jelly (8 Floral Gelatin a slot) | `recipes.json` rebuilt. |

## Built from their new features

| Commit | Theirs | Ours |
| --- | --- | --- |
| SBO a43496e | Arrow guesses weighed by how often a burrow is on each block | Same data (Apache-2.0). The likeliest block leads, the label says "Guess 62%", and the advice where to cast weighs whole areas with it. |
| SBO a43496e, a17bbb2 | Look For Max Chains | `world.diana_burrows.all_chains`, off. Every guess waits on the route until all seven are known. **Behind:** theirs also picks places between the warps to fly to, ours names only where you stand and the warps. |
| SBO 60163ac | Hide the particles of the Siamese Lynx | On by default, but only around a cat that has our outline, so nothing is lost when we cannot tell the two apart. |
| SBO 45bfd88 | Hide damage numbers near rare mobs | Part of `combat.damage.hide` "In boss fights": within 12 blocks of the player, as for your own boss. Theirs hides them within 5 blocks of the mob only. |
| SkyHanni becd28d | Hide Magic Jellybeans | `garden.greenhouse.hide_jellybeans`, off. As theirs: the sugar cane stays. |
| SkyHanni a802ddd, SkyHanni-REPO 0444a2c | A route through the ten places of the NPC Spot (Feline Scrap) | `/sbu area spot` in the Gold Mine, in his order, around walls, with skip and back. |

## Had it already

| Commit | What it was |
| --- | --- |
| SkyHanni 190b652 | Pet wisdom in the Slayer kills left. We learn the XP per kill from the quest itself, so nothing has to be added up. |
| SkyHanni 5e170bf | Foraging Boosters in item values. |
| SkyHanni 0e368fd | Dungeon races read the action bar without colors. |
| SkyHanni 5a5991c | Craft Room mobs kept by entity id. Ours are read anew each time. |
| SkyHanni 44c6ad9, a3d060a (data) | New currencies and fishing drops. |
| Skyblocker a64acbb | Mana cost with the icon behind the number. |
| Skyblocker 58a3daf | Giant Killer VII in chest profit. |
| Skyblocker fc2843e | Wiki links for pets. |
| Skyblocker 17a0d08 | Sacks with more than 28 items. |
| Skyblocker 0382086 | The new Sven drops (Nature Spirit, Pointy Eye, Soul of the Omega, Plasma Nucleus). |
| Skysoft 9c6ac67 | Copper is called Brass. We read both words; a tab section is named as the game names it. |
| Skysoft 64de7bd | Hub Guardian and Outpost Protector. |
| Skysoft 6d6fba9 | The new wolf areas and drops. |
| NEU-REPO d8ddad2, 5618efd | Bestiary of Soul of the Alpha and Poochtergeist. |

## Does not apply

- **SkyHanni:** 08e339c, 44370a7, 5cb679d, 087c52b, 2924624, 131d2c6, f803a33, 97ff102, 1735225, 0f10e53, 18d96b7 (builds and
  their own engine), 54e309b (their start), dd021a2 (lines they put in menus), 2b095a3 (another mod's file), f4517ea (their
  chat line and threads), 0d78a70 (how they save to-dos).
- **SkyHanni-REPO:** pattern updates of the commits above, contributor names, and d39c1eb: our Slayer loot is counted from what the game says.
- **Skyblocker:** 4af2f3b (predicted mana: our smooth teleport does not guess mana), 0473548 (item protection on their equipment slots: ours cannot be dropped from).
- **Skysoft:** Spotify, sidebar and release commits, f30d9db (their own hook beside another mod), 0b8261e and 7e2137a (data they bundle).
- **SBO:** c87892d, 3451bad and daf9120 (their filter of the Hub's terrain and Sodium: we have none), 9c48d51 (their title), 952e43c and 52c10be (what they upload),
  8ac772e and 6b4c1f4 (their Party Finder and party commands), and builds.
- **Feesh:** 3c03359 (Minecraft 26.4.1).

## Not built, and why

- **Portal Blocker** (SBO f19ca8d): ignores movement keys before a portal. SBO itself warns of the risk now. We never touch movement.
- **`!feesh sc <name>`** (Feesh 241c1fc): answers in party chat on its own. Nothing of ours sends without a key press.
- **Places to cast between the warps** (rest of a17bbb2): a place to fly to changes with every cast and needs their search over 18,000 blocks.
  Worth doing if players use `all_chains`.
- **Chat history after a screenshot** (Skysoft 7c9328f): theirs stopped saving. Ours goes on, but that one line comes back without its colors.
