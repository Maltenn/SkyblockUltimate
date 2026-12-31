# Hypixel rules that bind a client mod

Checked 2026-12-14 against Hypixel's own pages. Summaries are paraphrased; read the originals
before a release, because they change. Not legal advice.

## Sources (primary)

| Page | Last updated (as shown) | URL |
| --- | --- | --- |
| Allowed Modifications | 2023-02-03 | https://support.hypixel.net/hc/en-us/articles/6472550754962 |
| Hypixel Server Rules | 2024-12-09 | https://support.hypixel.net/hc/en-us/articles/4427624493330-Hypixel-Server-Rules |
| Hypixel SkyBlock Rules | 2024-05-06 | https://support.hypixel.net/hc/en-us/articles/4508088842898-Hypixel-SkyBlock-Rules |
| Admin post "Update to Disallowed Modifications - QoL Modifications" | 2021-03-26 | https://hypixel.net/threads/update-to-disallowed-modifications-qol-modifications.4043482/ |
| API Policy (Public API) | 2026-11-18 | https://developer.hypixel.net/policies |
| Mod API (README and wiki FAQ) | version 1.0.2 | https://github.com/HypixelDev/ModAPI |

Not yet confirmed from a primary source: the report that SkyBlock only accepts the two newest
Minecraft versions (seen in a third-party article citing January and February 2026 announcements).

## 1. Mod rules

**Allowed Modifications.** Only four categories are allowed: client performance, aesthetics,
cosmetic HUD (no information the player would not normally have), and brightness. Anything else is
disallowed by default. Explicitly banned: anything giving a significant advantage in any game,
anything automating gameplay actions (auto or burst clicking, macros, auto-sprint, aim assist),
and anything changing how the client communicates with the server. Minimaps, other players' health
or armour and range displays are named as not allowed. Client packs are fine only if every
disallowed feature can be fully turned off. All mods are used at the player's own risk.

**Server Rules.** "Unfair advantages" lists disallowed modifications, macros, bug abuse,
exploiting, boosting and scripting, regardless of intent. Chat spam of any kind is chat abuse.

**SkyBlock Rules.** Abusive gameplay, regardless of intent: automation (auto-clickers, macros,
scripts), disallowed modifications, software that exceeds normal use or gathers items or XP.
AFK is only allowed on the own island with the window active, and never by means of
modifications. "Asking players to test a mod" is listed as a common scam.

**2021 admin post (SkyBlock QoL mods).** Mods that alter vanilla behaviour by manipulating the
client or packets are blacklisted. Examples given (not exhaustive): displaying invisible entities,
changing player movement, cancelling vanilla actions such as clicks on blocks or interactions with
players, mobs or NPCs, and automatically interacting with inventories or menus. A later edit says
blocking the dropping or salvaging of certain items is not affected.

**What this means in practice.** There is no whitelist and no approval process. SkyHanni,
Skyblocker and similar mods exceed the strict wording of "cosmetic HUD" and are tolerated; the
practical line the community and enforcement follow is: showing and organising information is
tolerated, acting for the player is not. That tolerance is not a guarantee.

## 2. Command keybinds

Marc's decision (2026-12-14): keybinds that send a command are in scope; many mods have them.
This fits the rules as enforced: a macro is input without a matching button press. Our limits:
one deliberate key press or click sends at most one command, no chains, no repeats while held, no
timers or game events as the cause, a global rate limit, and nothing that clicks in menus.
Under the same limits, a typed short command is replaced before sending so one Enter sends one command.

## 3. Public API policy (developer.hypixel.net)

- **Never ask a player for an API key and never ship one.** The policy forbids sharing a key with
  third parties, entering it into mods (any public mod, allowed or not), and embedding keys in
  distributed code.
- **Proxying the Public API for third parties is prohibited.** A backend that forwards keyed
  requests for our users (the model noted from Skyblocker in comparison.md) is against the written
  policy unless Hypixel approves it. Do not plan on it.
- Keyless endpoints exist for frequent polling (the `resources` and SkyBlock bazaar, auctions and
  similar public endpoints). A project using only keyless endpoints needs no registration.
- No continuous polling of player data to build stat histories or session tracking.
- Cache as much as practical.
- Must not harm game integrity, create unfair advantages, de-anonymise nicked players, or exist to
  track specific players. Must state it is not affiliated with or endorsed by Hypixel.
- Monetised projects on keyed endpoints need a Production application and a free tier.

Consequence for us: the mod uses keyless endpoints plus what the client itself sees. Player data
beyond that (other players' profiles, the own profile via API) is not available without either
Hypixel's approval of a backend or a future official route. Features must not assume it.

## 4. Mod API (plugin messages)

- Official client-server channel for data about the active player (location, party info, player
  info). Use the official Fabric mod as a required dependency; players install the official jar.
  Hypixel advises against own implementations and detects conflicting ones.
- Event packets (for example location) are subscribed once per client lifetime; the server keeps
  only the latest registration.
- Requests have per-packet cooldowns shared between all installed mods: if two mods ask for the
  same packet close together, only one answer comes back. Our code must tolerate a missing answer
  and must listen to answers other mods triggered.

## 5. Design rules derived (see architecture.md §10)

1. Information and display only; no input, movement, packet or menu-interaction capability in the
   API. Three things a player's own press may do besides a command (Marc, 2026-12-28 and 2026-12-30, [decisions.md](../decisions.md)), off by default, with one exception named below:
   - **Own movement and break keys while holding a farming tool** (`garden.farm_keys`, api `ToolKeys`). One key stands for one of the
     game's own actions, for as long as the player holds it. A feature only says when the keys count; it cannot press, hold or release one.
   - **One key press clicks one slot of the open menu** (`items.page_keys`, api `MenuKeys`). A feature only names the slot; the
     platform clicks it once, from inside the key press, through the game's own click, so item guards see it.
   - **One click on a row of our panel clicks one slot of the open menu** (`items.frequent_pets`, api `PanelPart.press`). The same single
     click by the platform, only while the slot still holds the item the row shows. Two steps (turn the page, then summon) are two clicks.
     **On by default for this one feature** (Marc, 2026-12-30: "on by default for everyone"). His yes covers no other: every other feature that
     clicks stays off, and the build refuses one that is not named in `RulesRating.mayStartOn`.

   The line: one press is at most one action the player asked for. Never a series, never held or repeated for the player,
   never toggled, never sent by itself, by a rule, a timer or a game event. Hypixel has not confirmed any of them; the kill switch covers all.
   Guards may stop a first click (Inferno minion fuel, Garden visitors); the second one always goes through.
2. One outbound gateway; one command per deliberate input.
3. Nothing hidden revealed (no invisible entities, no through-wall information the game hides).
   What that means for marks (settings and marks searched on 2026-12-25): marks that follow a mob or a player stay behind
   walls. A *place* may show through them when the game or the player gave it (a door on the held map, a message or cue that
   told where, an own waypoint or route), and so may fixed public places outside dungeons (Fairy Souls, relics, named areas).
   Dungeon secrets from our list may not: walls hide their marks, names and lines, also a faint direction.
   The map of the ground behind guide lines (#1612) holds only where a player can stand, without block names, and only leads
   to a place that is known already. It must never draw, list or count what lies around.
   Evidence follows the same rule as the mark: what happens at a mob behind a wall may not name it either ([example](#the-possessed-wolf-of-sven-tier-v)).
4. Rules rating per feature, grey features off by default, remote kill switch.
5. Keyless public endpoints only, cached; no keys; no proxy backend.
6. Official Mod API implementation, tolerant of shared cooldowns.
7. "Not affiliated with Hypixel" in README, mod description and settings screen.
8. A guard may stop the player's own first click when it would lose something valuable, also by default (Marc, 2026-12-28, for the
   Inferno Minion's fuel). The line: only that one click, only where we know what it costs, one line says why, the same click again
   within three seconds goes through, and nothing is ever sent, changed or clicked in its place.
9. A carry tracker may count for the player, off by default (Marc, 2026-12-28). Hypixel lists boosting as disallowed, so the line
   is: it only counts what the game already shows and keeps notes. It never sends, copies or offers a message, writes no advert or price text, finds no
   customers, and other people's names stay on the PC.

## 6. Single features that were doubted

### The possessed wolf of Sven Tier V

`combat.packmaster`, checked on 2026-12-31 because of a [forum thread of 22 December](https://hypixel.net/threads/can-we-finally-get-a-clear-ruleset-for-what-skyblock-mods-are-allowed-to-do.6185305/)
(players only, no staff answer). The complaint: mods track the boss while it is invisible, and in phase 2 a player only sees that one wolf acts differently.

**Verdict: tolerated, stays on by default, now only for wolves in sight.** Marc had approved the outline on 2026-12-28.

- It marks a wolf that the game shows, never the boss itself. The mod never reads an invisible body, and a name tag only while the game draws it.
- Its clues are open to every player: the boss's name tag over a wolf, soul particles, attacks and sounds only a possessed wolf makes. Hypixel wants the wolf to be found: a patch
  note says some chiefs move differently while possessed "to make it easier to identify them".
- What was wrong: the mark itself stopped at walls, but the clues did not. A tag, particles or a sound behind a wall could name the wolf on the card, as a value and in a rule. That is fixed.
- What stays doubtful: the mod is faster than a player who watches. That holds for every solver, and Hypixel has not said where the line is. If staff ever call it out, the kill switch turns it off at once.
- Not known: whether the tag is drawn at all in phase 2. If it is not, the mod names no wolf there.
