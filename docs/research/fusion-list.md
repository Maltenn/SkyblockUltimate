# Which shards fuse into what: where the list may come from (#1438, 2026-12-28)

Marc wants the fusion list in the mod. This page says why it is not SkyShards' file, what we ship instead and how much of the
truth it covers.

## SkyShards: not usable

[SkyShards](https://github.com/Campionnn/SkyShards), read at `de569c9` (2026-12-26).

- **Its own licence is MIT today.** LGPL-2.1 came with `8c88276` (2026-07-29), went with `6bc4039` (2026-07-31), and MIT came with
  `c238c5f` (2026-07-31, "Copyright (c) 2026 Campion"). Licence and README say nothing of their own about the data.
- **The data is not the author's.** `public/fusion-data.json` and `fusion-properties.json` are put there by a workflow
  (`.github/workflows/update-fusions.yml`) from [SkyShards-Parser](https://github.com/Campionnn/SkyShards-Parser), last with `9549719` (2026-12-05).
  The parser (read at `9a0317f`, 2026-12-26) has no licence file. Its README and `scrape-wiki.py` say that the rules come from the
  page [User:Wiki_Editor_33/AttributeFusion](https://hypixelskyblock.minecraft.wiki/w/User:Wiki_Editor_33/AttributeFusion) of the
  Minecraft Wiki, whose text it reads and turns into the file. The newest version does the same: nothing comes from Hypixel's
  API or from the game.
- **That wiki is [CC BY-NC-SA 3.0](https://hypixelskyblock.minecraft.wiki/w/Project:Copyrights).** An MIT label on a program cannot
  open somebody else's table. "Not for money" and "same licence only" do not fit LGPL-3.0 and our plans.

So the MIT label does not clearly cover the list, and no line of it is in this repository. It was used once, on 2026-12-28, to
**measure** our own list (below) and to find recipes in it that are no longer true. Those were dropped, not corrected from there.

Also not usable: Skysoft's table (CC BY-NC-SA). SkyHanni-REPO (MIT) has no fusion data.

## What we ship

`features/foraging/src/main/resources/data/foraging/fusions.tsv`, built by `tools/foraging/build_fusions.py`:

- **Kind and family of all 326 shards** from `constants/attribute_shards.json` in
  [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT), `5618efd` (2026-12-27). The game writes
  rarity, kind and number on every shard ("UNCOMMON FOREST SHARD (ID U28)"), families nowhere.
- **69 fixed recipes.** The same file had 82 until `41cc73e` (#2181, 2025-11-01, "kill fusions": nobody kept them up to date);
  we take `d469b80`, the last state with them. Who first wrote them down is not said there. 14 are no longer true or could not be
  proven and are left out. 19 have the limits that [our own guide](../game/guides/hunting.md) gives with its sources.
- **What a Chameleon makes** is a rule: the next three numbers of that rarity, then the first ones of the next.
- **How many go in** follows the family: 2 for reptiles, amphibians, eels and elementals, 1 Chameleon, else 5. Water Snake and Queen
  Snake have no family in the data, so they are no material until the player's own Confirm Fusion told their number.

## How complete that is

Compared with SkyShards on 2026-12-28:

| | |
| --- | --- |
| Fixed recipes | 69 of 99 |
| Pairs of shards that make two of something | 92% of 68,969 known to us |
| Right among those we name | 97% (63,520 of 65,323) |
| Chameleon | all we name; Flora and Paragon are left out, not certain |
| "The next shard of the same kind", one for one | **left out**, 63,345 pairs |

The wrong 3% are recipes the machine does not offer for that very pair: it has three places, the rarest results take them, and we do not
know every recipe that is rarer. Mostly Boreal Owl, Kiwi, Falcon and Moray Eel. The machine itself shows the results before
anything is spent.

The one-for-one fusions were tried by rule as well. Only 204 of 326 came out right, because some shards can never be the result
and no usable source says which. They come in with the player's own fusions.

To get further: fusions learned by players, sent in by their own choice, in SkyblockUltimate-Data; or the wiki's authors or
the game giving the table under terms we can use.
