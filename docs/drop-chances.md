# Your drop chances (`everyday.drop_odds`)

Asked for in #1712. Drop tables give the chance without any luck. Wherever the mod shows one, it now says what it is with
**your** Magic Find, with the base chance beside it. No card and no alert.

- **Recipe book** (`/sbu recipe ghost`, or an item without a recipe): on a mob's page each drop has your chance, the base
  chance, the kills after which half and nine in ten players have one, what 25 more Magic Find would save, and how long one
  takes at the pace of this session. Coins per kill count your Magic Find. The list of sources has the first two and the chosen meter when known.
- **[Collection log](collection-log.md)** (`/sbu log`, hover a slot): your chance, the kills for 50% and 90%, and for a drop you
  do not have yet how many players would have it after the kills we counted. Pinned drops say the same in one line.
- **[Dyes](dyes.md)** and **[Diana odds](combat-fishing.md)** use the same math and the same Magic Find.

Turn it off and every page shows the base chances as before.

## The formula

Since patch 0.27.3 (2026-11-17) a mob drops `base × (1 + Magic Find ÷ 100)` copies on average, up to **500** Magic Find
(900 before). A whole copy is certain, the rest is the chance of one more. Looting became plain Magic Find with that patch, and
Pet Luck is gone since 0.28. Sources and what is not touched: [the guide](game/guides/magic-find-pet-growth.md).

## Which Magic Find

1. The setting **Your Magic Find** (`everyday.drop_odds.magic_find`), when it is 0 or more.
2. What **Stats & Equipment** said the last time you opened it (`Magic Find 68.9` under Miscellaneous Stats, proven in a live
   recording), or the **Stats** widget of the tab list (`Magic Find: 68.9`, known from SkyHanni, not seen live by us).

It is kept per profile. The Rift is left out: it has a Magic Find of its own. **It is the general one.** What counts against one
kind of mob (Bestiary, slayer level, some gear) is in no menu, so the real chance is a little better. That is why every line says
"about".

## What we say, and what we do not

| Drop | Said |
| --- | --- |
| Most mobs, sea creatures and Diana mobs | Everything above |
| Slayer bosses from Tier III on | The chosen drop shows meter progress separately. Other drops keep "The RNG meter is not counted" where shown |
| Bladesoul, Ashfang, Barbarian Duke X, Mage Outlaw, Magma Boss, slayer minibosses, the Special Zealot's Summoning Eye, the Vanquisher's Nether Star | "Magic Find does not help here" |
| Dungeon and Kuudra chests, dragons, corpses, gifts, pests, the Rift, dyes, shards outside slayers | The base chance only. A chosen slayer dye or Rift drop can still show its meter. Dyes have `/sbu dyes` |

"Would have it by now" multiplies over every mob of that source, each with its own chance and its own kills. The kills are the
player's own by name (`KillCredited`), counted from the version that brought this, only for mobs of the log, and shown from ten
on. They count at the Magic Find of today, another reason for "about". Two mobs of one name with different chances cannot be
told apart, so nothing is said there. Seen live yet: no (playtest step `hub.drop_odds`, that a mob dies with the name of the
drop table).

### The chosen slayer drop

Open the RNG Meter page or a menu that shows the chosen drop and its XP while Slayer tracking is on.
From Tier III, the recipe book and collection log show the percentage even before you know your Magic Find.
After a measured boss, "RNG meter 62%, full in about 14 bosses like your last" uses only that boss's XP.
The boss that fills the meter and the next boss that can drop the item are separate. At full, that next
eligible boss guarantees the drop. How the rising chance combines with Magic Find is unknown, so the
chance and kill estimates stay unchanged.

A warp keeps the reading. Switching profiles, changing the selection or turning Slayer tracking off
withdraws it until a menu confirms the selection again. Saved XP alone cannot say what is selected.

## What a slayer drop asks for (#1732)

A chance is no use to a player who cannot have the drop yet. Our drop tables prove the lowest tier of each drop, and
[the guide](game/guides/slayers.md) that Tier V needs Slayer level 7 in every line but the Vampire's.

| Where | What it says |
| --- | --- |
| Collection log, on a slot | `From Tier V, needs Zombie Slayer 7`, or `From Tier IV, may need a Slayer level` |
| Pinned drop | `Needs Zombie Slayer 7` in place of the chance, once your level is known and too low |
| Recipe book, a boss | `Needs Zombie Slayer 7`; else `Some drops need a Slayer level` |
| Where to get the materials of your [shopping list](prices.md) | The same; a tier you have not opened stands under **Not yet** |

It goes away when your level has it (`skyblock.progress`, read from Maddox's menu and chat). **Which level a single drop asks for is in no
table of ours**, so the lines say "may". The Fandom wiki has them (CC BY-SA, column LVL Req); the Minecraft Wiki may not be used.

## For developers

- `api.skyblock.DropOdds` is the one place for the formula, the rules in the table above and the words. A page that shows a drop
  chance asks it; none multiplies by Magic Find itself.
- `api.skyblock.RngMeter` reads the tracker for Slayer and Dyes. For odds use `DropOdds.meter`, which checks the live selection.
- `api.skyblock.MagicFind` reads the stat. Join `MagicFind.READING` and read `magic_find.total`, also usable in widgets and rules.
- Kills by mob name are in the tracker `mob_kills`; slayer bosses in `slayer`.
- `collection_log.json` has the mobs of a slot under `mobs` (name, island and percent), written by
  `tools/collection/build_catalog.py`, only where the table gives a chance for each of them.
