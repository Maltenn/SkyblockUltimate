# The quest sheet (for Lucas)

Meeting decision 2.5: Lucas writes quests in a shared sheet, the assistants turn the sheet into
quest data. Issue #78. This page is everything needed to fill the sheet; no knowledge of the data
format is needed.

**Start here:** upload [quest-template.xlsx](quest-template.xlsx) to Google Drive (it opens as a
Google Sheet and keeps its drop-down lists), share it between Marc and Lucas, and replace the
example rows with real quests. The same rows are in [quest-template.csv](quest-template.csv) for
any other sheet program. The examples only show the format; **the quest line itself is Lucas's
design** and none of the example quests are a proposal.

Rules from the meeting that shape the sheet: every quest gives the **same XP** and a mod level is a
fixed number of quests (about 10), so there is no XP column (2.2). Everything is **per profile**
(2.4). The mod gets a light checklist, the client the full system (2.1).

## Columns

| Column | Required | What to write |
| --- | --- | --- |
| `id` | recommended | Short name like `farming_5`, unique inside its chain. **Never change it** once players have the quest: progress is saved by id. Empty: the converter makes one from the title and says which |
| `kind` | no | `quest` (default) or `achievement` |
| `chain` | yes for quests | The chain's name as players see it, e.g. `First steps`. Achievements may leave it empty |
| `step` | yes for quests | 1, 2, 3... inside the chain. Each step automatically needs the step before it |
| `title` | yes | Short title, up to 80 characters |
| `text` | yes | One or two sentences: what to do, up to 300 characters |
| `goal` | yes | What finishes the quest, from the list below |
| `target` | depends on goal | What the goal is about (see the list) |
| `amount` | depends on goal | Level, tier or count. `100k`, `1,000,000`, `III` all work |
| `requires` | no | Other quests needed first, by id, comma separated. A quest from another chain: `chain_id.quest_id` (chain id = chain name in lower case with `_`, e.g. `first_steps.farming_5`) |
| `where` | no | Island, optionally `/ area`: `Hub / Farm`, `Spider's Den`, `Dwarven Mines` |
| `hint` | no | A tip shown under the quest |
| `guide` | no | A link to the community wiki (hypixel-skyblock.fandom.com) or YouTube. Nothing else, for player safety |
| `skin_type` | no | The picture in the quest menu: `npc`, `boss`, `mob`, `item`, `player` or `none` (default) |
| `skin` | with `npc`, `boss`, `mob`, `item` | Who or what: the NPC or boss name exactly as its name tag shows it, a vanilla mob (`zombie`), or an item id. Details: [skins.md](skins.md) |
| `skip_on` | no | Profile modes where the quest is hidden: `ironman`, `stranded`, `bingo` |
| `notes` | no | Anything for us; never shown in game |

Item ids are SkyBlock ids like `ENCHANTED_BREAD` (in game: F3+H turns on advanced tooltips, the
id is at the bottom of the item's tooltip). A plain name works too, but the converter has to guess
and will say so.

## Goal types

"Proof" says whether the mod can see progress made before it was installed. Full explanation and
the list of milestones the mod cannot prove: [provable-quests.md](provable-quests.md).

| Goal | Target | Amount | Proof | Example |
| --- | --- | --- | --- | --- |
| `skill_level` | a skill: combat, farming, fishing, mining, foraging, enchanting, alchemy, carpentry, taming, hunting, runecrafting, social | level | state | Farming, 5 |
| `collection_tier` | the collection's item id | tier | state | WHEAT, III |
| `skyblock_level` | (none) | level | state | 5 |
| `catacombs_level` | (none) | level | state | 5 |
| `slayer_level` | a slayer: zombie, spider, wolf, enderman, blaze, vampire (boss names work too) | level | state | zombie, 1 |
| `slayer_boss` | a slayer | tier | state | Revenant, 1 |
| `dungeon_floor` | Entrance, F1 to F7, M1 to M7 | completions (default 1) | state | F1, 3 |
| `hotm_tier` | (none) | Heart of the Mountain tier | state | 2 |
| `garden_level` | (none) | Garden level | state | 2 |
| `fairy_souls` | (none) | souls found | state | 5 |
| `museum_donations` | any (default), weapons, armor_sets, rarities | items donated | state | (empty), 1 |
| `bestiary_tier` | the Bestiary family name | tier | state | Crypt Ghoul, 1 |
| `minion_craft` | the minion type | tier | state | Wheat, 1 |
| `unlock_warp` | the `/warp` name | (none) | state | garden |
| `value_at_least` | purse, bank, bits, gems, copper, motes, north_stars, magical_power, mage_reputation, barbarian_reputation | minimum | state | bank, 100k |
| `obtain_item` | an item id | how many (default 1) | state, while owned | ENCHANTED_BREAD |
| `kill_mob` | the mob's name | kills | live | Zombie, 10 |
| `kill_boss` | the boss's name (not slayers) | kills (default 1) | live | Arachne |
| `visit_area` | an island (`where` can add the area) | (none) | live | Dwarven Mines |
| `talk_npc` | the NPC's name | (none) | live | Bramass Beastslayer |
| `chat_event` | a chat pattern key; ask the assistant to add one if it does not exist | times (default 1) | live | chat.mining.commission_complete, 3 |
| `manual` | (none) | (none) | self | Read the Booster Cookie page |

Missing a goal? Write the quest with `manual` and explain in `notes`; the assistant adds the goal
type and the check.

Tips: prefer **state** goals for things veterans have likely done already (levels, tiers,
Bestiary, Collections): they complete on their own after one sync. `kill_mob` only counts kills
from install on; a `bestiary_tier` counts all of them. `manual` quests never count toward
cosmetics.

## Achievements

Set `kind` to `achievement`; `chain` and `step` may stay empty (they go into an "Achievements"
group). Achievements give **no XP**, only titles and badges (Meeting topics 2, item 1.2,
2026-12-19).

## From the sheet to the game

1. Lucas edits the shared sheet.
2. Export: File > Download > Comma-separated values (.csv), or select all cells and paste them into
   a text file (tab-separated works too).
3. An assistant (or anyone with Node 22) runs
   `node tools/quests/convert.mjs quests.csv quests.json`. It prints every problem with its row
   number ("row 7 (Green fingers): "Cooking" is not a skill") and writes nothing until the sheet is
   clean; warnings (a guessed item id, a generated quest id, an NPC or boss whose look has
   [not been recorded](skins.md#capturing-looks-with-a-recording-built-2026-12-24-issue-95)) do not stop it.
4. The output goes to the data repository as `datasets/quests/v1/quests.json`, where CI checks it
   again and every release ships it to players without a mod update. (Adding the `quests` data
   set to SkyblockUltimate-Data is a follow-up issue.)

The converter, checks and schema: [tools/quests/](../../tools/quests/). The example sheet's
converted output is [quests.example.json](quests.example.json); a test keeps it in step with the
CSV.
