# Fifteenth pass: PR 1205, combat, everyday, api and domain

Quiet Arachne chat, Brood name tags, Blazetekk radio lines, Fruit Bowl, and the recording guide, hints and menu types.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Bosses card (`AreaBosses`), medium, older than this PR | Every `[BOSS] Arachne:` line counted as her arrival, also `Ahhhh...A Calling...` and `The Era of Spiders begins now.`. If they come with the summoning, the countdown jumped to "Alive" and the spawn line, sound and rule came about 20 seconds early. The Arachne card already read them as summoning, so the two cards disagreed. | The two awakening lines leave the countdown running. The next boss line is the arrival. |
| Fruit Bowl (`FruitBowl`), low | After a warp the bowl is read before the profile id. A new bowl was then noted under no profile, so finishing it within five minutes of the last one said nothing. | The new bowl is noted again when the profile id arrives. |
| `docs/better-than.md`, text only | The merge kept two Arachne rows that contradicted each other. | One row. |

One regression test for each code fix (`AreaBossesTest`, `FruitBowlTest`). Both fail without the fix.

## Checked, nothing to fix

- **Swallowed chat (Arachne):** off by default. Only whole-line matches are hidden, so players quoting a line stay. Your own placement, damager place, final blow and Your Damage stay, with and without a rank. With the area or your name unknown, more is shown, not less.
- **Stuck filter:** the result ends at the closing bar, the first foreign line, after two seconds, in the Sanctuary, on a warp, a profile switch or the switch itself. Hidden lines still reach timers, records and rules.
- **Callings 1/4 to 3/4:** neither card starts a countdown on them.
- **Brood tags:** off by default, only in a fight with two or more Broods in range. The nearest stays, an unclear stack is left alone, a changed health text is matched again on the next read. Fight end, switch and warp give the tags back. Counting and outlines read the entities, not the drawn tags.
- **Radio:** the filter is asked once per line, so its state cannot advance twice. Drops stay in chat with every destination. The hidden first line after a warp is documented behaviour.
- **Fruit Bowl profiles:** players asked before the id is known join the right profile's list, a profile switch loads the other list. At most 300 players, damaged saves keep the readable part, ranks are cut off, the tick uses the account name and not the drawn one.
- **Domain:** City Project lines are only read when slot 4 says so. The Chocolate Factory reader is unchanged. The brewing stand and Harp titles match whole titles. The session change only registers patterns.

## Needs a live check or a decision

- When the two awakening lines come. No recording has them. If one of them is the arrival itself, the spawn line now comes with her next sentence.
- The order and lines of Arachne's result, the 1/4 to 3/4 Callings and the final blow line (no reference). The bar above ARACHNE DOWN! stays, as documented.
- Whether the sidebar says "Arachne's Sanctuary" at the altar itself. SkyHanni uses its own map, not the sidebar. If it does not, `quiet_outside` hides her speech during your own fight.
- The full Brood name tag. If Hypixel writes old colour codes into the tag text itself, the tag is not recognised and stays visible.
- The Fruit Bowl's real lore. A player who changes profile keeps the tick from the old one (`mark` switches ticks off).
- `/sbu guide` lists the two Fruit Bowl lore patterns as things to capture but cannot tick them off. By reading, other lore patterns outside the Chocolate Factory and City Project have the same problem. Not changed, it is a guide decision.
