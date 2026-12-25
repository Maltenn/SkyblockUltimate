# PR 1495: items, mining, everyday, core, domain, platform (2026-12-25)

| Where | What was wrong | Now |
| --- | --- | --- |
| `MuseumPanel` | "Show the way" was offered for 13 shops that `/sbu area` has no place for (Odawa, Pesthunter Phillip, Chipper McPickaxe, the Argofay traders, `ttemme .rD` and others), so a click only gave an error line | No button there. `MuseumRankingTest` compares every shop of the bundled recipes with the bundled places |

Which of the 13 sell something the Museum takes was not checked: Hypixel's item list was not reachable.

## Checked, nothing to fix

- Facts against the guides: Pet Score points, Quick Forge and Molten Forge, 5% orbs per Enchanting level and the bottle sizes, the 10 Raffle tickets, night of the spooky mobs, Mining pet XP without the 1.5.
- Recipes: only the 12 Fishing Minions and the Crystal Hollows scroll are gone, three shop rows changed as documented, every Forge recipe has a tier that both readers understand, no output is listed twice, no recipe still needs a Fishing Minion.
- Forge: free slots kept per profile and over a warp, cleared on a switch. Raffle: one reminder per server, tickets read again when the profile comes late.
- Kat and Pet Score: no advice unless the pages add up to Hypixel's number; searches are left out; kept per profile.

## Open

- After a warp, "Cheap way" in the Pets menu knows Kat's steps only for pages opened since then. What it says is true, but a cheaper step can be on another page.
- `NO_FUEL` (empty fuel slot of a minion) and the shortest form of `Tickets:` are unproven and marked so in the code.
