# Marc's review sheet

Everything waiting on Marc's review, decision or direction, as of 2026-12-17. Grouped by urgency; each item has its context, the recommended option and links. Interactive page: https://claude.ai/artifact/UFVYNNoKi9v54FN5FnEkM7 (tick items off there). Update this file when an item is answered.

32 items. *2026-12-19: Meeting topics 2 answered and removed (decisions.md).* *2026-12-24: data from other mods answered (yes, with licence and credit).* *Both price additions merged and Bobby approved, 2026-12-24.*

## Answer now

Work is waiting on these.

### 1. Overhaul walkthrough 4

*Marc · 30 min*

The three looks (Overhaul, Lite, Classic) with the first-launch tour, animated health and mana bars, icon HUD with Profit/h, chat tabs, HUD editor drawer and NPC dialogue are in your Prism instance. Mocks: 3 grid SkyBlock menus, pause D, tooltips on 12 items, a denser title world.

**Recommended:** Answer the looks first, then the mocks. Grid menu B is the design thread's pick. Paste the copied feedback into the overhaul thread.

Links: [Walkthrough 4](https://claude.ai/artifact/Mvhi9Y9RXvT9MAVT5iwVqP), [#160](https://github.com/Maltenn/SkyblockUltimate/issues/160)

### 4. One live recording session

*Marc or Lucas · about 1 h, or the first 27 minutes of it*

217 parity features have merged, plus milestones 2 and 3, and none of their chat or menu patterns has been checked on live Hypixel. Every one is marked "needs recording".

**Recommended (2026-12-23):** start your screen recording, then `/sbu playtest start quick`: ten steps, the most useful first, stop whenever you like ([the list](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/playtest.md#short-on-time-the-quick-run), needs alpha.12). For everything: one /sbu record pass per area (farming, fishing, slayer, dungeon, mining, Rift), following the in-game /sbu guide. Lucas already owns #60 and #103; send him the list or split areas with him.

Links: [recording guide](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/recording.md), [parity.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/parity.md), [#60](https://github.com/Maltenn/SkyblockUltimate/issues/60), [#103](https://github.com/Maltenn/SkyblockUltimate/issues/103)

### 5. Switch on the Discord name map

*Marc · 2 min*

Both Discord ids are in the bot, but /start and /next only use them after a deploy.

**Recommended:** In G:\SkyblockUltimate\discord-bot run npm run register, then npm run deploy.

Links: [marc-steps §0](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/marc-steps.md)

### 6. Shared dungeon secrets and small editor edits

*Marc · 2 min*

**First:** may players import Odin packs (#1042)? Their own routes can be shared by code since #1369. (A dungeon room browser stays on hold without a question for you: the only room layouts found come from a GPL project, which our licence cannot take in.)

**Also:** may one line in `ContainerStyle` let `items.inventory_tidy` hide the 2x2 crafting grid (#1073)?

### 7. Seven rule and privacy calls

*Marc · 6 min*

The Inferno minion fuel guard stops your first click on the fuel or the pickup button so you do not lose it. Keeping the SkyBlock resource pack between servers answers the pack request without reloading. Hypixel's rules do not clearly allow either.

**Recommended:** Leave the guard off by default, as it is now, and keep the resource pack feature on hold.

**Also:** a carry tracker (`combat-carry`) would count slayer, dungeon and Kuudra runs per customer. It sends nothing and SkyHanni has one, but Hypixel's rules list boosting as disallowed. The brief is ready; it stays on hold until you answer.

**Also:** a visitor guard (`farm-visitor-guard`) would stop your first click when you are about to refuse a rare Garden visitor or accept a loss, like the Inferno guard. On hold until you answer.

**Also:** may players set other movement and break keys that count only while they hold a farming tool (`farm-keys`)? One key stays one action, nothing is held or repeated for them, and SkyHanni has it. Our own rules say the mod has no part in input or movement. On hold until you answer.

**Also:** may one key press click one slot of an open menu? It would let the arrow keys turn pages in the Auction House, as Skyblocker does. One press, one click, never a series. On hold until you answer.

**Also:** Discord status could show a button to your SkyCrypt profile, as SkyHanni's does. Everybody on Discord could then see the Minecraft name behind it. **Recommended:** leave it out.

### 8. May we ship the SkyShards fusion list?

*Marc · 2 min · [#1438](https://github.com/Maltenn/SkyblockUltimate/issues/1438)*

Its licence is unclear. Our own, shorter list stays in use until you answer. **Recommended:** ask its author.

### Decided for now, Marc can change it (2026-12-25)

Five features close to a rule or a matter of taste, decided by the assistants while Marc was away:

- **Places where Mineshaft corpses can lie** (a published list): not built, it narrows the search a lot. The distance the game's own sound gives stays.
- **A full-screen world map** of places you know: not built. Hypixel's rules name minimaps as not allowed.
- **Where to aim at the M7 dragons:** not built, close to aim help.
- **An outline on what a Sven boss has possessed:** already there (`combat.packmaster`). In the game it is one of its wolves, never a player. Only in your own fight, never through walls.
- **Zorro's Cape:** one question before you claim contest rewards without it, never a block, with a switch.

## This week

Your accounts, keys and PC.

### 1. Launcher signing keys

*Marc · 15 min*

The content-signing key and the updater key unblock signed mod lists and launcher self-update. Private halves go only into GitHub secrets and a written backup.

**Recommended:** Follow marc-steps §3 on your PC; paste only the public keys on #144.

Links: [#144](https://github.com/Maltenn/SkyblockUltimate/issues/144), [marc-steps §3](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/marc-steps.md)

### 2. Measure the performance pack

*Marc · 15 min*

Your rule: light becomes the default if it gains 10 % FPS and keeps every name tag.

**Recommended:** Compare /sbu perf off, light and strong in the Hub, Dungeon Hub and Garden; post the numbers on #123.

Links: [#123](https://github.com/Maltenn/SkyblockUltimate/issues/123), [performance.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/performance.md)

### 3. Settings presets and Advanced mode

*Marc · 10 min*

Minimal, Balanced and Everything presets shown first, with an advanced mode. The plan merged (PR 177); you said all three must look and feel great.

**Recommended:** Try each preset in game during walkthrough 4 and say which one is the default.

Links: [#175](https://github.com/Maltenn/SkyblockUltimate/issues/175), [settings-presets.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/settings-presets.md)

### 4. Overhaul polish list

*Marc · 5 min*

Nine leftovers from the overhaul spec: pixel font in chat and text fields, status effect boxes, HUD under the boss bar, editor overlap, small screens, hotbar restyle, and more.

**Recommended:** Let the overhaul thread take them in order, chat font and boss-bar overlap first. Reorder only if something bothers you more.

Links: [#173](https://github.com/Maltenn/SkyblockUltimate/issues/173)

### 5. Guides waiting on Fandom and video checks

*Marc · 0 min*

Five guides are drafts (Abiphone, SkyBlock Level, first day, fairy souls, islands and travel scrolls). Fandom and YouTube block cloud fetches, so checks need the Claude desktop app open on your PC.

**Recommended:** Leave the Claude desktop app open overnight so the scheduled runs can use its browser. Nothing else needed.

Links: [guides README](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/game/guides/README.md), [#193](https://github.com/Maltenn/SkyblockUltimate/issues/193)

### 6. Even quieter defaults

*Marc · 5 min*

New players now start with almost nothing on screen ([how](settings-search.md)). These would go further, but touch cards or
looks you picked or liked, so they are not changed:

1. Skill XP card hidden until you add it: the action bar already shows the gain.
2. Party card only while someone needs help, instead of the whole time you are in a party.
3. Event reminders for the two or three events you care about, not all seven.
4. In a dungeon, one card instead of about three: the Teammates card repeats the scoreboard.
5. No secret chime on every secret, only on the last one in a room.
6. No line for Bits you gain and no chat summary after each corpse, nucleus run or fossil.

One choice to confirm: in Classic, extra tooltip lines (craft cost, pet leveling, changed-line star) now wait for Shift.

**Recommended:** Yes to 1, 2, 3 and the Classic tooltips; leave 4 to 6 as they are until you have played with them.

---

### 7. Options that overlap

Found while reading every setting (#1375, PRs 1425 and 1484). Nothing here is changed yet; each one is a yes or a no.

- One Wardrobe feature instead of Loadouts and Overview?
- One shopping list instead of Craft plan and Buy list?
- One fishing clutter feature instead of two?
- Hiding chat lines only in Chat filter, not in the chat look as well?
- One Bits card instead of two (`items.cookie_bits`, `everyday.bits`)?
- One size for all cards in the HUD editor?
- Color-blind colors as a step in the setup tour?
- Off at the start: slayer level alert, sound for other players' rare catches, sound of the Diana lobby warning?
- Ask before `/sbu find forget all` too? The other commands that delete what you typed yourself already ask first.
- Distances as "blocks" everywhere? Today cards say "m" and settings say "blocks".

**Recommended:** Yes to all but the last. "m" is shorter on a card.

### 8. Pack browser

*Marc · 5 min*

Your idea of a browser for other players' setups, with a Featured tab for creators. Featured is built (`/sbu pack featured`) with three samples of ours. Community is a plan.

**Your part:** say what to change, and which creators to ask first (Lucas?). With Lucas: should Community get a report button (plan, section 8)?

**Recommended:** Community opens with the online service at the beta.

Links: [Mockup](https://claude.ai/artifact/FNyCQVQp58ogz91ScrNbVX), [plan](design/pack-browser/README.md), [#1507](https://github.com/Maltenn/SkyblockUltimate/issues/1507)

## Before the closed beta

Money or accounts; no rush today.

### 2. Windows code signing

*Marc · 1 h, then wait*

Azure Artifact Signing, individual validation, about $10 a month. Needed for the first public launcher build; the closed beta can run unsigned.

**Recommended:** Start it a week or two before the public build; identity checks can take days.

Links: [#144](https://github.com/Maltenn/SkyblockUltimate/issues/144), [marc-steps §2](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/marc-steps.md)

### 3. Update the running backend

*Marc · 30 min*

Sign-in, profiles, cosmetics sync, party finder, client ownership and the Discord admin commands are built and tested. The version you
deployed on 2026-12-14 is older; the code from 2026-12-24 needs new database tables, so the order matters.

**Recommended:** `git pull --rebase`; in `tools\backend`: `npm ci`, `npm run db:migrate`, **then** `npm run deploy`, then open `<address>/v1/health`: it must say
`"ok":true` and `"limits":true`. After that:

- In Discord, give the bot **Manage Channels** and **Create Invite**, and hide the party voice channels from everyone else.
- For the admin commands (optional), follow [discord.md](discord.md#backend-admin-commands), then try `/sbu-audit`.

Links: [backend README](https://github.com/Maltenn/SkyblockUltimate/blob/main/tools/backend/README.md), [#99](https://github.com/Maltenn/SkyblockUltimate/issues/99), [#101](https://github.com/Maltenn/SkyblockUltimate/issues/101)

### 4. Privacy before the beta

*Marc · 20 min, plus a native speaker per language*

Rate limits are now in the backend itself, so no Cloudflare dashboard rules are needed. Left: accept Cloudflare's Data Processing
Addendum, and check that the privacy page names what the backend keeps: 18 months without a sign-in, purchase records after a
deletion, the admin log (two years), reports, Discord voice, and that worn items are visible to others. Someone who speaks each language
should look over the [blocked word list](../tools/backend/src/words.json).

The page must also say this about bans: a banned player can still export and delete their data. After a deletion we keep their account id
and the ban, with no end date, or deleting would lift it. The admin log keeps its lines about the ban for two years, and a report nobody has
handled yet stays until it is, a year at most. If you would rather let old bans run out, say after how long.
The hidden (shadow) flag is kept the same way, and neither the export nor the delete tells the player; the page should at least say that
moderation records exist and whom to ask.

**Recommended:** With the backend update above.

Links: [#102](https://github.com/Maltenn/SkyblockUltimate/issues/102), [marc-steps §5](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/marc-steps.md)

### 5. Ko-fi and GitHub Sponsors

*Marc · 20 min*

Decided: you hold both, set up at the first beta.

**Recommended:** Leave until the beta date is set.

Links: [#82](https://github.com/Maltenn/SkyblockUltimate/issues/82)

## Direction wanted

Ideas that need a yes, a no or an order.

### 1. Which client features come first

*Marc + Lucas · 10 min*

Ghost guide (#69, mascot #79), mod cosmetics with a free track (#53), ranks and leaderboards (#52), party finder (#56), tutorial videos (#70). All still ideas. The guides menu (#54) is built: `/sbu guides`, [ten guides](guides-menu.md).

**Recommended:** Ghost guide with hub fairy souls first: the fairy souls guide is drafted and it shows the client off. Cosmetics second. Videos last.

**New (2026-12-21):** the ghost guide has a [design](design/ghost-guide/README.md) and an [interactive mockup](https://claude.ai/artifact/3eaGJWmniqXxYE7UnKDnBY) to try before deciding.

Links: [#69](https://github.com/Maltenn/SkyblockUltimate/issues/69), [#53](https://github.com/Maltenn/SkyblockUltimate/issues/53), [#52](https://github.com/Maltenn/SkyblockUltimate/issues/52), [#56](https://github.com/Maltenn/SkyblockUltimate/issues/56)

### 2. Progression design

*Lucas, with Marc · ongoing*

Top priority and Lucas's area. The quest sheet, converter and proof list are ready; the first quest chains (#92) are not written yet.

**Recommended:** Ask Lucas for a date for the first chain; the rules are set (Meeting topics 2, answered 2026-12-19).

Links: [#92](https://github.com/Maltenn/SkyblockUltimate/issues/92), [#51](https://github.com/Maltenn/SkyblockUltimate/issues/51), [progression prep](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/progression/README.md)

### 3. Supporter badge in the mod

*Marc · 1 min*

Decided yes on 2026-12-14; shown by default with a hide switch (2026-12-19). The issue is still labelled idea.

**Recommended:** Turn it into a todo for after Ko-fi and Sponsors exist.

Links: [#83](https://github.com/Maltenn/SkyblockUltimate/issues/83)

### 4. Parity queue order

*Marc · 5 min*

The manager takes rows from the top of the queue: 318 rows still todo. Set any row to marc to keep it, or move rows you care about to the top.

**Recommended:** Leave the order to the manager unless a feature matters to you or Lucas's audience.

Links: [parity queue](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/parity.md)

### 5. Backend rules

*Marc · 5 min*

Each one works today with the default shown. Say only what you want different.

1. A purchase record stays when a player deletes their data, so they keep the client they paid for.
2. The client works offline for 7 days before it must check the purchase again.
3. A ban blocks the online features only; the bought client keeps working.
4. A second order for the same Minecraft account is refused.
5. The backend's off switch also stops purchase checks.
6. The admin log keeps the UUID of a deleted player for two years.
7. A party's voice channel closes when the party fills. **Suggested change:** keep it until its time runs out.
8. A player who never signed in cannot be banned. **Suggested change:** allow it.
9. Any Discord member who sees them can run the older to-do commands (`/done`, `/idea`), which write to GitHub with your token.
   **Suggested change:** limit them to Developer under Server Settings > Integrations.

Links: [backend.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/backend.md)

### 5b. A steady timer for the price updates

*Marc · 10 min*

GitHub starts our price job only every 4 to 7.5 hours instead of every 15 minutes, so auction prices in the mod are hours old. A small Cloudflare timer is ready and costs nothing. It needs a GitHub token that only you can make.

**Recommended:** Yes, follow the three steps.

Links: [marc-steps §8](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/marc-steps.md), [#1277](https://github.com/Maltenn/SkyblockUltimate/issues/1277)

### 6. What the price files count

*Marc · 5 min*

These would change what the price files mean, so they are not built:

1. Clean prices look at single items only, so things sold in stacks come out too high (a Seal Treat Bag showed 30M; per piece from stacks it is 1.17M).
2. Separate prices for New Year Cakes by year, party hats, potions, skinned pets, tool levels and shiny items.
3. A message when prices stop updating for a day. GitHub switches scheduled jobs off after 60 days without a commit.

**Recommended:** Yes to 1 and 3; for 2, start with New Year Cakes and skinned pets.

Links: [prices.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/prices.md)

## Quick tidy-ups

A yes is enough; an assistant does the rest.

### 1. Close Decisions for Marc 2

*Marc · 1 min*

Its three questions (accent blue, card opacity, motion) were replaced by the visual overhaul on 2026-12-15.

**Recommended:** Mark it superseded.

Links: [decisions-for-marc-2.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/decisions-for-marc-2.md)

### 2. Drop the self-hosted runner plan

*Marc · 1 min*

It was a fix for the Actions minutes running out. The repo is public now, so CI is free again.

**Recommended:** Keep the guide on file but don't register a runner.

Links: [runner guide](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/guides/self-hosted-runner.md)

### 3. Close the 15 roadmap-area ideas

*Marc · 1 min*

Issues #26 to #40 list areas that parity.md and the milestone docs now cover row by row.

**Recommended:** Close them, linking parity.md.

Links: [#26](https://github.com/Maltenn/SkyblockUltimate/issues/26), [roadmap.md](https://github.com/Maltenn/SkyblockUltimate/blob/main/docs/roadmap.md)

### 4. Fold the four "beat SkyHanni" issues into parity

*Marc · 1 min*

#117 to #120 only hold still-behind lists for items, slayers, fishing and farming.

**Recommended:** Move what's left into parity rows and close them.

Links: [#117](https://github.com/Maltenn/SkyblockUltimate/issues/117), [#118](https://github.com/Maltenn/SkyblockUltimate/issues/118), [#119](https://github.com/Maltenn/SkyblockUltimate/issues/119), [#120](https://github.com/Maltenn/SkyblockUltimate/issues/120)

### 5. Fix the failing self-test check

*Marc · 1 min*

One dev self-test check (the recording guide count) fails on main for a reason unrelated to features.

**Recommended:** Hand it to the feature manager as a small fix.

Links: [#159](https://github.com/Maltenn/SkyblockUltimate/issues/159)

### 6. Resolve old threads

*Marc · 1 min*

Test build, client split, monetization, launcher, first QoL features and mod study threads still show as waiting, but their questions were answered or moved here.

**Recommended:** Resolve them; this sheet replaces them.

- [ ] Set up the [Discord application and logo](guides/marc-steps.md#7-discord-application-for-rich-presence-qol-discord).
