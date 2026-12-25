# Sweep 02-combat-b: combat classes E to K

Each test below failed on the old code and passes now. Full combat tests: 1257, no failure.

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| Medium | With Kuudra health switched off, nobody published the tier. On Infernal the shared phase jumped to "done" at Elle's POW line, so danger warnings and the overview stopped before the lair. The overview showed the Basic route, "Go stun" came on Basic too, and a finished run did not count for the daily quests | `KuudraPatterns.tier` reads the sidebar when the value is missing. Used by supplies, overview, build and Crimson quests | `infernalReachesTheLairWithKuudraHealthOff`, `infernalRouteWithKuudraHealthOff`, `basicNeedsNoStunnerWithKuudraHealthOffEither`, `kuudraRunCountsWithoutKuudraHealth` |
| Low | `/sbu tracker reset combat.kuudra_profit` left the old session on the card. The next claim was added to it, and the start of the new session was never saved, so after a warp the hourly profit was near zero | The ledger follows the reset within a second and before a claim | `trackerResetStartsANewSession` |
| Low | Arrow poison with scope `bow_held` (not the default) said "No arrow poison!" again after every warp | What was said is kept through a warp and forgotten on a profile switch | `aWarpDoesNotRepeatTheWarningForTheHeldBow`. `theNextRunHearsAboutArrowsReadLate` guards the new code and also passed before |

`CrimsonQuests` belongs to 02-combat-a. Only its one line that reads the tier was changed, as it is the same fault.

## Read without a fault

Egg sacs, End fight lines, Endstone Protector, Ender Nodes, Enderman sounds, Etherwarp, faction quest book and card, Family,
Ferocity baseline, fight clock, Fire Freeze, Force guide, Ghosts, glyph tracker, head aim, pressure and waves, Healing Melon,
healing pools, health label, highlight names, kill check, key book, card and shop, Kuudra chest and chest value, danger,
Fresh Tools, health, keys, perks, priority, spots, steps.

`FightRecords` was read except its last method, `summary`. `KuudraPerkPatterns.properties` and the settings' words were not read.

## Only live Hypixel can settle

- **Infernal order.** With Kuudra health off, play one T5: the overview must say Lair after POW and Danger must stay.
- **Ballista without its total.** When only one pile shows a number and it is 100%, the estimate is 100 and "Ballista built"
  comes early. Record a build phase and check that the total tag is always in sight.
- **Protector tab.** If the tab still says "Imminent" after the Protector has risen, the card steps back. Record the widget.
