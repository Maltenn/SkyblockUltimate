# What the long silent recording taught (PR #1701)

- A mob's name tag stays about a second at 0 health after its body is gone, with an id of its own: that is no new mob. A tag alone never proves a spawn at 0 health.
- A grind repeats every notice each 15 seconds: say it once (`ChatAlerts.routine`, `SlayerWrong`), but never hold back what the player set up by hand.
- A card opened without its subject is empty, never the numbers for the HUD editor: `MadeUpCardsTest` in `bench` checks every card with an activity signal.
- Every foraging guide keeps its last way for about two seconds while none is known (`RoundLead`). A guide of its own needs the same, or its line blinks.
- Findings with numbers: [docs/guides/capture.md](../guides/capture.md).
