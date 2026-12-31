# Dyes (`everyday.dyes`, `/sbu dyes`)

One page with every dye of the game (70 on 2026-12-30). The list shows the dye in its own color, where it comes from,
what is left on average and its lowest BIN. The details on the right show the odds of every source for this player now,
what was done so far, the RNG meter, what raises the odds, the price and where one lies. No card, no alert, no key:
it is a page to look things up, and in play it only counts.

## Orders

- **Closest**: first what the player already does (at least three of it counted), then what can be played for, both by hours
  at a usual pace; then dyes that cost coins, by the coins; then shops, by how much of the currency is there; then what is
  only sold now and then; last what the player had before.
- **Price**: the lowest BIN first. **Name**: the alphabet.

"Closest" is an average from now on. A dye without an RNG meter has the same chance on every try, so what was done does
not bring it closer; the page says so and shows the chance to have had one by now beside it.

## How the odds are worked out

`chance = year × (1 + Magic Find) × (1 + Miracle Chance) ÷ one in`

- **Year:** two dyes are twice and one is three times as common in each SkyBlock year. Vincent's menu "Dyes" says which,
  and the page believes it. Before anybody opened it, `DyeYears` works them out: the dyes of odd and even places in a fixed
  list take turns, and the year is the seed of the shuffle. That gives 45 of the 47 years on record (489 to 535), the last
  18 without a gap. When the menu contradicts it, only the menu counts and no later year is shown. Until
  the menu was opened the page says "worked out" beside the year.
- **Magic Find:** what the stats menu said ([your drop chances](drop-chances.md)), up to 500, only for sources where it
  counts. The setting **Your Magic Find** of Your drop chances replaces it.
- **Miracle Chance:** from the Attribute menu, 0.1% per level.
- **Overbloom, a Bucket of Dye, a Four-Leaf Clover:** named, not in the numbers.
- **RNG meter** (slayers and M5/M7): with the dye picked, the chance grows up to three times while the meter fills, and a full
  one gives it. The average is worked out over the rest of the meter. Slayer XP stays when another drop is picked.
- **Sources that come together** (sea creatures, visitors, pests, corpses): the player's own mix from 200 on, before that the
  usual one. Where the player picks (a slayer tier, a Kuudra tier), it is the best of those done at least three times.
- **Hours** use a usual pace per hour. Those numbers are our own rough guess, are only there to put dyes in an order, and
  always stand behind a `~`. Superpairs have none: they are limited per day.

## What is counted

Nothing twice: slayer bosses, sea creatures, visitors, pests, corpses, commissions, runs and the rest come from the trackers
that count them already. `everyday.dyes` counts only the player's own kills of named mobs, runic mobs by level, Kuudra runs
and Red Gifts. Critters, brewed potions and broken crops are not counted yet, and the page says so. A feature that is
switched off does not count.

A dye counts as had when the [collection log](collection-log.md) or the drop line in chat had it (`RareDrops`, own drops only),
when Vincent's **Dye Guide** says so (dropped and bought), or when one lies in the inventory, the storage or an island chest.

## The tables

`features/everyday/src/main/resources/data/everyday/dyes.tsv` and `dye_sources.tsv`, written by
`tools/dyes/build_dyes.py` from the tables in that file:

    git clone --depth 1 https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO <folder>
    python3 -I tools/dyes/build_dyes.py <folder>

The tool compares every id, name and color with NotEnoughUpdates-REPO (MIT, commit `ac01500e`, notice in
`dyes.LICENSE.txt`) and stops at a dye it does not know, so a new dye in the game shows up there.

| Column of `dye_sources.tsv` | Meaning |
| --- | --- |
| `one_in` | The chance without any bonus |
| `per_hour_or_share` | How many a player does in an hour of it; for a mix its share in percent |
| `meter_xp` | What one adds to the RNG meter |
| `own` | `none`: Magic Find does not count here. `coins:n`, `item:ID`: what one costs. `once:n`: the least it costs in the end |
| `count` | `total <tracker> <counters>`, `on <trigger> field=value`, `kill <names>`, or `-` |

The odds are facts from the Fandom wiki and hypixelskyblock.minecraft.wiki, compared with each other, with the patch notes and
with what [DyeAddons](https://github.com/AlexanderMartens/DyeAddons) (Apache-2.0) uses. Where they disagreed the newest patch note
won: Secret (1 in 250,000) and Tentacle (50,000 down to 10,000) since patch 0.27.3, Cyclamen, Pearlescent and the top tier of
Celeste since 0.28. The mob files of NotEnoughUpdates-REPO still have older odds, so none are taken from there.

The text of Vincent's two menus is known from DyeAddons, which reads it live. **Not checked live by us:** both menus (playtest
step `dyes`).
