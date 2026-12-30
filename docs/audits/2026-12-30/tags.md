# Name tags, 2026-12-30

Every place that reads the tag of a mob, NPC or armor stand, outside the open pull requests: does it get the cleaned
`Mob.name()` or the raw line, and does it still work with type icons, a level, a star, a dungeon attribute or a
`BOSS`/`MINIBOSS` line around the name?

**How:** every tag of the live recordings in the repository went through `MobReader` in a throwaway test, and the F5 run of
2026-12-29 through the whole combat module. The rest was read in code. What the reader gives: the level, icons, star and
health are gone from `Mob.name()`; a dungeon attribute ("Healthy ") and the marks of a corrupted mob ("aCorrupted Squida")
stay in it; `Mob.lines()` holds the raw lines, top first, so `BOSS`, `MINIBOSS` or a speech bubble comes before the name.

## Fixed

| Where | What the player saw | Proof |
| --- | --- | --- |
| `SeaCreatureCatalog.ofMob` and `plain`, used by `RareCreatures`, `CommonCrowd`, `FishingProfit`, `ThunderSparks` | A corrupted sea creature was a stranger to us: no alert or fight record for a rare one, no fading in a crowd, its death did not count for fishing profit, no search for the sparks of a Thunder | OBSERVED: a tag captured in Feesh's `EntityUtils.kt`. No recording of ours holds one |
| `MobHighlight`, `HighlightPatterns.ATTRIBUTE` | A highlight for a whole name (`"Crypt Dreadlord"`) skipped every dungeon mob with an attribute, which is most of them | VERIFIED: Flaming, Fortified, Healing, Healthy, Speedy, Stormy in the F5 run |
| `NewMobTypes`, `MobTypes`, through `TypeTag.types(lines)` | The kill of a mob with `MINIBOSS`, `BOSS` or a speech bubble above its name brought no "New mob type", and the types of such a target stayed empty | VERIFIED: those lines stand above the name in the F5 run |
| `SummonPatterns.TAG` | Would lose every summon if type icons stand before the owner's name | UNVERIFIED: tolerance only, the tag of a summon was never recorded |
| `MobReader` | "Conjoined Brood V" would keep its tier in the name, so the Tier V spider would not be known as a slayer boss | UNVERIFIED: the tier form is assumed from the other bosses |

Each has a test that fails without its fix.

## Checked and fine

- Diana, Zealots, Trevor, Arachne, Ashfang, Crimson minibosses, slayer minibosses, carry tiers, Bloodfiend, Blaze daggers, Packmaster, shuriken.
- Pests, critters, Safari, capsules, Lotum, hotspots, Tadgang, goblins, Keepers, Bacte, Volt, Sun Gecko, Shy.
- Deployables, dungeon drops, blessings and keys, the Watcher, the Dojo, the exceptions of the performance filters.
- Runic mobs by the color of the first character: that is the `[` of the level, and it has that color in the recording.

## Still open

- **For PR #1689:** `MobKinds.FEL` does not match "Healthy Fels" or "Healing Fels", which are real tags. `MobKinds.MINIBOSS`
  (also used by the Shadow Assassin helper) and the names in `MobClass` match exactly; no miniboss with an attribute was seen.
- **For PR #1689:** the color of a mob (`MobReader.captureColor`) comes from the top line, which can be `BOSS`, `MINIBOSS` or a speech bubble.
- For moments a body carries only a speech bubble or `MINIBOSS` and is a mob of that name. No feature was found that shows it.
- Not proven either way: a corrupted Zealot would not count as a Zealot, a cocoon may show "aCorrupted ...a", and the Fire Freeze
  circle compares its immune mobs exactly, without an attribute.
