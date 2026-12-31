# Marc's review sheet

Everything waiting on Marc, as of 2026-12-28. Update this file when an item is answered or done.

Marc answered 100 choices on the [Holiday catch-up page](https://claude.ai/artifact/3QHR5n9t2gLWuQkWkFgxh3) (private to Marc) on 2026-12-28. They are in
[decisions.md](decisions.md), and the work from them is tracked in [#160](https://github.com/Maltenn/SkyblockUltimate/issues/160), [#1577](https://github.com/Maltenn/SkyblockUltimate/issues/1577), [#1578](https://github.com/Maltenn/SkyblockUltimate/issues/1578), [#1579](https://github.com/Maltenn/SkyblockUltimate/issues/1579) and [#69](https://github.com/Maltenn/SkyblockUltimate/issues/69). **What is left are mostly
hands-on steps.** The page has each one with its commands.

## Helps most

- [ ] **Play the quick test** (27 to 60 min, [#1016](https://github.com/Maltenn/SkyblockUltimate/issues/1016)). Start a screen recording, join SkyBlock, `/sbu playtest start quick`, stop whenever you
  like. Nothing built since 2026-12-21 has been played on live Hypixel. Three answers wait for it: one dungeon card instead of about three, the
  secret chime only for the last secret, and no line for Bits or summary after a corpse, Nucleus run or fossil.
- [ ] **Try the new launcher on Windows** (15 min, [#688](https://github.com/Maltenn/SkyblockUltimate/issues/688), [checklist](launcher.md#before-a-launcher-release-windows-check-about-15-minutes)).
  A new launcher is published only after this.
- [ ] **Send Lucas the message** (2 min). Six things wait on Lucas: a setup for Featured, [#1365](https://github.com/Maltenn/SkyblockUltimate/issues/1365), [#92](https://github.com/Maltenn/SkyblockUltimate/issues/92), [#155](https://github.com/Maltenn/SkyblockUltimate/issues/155), [#60](https://github.com/Maltenn/SkyblockUltimate/issues/60) with [#96](https://github.com/Maltenn/SkyblockUltimate/issues/96), and [#79](https://github.com/Maltenn/SkyblockUltimate/issues/79).

## On your PC

- [ ] **Launcher update key** (10 min, [#144](https://github.com/Maltenn/SkyblockUltimate/issues/144), [marc-steps §3](guides/marc-steps.md)). The content key is done.
- [ ] **Discord app for the game status** (5 min, [marc-steps §7](guides/marc-steps.md#7-discord-application-for-rich-presence-qol-discord)).

## In the game

- [ ] **Your picks for the look** (10 min, [#1580](https://github.com/Maltenn/SkyblockUltimate/issues/1580)), once a version after alpha.34 is out. `/sbu tour` goes through every choice. Two to decide while
  you look: cards docked in Vanilla too, or separate there? Hearts and XP bar stay behind the death screen, or go as the hotbar does?
- [ ] **What changed in alpha.34** (10 min): `/mobtypes` while recording, and our times for Storm, Bladesoul and Ashfang.
- [ ] **Sea Creature Talisman and Ring recipes** in the Sponge collection (2 min, [#1561](https://github.com/Maltenn/SkyblockUltimate/issues/1561)).
- [ ] **Two menus and one enchanted drop** while recording: Manage Chips, Your Bazaar Orders (5 min, [#1437](https://github.com/Maltenn/SkyblockUltimate/issues/1437)).
- [ ] **FPS** with `/sbu perf` off, light and strong (15 min, [#123](https://github.com/Maltenn/SkyblockUltimate/issues/123)). Light becomes the default if it gains 10 % and keeps every name tag.
- [ ] **Smart skip and far terrain** in the Hub, on and off (10 min, [#1458](https://github.com/Maltenn/SkyblockUltimate/issues/1458)).
- [ ] **Try a ready-made setup**: `/sbu pack featured` (3 min, [#1507](https://github.com/Maltenn/SkyblockUltimate/issues/1507)).
- [ ] **When you come across it** ([#1016](https://github.com/Maltenn/SkyblockUltimate/issues/1016)): a warp with a timer running, rejoining a dungeon, F7 devices, Kuudra supplies, the Museum page, Bazaar tax on
  a claim, a Diana burrow after a kill, time in Limbo.

## Before the closed beta

- [ ] **Website, not yet:** you decided on 2026-12-30 that it goes online after new screenshots. Once they are in, put it on Cloudflare Pages ([#81](https://github.com/Maltenn/SkyblockUltimate/issues/81), steps in [website/README.md](../website/README.md)).
- [ ] **Update the running backend** (30 min, [#101](https://github.com/Maltenn/SkyblockUltimate/issues/101)). `git pull --rebase`; in `tools\backend`: `npm ci`, `npm run db:migrate`, **then**
  `npm run deploy`, then `<address>/v1/health` must say `"ok":true` and `"limits":true`. For party voice the server needs an AFK
  channel and the bot **Manage Channels**, **Create Invite** and **Move Members** ([README, step 7](../tools/backend/README.md)); that can wait for the
  new server. Admin commands: [discord.md](discord.md#backend-admin-commands).
  This also brings the live party finder ([#100](https://github.com/Maltenn/SkyblockUltimate/issues/100)). Then send the address to your assistant: it goes into
  `BackendAddress.ADDRESS`, and "Not open yet" leaves the text of the setting. Until then the mod sends nothing.
- [ ] **Limit the Discord to-do commands to Developers** (2 min): in `tools\discord`, `npm run deploy`. Nothing to set in Discord.
- [ ] **Privacy** (20 min, [#102](https://github.com/Maltenn/SkyblockUltimate/issues/102)). Accept Cloudflare's Data Processing Addendum ([marc-steps §5](guides/marc-steps.md)). Read the privacy page once: it must
  name the 18 months without a sign-in, purchase records after a deletion, the admin log (two years), reports (a year at most), Discord voice, that
  worn items are visible to others, and that a ban and the account id stay after a deletion with no end date. A native speaker for each language
  looks over the [blocked word list](../tools/backend/src/words.json).
- [ ] **Windows code signing** (1 h, then wait, [#144](https://github.com/Maltenn/SkyblockUltimate/issues/144), [marc-steps §2](guides/marc-steps.md)). About $10 a month. Start one or two weeks before the first public build.
- [ ] **Ko-fi and GitHub Sponsors** (20 min, [#82](https://github.com/Maltenn/SkyblockUltimate/issues/82)). Once the beta has a date.
- [ ] **New Discord server for players** ([#1579](https://github.com/Maltenn/SkyblockUltimate/issues/1579)). An assistant writes the plan first.

## Lucas's part

Progression design is the top priority and Lucas's: the first quest chain ([#92](https://github.com/Maltenn/SkyblockUltimate/issues/92)) is not written yet.
