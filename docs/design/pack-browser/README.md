# Pack browser: use a creator's setup, share your own

**Status:** step 1, Featured, is built (2026-12-25) and shows three sample packs of ours until creators send theirs. Community is a plan. (Marc: "What if we had a built in preset browser so people could upload their configs for others
to use? Maybe even a featured tab for partnered creators". Issue #1507.) [Clickable mockup](https://claude.ai/artifact/FNyCQVQp58ogz91ScrNbVX), source in `mock/` (`node docs/design/pack-browser/mock/build.mjs <out.html>`).

## 1. In short

- One screen in the mod with three parts: **Featured** (creators we work with), **Community** (anyone) and **Mine**.
- It shares **packs**, not look codes. `/sbu pack` ([customization.md](../../customization.md#your-whole-setup-as-one-pack)) already carries
  settings, look, HUD places, widgets, rules and waypoints, shows every change first and has Undo. A look code
  (`SBU1-`, [style-builder.md](../../style-builder.md) section 9) holds the look alone, too little for "what I see in the video".
- **Featured can come first and needs no server.** Community needs the [backend](../../backend.md) to be open to the public.

| Step | What | Needs |
| --- | --- | --- |
| 1, built | Featured, `/sbu pack <name>`, Try it, "Exactly like theirs" | Creators who send a pack. No server, no sign-in |
| 2 | Community tab and Share | The backend public (address, privacy notice, first real sign-in test), report button |
| 3 | Featured in the launcher, a page for each creator on the website | Step 1, website live |

## 2. What the player does

1. A creator says "type `/sbu pack kelpie`". The pack opens, or the player finds it under Featured.
2. The page shows a picture, the parts with their counts and a switch for each.
3. **Try it** puts the setup on the real screen with a small bar: **Hold to see yours**, **Go back**, **Keep**. It uses the backup that
   packs already make. If the game closes during a try, the next start asks again.
4. When the creator changes the pack, players who kept it see "Updated" and the list of changes. **A pack never updates itself.**

**The picture is drawn by the mod from the pack**, as the styles screen does now, for the places the pack has cards for
(Hub, Dungeon, Garden). It cannot lie about what is inside, and there are no uploaded pictures to check.

## 3. What a pack needs before it looks like the video

A pack holds only what its maker changed from the defaults, and leaves the player's other settings alone. So a viewer with
six more cards switched on still sees those six. New switch, on by default for Featured:

- **Exactly like theirs:** every setting and card a pack may change, and that this pack does not name, goes to its default. The change
  list shows them. What packs may never touch (`PackPolicy`: guards, online, Discord, streamer mode, text you wrote) stays untouched.

What still differs, said on the pack's page when it applies: another GUI scale, a resource pack or shaders (named as text, not
installed), other mods, command keys, and sounds. Keys stay out because a key sends commands. **Sounds** could become a part of their own, off
until the player picks it, since viewers hear them in videos.

## 4. Featured: how a pack gets in

- A creator makes the pack in game, saves the file and sends it to us. We read it, then add it to a new data set `packs` in
  SkyblockUltimate-Data: id (the word viewers type), creator name, title, activity, mod version range and the pack as **readable JSON**, so
  a change shows in review.
- It arrives with the signed data release that the mod already downloads and checks every 10 minutes, with a copy in the jar.
- It goes through the same reader and the same `PackPolicy` as a stranger's code. The rule of the data repository holds: data only
  **offers** a setup, and nothing changes until the player presses a button.
- Room: a data release may be 4 MiB unpacked. At most 40 packs of 64 KB each keeps it well below. If it grows, packs get files of their own.
- Only with the creator's yes, under the name they choose. When we pay a creator or give something for it, the page says **Partner**. Creators'
  terms are Marc's and not part of this plan.

## 5. Community: strangers' uploads

**What may go in:** settings, look and HUD places. These hold numbers, switches and colours, no words. Widgets, rules and waypoints hold
free text, so they stay in Featured (we read them) and in codes sent by hand. That leaves the **title** (24 letters) as the
only text anybody writes, and it passes the word and contact filter of the party finder. The activity is picked from a list. No
description, no comments, no ratings.

**Who:** browsing needs no sign-in. Sharing does: the Mojang join check of `BackendClient`, after agreeing in `/sbu privacy`. A pack is shown under the
Minecraft name. At most 5 packs for one player, and 10 changes a day.

**Server checks:** size (64 KB), only the three parts, only plain values, known shape. The mod checks everything again when it opens one,
because the server cannot know every setting of every version.

**Order:** Popular counts accounts that kept the pack (one for each account, so signed-in players only), New is by date.

**Reports:** decided on 2026-12-19: no general moderation, but whatever players do inside our client gets a report path. A public title and
name are that. The party finder's reports are built (table, queue, Discord commands, bans); a pack becomes a second kind of report. Three
reports from different accounts hide a pack until somebody looks. A ban hides all packs of that player.

**Privacy:** packs are in the export, go with a delete, and Share says first that name and setup become public.

**Cost:** a list page is a cached file, a pack is one small download. By size that fits the free tier of backend.md section 12 (estimate, not measured).

## 6. Better than theirs

None of the mods in [docs/mods/](../../mods/) that we studied has a browser for other players' setups. The closest: SBO copies settings as a code with
a list of differences and named presets, SkyOcean shares key presets. Ours adds finding a setup, a picture from its real contents, trying it on the live screen,
comparing with one key, and a word that can be said aloud in a video.

## 7. Build order

Steps 1 to 3 are built, except that the pictures show the look alone, without the cards in their places.

1. `core/pack`: "Exactly like theirs", with tests that no protected setting moves. Try, Keep and Go back on top of the backups.
2. Data set `packs` with schema, reader and a check that every pack in it still reads with the current mod.
3. The screen: Featured and Mine, then `/sbu pack <name>`. Pictures through the painter of the styles screen, HUD places added.
4. Backend: `packs` table, list, get, share, delete, report. Then the Community tab, shown only when online features are on and open.
5. Launcher and website.

## 8. For Marc

1. Is this the right shape? Featured is built with it, and easy to change.
2. Which creators first? A real name or setup goes in only once that person has sent it. Lucas is the natural first one.
3. Community opens with the rest of the online service, so with the beta. Nothing is published before.
4. **For Marc and Lucas, open: a report button in Community?** On 2026-12-19 you decided against general moderation, so only what players do inside
   our client gets a report path. A shared pack has a public title and name. Section 5 assumes that this counts; if not, Community starts
   without reports, and we take a pack down by hand.
