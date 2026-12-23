# Eighth pass: settings engine, world and mining

Everything merged after c64222d09 in the settings engine, `features/world` and `features/mining`, with their texts.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `DianaHunter` (rare mobs of others, mob info, lobby alert, shared spots, gear) | Switching to another profile with the spade already in hand left the Diana helpers silent until another item was held: the new profile id wiped the memory and nothing looked again | It looks again when the profile id arrives. Test in `DianaHunterTest` fails without it |
| `world.rift_time.title` text | "Big message for the last warning", but off also stops the small lines before it | "Show the warnings on screen" (text only, no test) |

## Known limits, not changed

| Where | What | Weight |
| --- | --- | --- |
| `CardSwitches` | Before a card's island was visited in this game session, "Show card" shows the feature's own switch. A card that starts hidden (Spread map, Zone border, Diana loot, Farming weight) then reads "on" from another island and the switch cannot bring it back until the island was visited. `docs/settings-search.md` section 3 promises more than that. A fix needs the hidden start in the feature's descriptor | Medium |
| `CardSwitches` with `world.mcgrubber` | The card is only registered while its switch is on, so a player who had it off must reopen the settings once to bring it back | Low |
| `mining.spread_map` | Needs a known Efficient Miner level. Until the HotM menu was opened once, or with `mining.hotm` off, it does nothing and does not say why. Before, an unknown level still worked | Medium, a decision |

## On, but nothing speaks up by default

`world.diana_loot`, `world.diana_magic_find`, `world.diana_rates`, `world.mcgrubber` and `mining.weight`: card hidden and lines off. Values and
trackers still run, and the first three, McGrubber and weight say "Add the card in /sbu hud" in their description. This follows rule 4 of settings-search.md.

## Defaults that touch something Marc said (not changed)

- `docs/decisions.md:376` "Every moment gets a sound": gone by default for the pickaxe ability being ready, the start of a Goblin Raid, the
  early Rift time warnings and `mining.dailies.sound`.
- `docs/design/overhaul/feedback-round10.md:15` "liberal" with defaults in the HUD editor: these cards now start hidden: Diana loot, Magic Find and odds, McGrubber, Zone border, Spread map, Mining weight.
  The meaning was asked there; no answer found.

## Checked, nothing to fix

- Settings and layout files: neither format changed, and no setting id or type in world and mining did. A card the player moved keeps its saved entry, so
  a new hidden start does not touch it. A card moved on one island only stays there and is hidden elsewhere.
- `CardSwitches` listens to nothing, so it cannot loop with presets or overrides. Reset keeps the card's place.
- Search: empty, filler only, regex characters, emoji, Chinese, Turkish capital I and 21 nonsense words, on all 501 features: no error, at most
  121 ms, usual queries 3 to 18 ms, only when the text changes. Nothing is searched per frame.
- "More": keeps focus by row, closes with Left, scroll stays in range (read, not run in the game).
- Tia's relays: the click hook only watches, and nothing in the feature sends a click, a command or chat. All other sound listeners filter by id, so listening
  to every sound for half a second does not reach them. The texts match SkyHanni's `Relay.kt`, `TiaRelayWaypoints.kt` and `TiaRelayHelper.kt` as cited.
- Urgent ones still loud: last Cold level, last 20 s of Rift time, Rift collapse, Shy, Volt, own rare Diana mob. The mineshaft entrance warning is off, its countdown stays on the mining card.

## Not covered

No game run: focus, scroll, `Segmented` widths and the menu click hook were only read. Of the world and mining features only the changed parts were read whole where they
are small (relays, Diana hunter, Rift time, Spread map); the rest as diffs.
