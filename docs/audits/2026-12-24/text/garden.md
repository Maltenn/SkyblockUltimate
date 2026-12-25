# Game text: garden (features/garden)

Checked against our recording of 2026-12-14 and the reference mods, for text merged since 2026-12-21.

| | Count |
| --- | --- |
| Patterns checked | 75: the 53 on the list, 17 of the Fortune panel and 5 of the farming weight that the list did not name |
| Text or match changed | 3 (one of them a hidden read that is now a pattern) |
| Relabelled to VERIFIED or OBSERVED | 32 |
| Still UNVERIFIED | 5 |
| Hidden reads that were wrong | 1 |

The other hidden reads (crop and pet names, item ids and data keys, sounds, slots, the plot grid, `/tptoplot`) agree
with the recording or with SkyHanni, Skyblocker or Skysoft.

## Fixes

| Key or file | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `menu.garden.weight_family` (`FarmWeightReaders`) | The farming weight read pest kills only on a page called exactly "Garden", so it most likely never read them. | The recording's Bestiary menu has the item "The Garden", and the item "Your Island" opens "Bestiary ➜ Your Island". The Garden page itself is not recorded. | New pattern, accepts "The Garden" and "Garden"; UNVERIFIED |
| `menu.garden.shop_item` | A cost with ™ in its name made the whole trade unreadable. | Names with ™ in the recording ("InfiniDirt™ Wand" at Anita). No cost line with ™ is recorded. | ™ allowed in names |
| `tab.garden.contest_top` | "Top 100%" did not match. | Skyblocker JacobsContestWidget.java takes any number. | Three digits allowed |

Pest spawn chat now has examples with the icon; they matched before. Sources named three SkyHanni files that no longer
exist (ScoreboardPattern.kt, ScoreboardEventJacobContest.kt, SkyMartCopperPrice.kt); replaced by the current ones.

## Not proven

| Key | What depends on it |
| --- | --- |
| `sidebar.garden.contest_collected`, `sidebar.garden.contest_bracket` | The whole contest medal pace: no reference mod reads these two lines |
| `menu.garden.contest_score` | Own scores in Your Contests. SkyHanni proves "Your score: ", not the number after it |
| `menu.garden.weight_family` | Pest kills in the farming weight |
| `menu.garden.plot_ready` | Only a plot that has no other sign of being ready |

Proven by a reference but with examples we made ourselves: `contest_threshold`, `contest_top`, `dna_title`, `dna_strand`,
and the SkyMart page names (only the start "SkyMart " is proven).

## For others

- `garden.visitor.offers_accepted` has no thousands comma. The Logbook copes through a second pattern; the visitor marks
  would miss a visitor with 1,000 or more accepted offers, if the game writes a comma there (not proven).
- Tests: `:features:garden:test`, 631 tests, green.
