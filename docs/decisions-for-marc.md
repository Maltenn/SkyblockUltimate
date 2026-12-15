# Decisions for Marc

Only your calls. Most are quick yes or no. Written 2026-12-14 while Marc was away. **Answered by Marc on 2026-12-15**; the answers are in each Decision line and in [decisions.md](decisions.md). Items 5.1 to 5.3 moved to [Decisions for Marc 2](decisions-for-marc-2.md). Page with tick boxes and Copy answers: https://claude.ai/artifact/Kd29LgGqKnH13Zpjz4W7Wh

Answers go into [decisions.md](decisions.md). Urgency: **Blocks work now**, **Before beta**, **Can wait**.

## Do this week

### 1.1 Microsoft app and Mojang review

*Blocks work now* · #80

**Register the app and send the review form now?** Longest wait in the whole plan. Six steps in the issue.

- [ ] **Yes, from a new project account** (recommended): The clock starts now.
- [ ] **After the launcher runs**: Wait blocks the own launcher.
- [ ] Other: ______

Why: No published timeline; start early.

**Decision:** Yes, from a new project account (Marc, 2026-12-15). Steps: docs/guides/marc-steps.md §1, issue #80.

### 1.2 Performance pack default

*Blocks work now* · #123, docs/performance.md

**Measure the presets and pick a default?** 15 minutes on your PC: off, light, strong in three places.

- [ ] **Light on by default if it gains 10% and keeps name tags** (recommended): Free FPS for everyone.
- [ ] **Keep off by default**: Players opt in.
- [ ] **Strong by default**: Most FPS; more risk of hiding something.
- [ ] Other: ______

Why: Safe gain, measured first.

**Decision:** Light on by default if it gains 10 % and keeps name tags (Marc, 2026-12-15). Waits on the measurement in #123.

### 1.3 Discord name map

*Blocks work now* · docs/discord.md

**Add both Discord ids so /start assigns the right person?** Needs your id and Lucas's, then a redeploy.

- [ ] **Yes, both now** (recommended): Claims show who is on what.
- [ ] **Skip**: /start leaves items unassigned.
- [ ] Other: ______

Why: Lucas's assistant needs it to claim work.

**Decision:** Yes, both now (Marc, 2026-12-15). Both ids are in `USER_MAP` in tools/discord/wrangler.toml; live after Marc runs `npm run deploy`.

### 1.4 Quests data set

*Blocks work now* · #94

**Add the quests data set to the data repo?** Lets Lucas's quests ship without a mod release.

- [ ] **Yes, now** (recommended): Ready when the first chain is written.
- [ ] **When the first chain is done**: One less thing now.
- [ ] Other: ______

Why: Removes the wait later.

**Decision:** When the first chain is done (Marc, 2026-12-15). #94 waits for #92.

### 1.5 NPC and boss skins

*Before beta* · #95, #48

**How do we capture skins for quest menus?** Hashes only, from a recording.

- [ ] **Add to Lucas's guided recording** (recommended): One session covers both.
- [ ] **Your own recording session**: Done sooner, more of your time.
- [ ] Other: ______

Why: Lucas already records.

**Decision:** Other (Marc, 2026-12-15): Marc believes the skins are public assets found online; Lucas said so, but he may also have them through Hypixel's creator Discord. Question for Lucas: #155.

## Accounts and money

### 2.1 Website domain

*Before beta* · #81

**Which domain?** Cloudflare Registrar sells at cost. SkyBlock is Hypixel's mode name; never use their logo.

- [ ] **skyblockultimate.com** (recommended): Most trusted ending.
- [ ] **.gg**: Gaming feel.
- [ ] **.net**: Fallback.
- [ ] Other: ______

Why: Buy the .com if free, else .gg.

**Decision:** skyblockultimate.com (Marc, 2026-12-15). Not registered as of 2026-12-15; about $11 a year at cost. Marc buys it: docs/guides/marc-steps.md §4.

### 2.2 Ko-fi and Sponsors

*Before beta* · #82

**Who holds the accounts and when?** Payout needs an adult holder and tax details.

- [ ] **Marc, at first beta** (recommended): One holder, split privately.
- [ ] **Lucas**: Closer to the audience.
- [ ] **Both, separate pages**: Splits donors.
- [ ] Other: ______

Why: One page, simple split.

**Decision:** Marc, at first beta (Marc, 2026-12-15). #82.

### 2.3 Windows code signing

*Before beta* · client.md §4.7

**How do we sign the client installer?** Unsigned installers trigger SmartScreen warnings.

- [ ] **Azure Artifact Signing, individual** (recommended): About $10 a month, ID check.
- [ ] **OV certificate**: A few hundred a year.
- [ ] **Unsigned for closed beta**: Free; warnings.
- [ ] Other: ______

Why: Cheapest real signing; unsigned is fine only for the closed group.

**Decision:** Azure Artifact Signing, individual (Marc, 2026-12-15). Steps: docs/guides/marc-steps.md §2.

### 2.4 Client platforms

*Can wait* · client.md §9

**Which systems does the client support first?** macOS needs a $99 a year Apple account.

- [ ] **Windows first** (recommended): Most players.
- [ ] **Windows and macOS**: Wider reach, more cost.
- [ ] Other: ______

Why: Start where players are.

**Decision:** Windows first (Marc, 2026-12-15).

## Backend and workflow

### 3.1 Backend go-live

*Before beta* · backend.md §15, tools/backend

**Deploy the backend now?** Built and tested, not deployed. Public use needs the privacy notice first.

- [ ] **Deploy now, invite-only testing** (recommended): Real data early; no public use yet.
- [ ] **Wait for the beta**: Less to run now.
- [ ] Other: ______

Why: Find problems before testers do.

**Decision:** Deploy now, invite-only testing (Marc, 2026-12-15). Already deployed 2026-12-14; no public use until the privacy notice (#102).

### 3.2 Cloudflare terms and limits

*Before beta* · #102

**Accept the data processing terms and add rate limits before beta?** Your Cloudflare account; a few clicks.

- [ ] **Yes, before beta** (recommended): Required for the privacy notice.
- [ ] **Later**: Blocks public sign-in.
- [ ] Other: ______

Why: Needed anyway.

**Decision:** Yes, before beta (Marc, 2026-12-15). #102, docs/guides/marc-steps.md §5.

### 3.3 Codex for mechanical work

*Blocks work now* · your note

**Should sessions on your PC hand mechanical jobs to Codex by default?** Tests, ports, renames, boilerplate.

- [ ] **Yes, by default** (recommended): Saves Claude tokens.
- [ ] **Only when asked**: More control.
- [ ] Other: ______

Why: You asked to maximise token value.

**Decision:** Yes, by default (Marc, 2026-12-15).

### 3.4 Merging Lucas's work

*Before beta* · AGENTS.md

**Do Lucas's pull requests need your review?** Merges are approved when CI is green today.

- [ ] **Docs and data merge on green; code needs one review** (recommended): Fast for content, safe for code.
- [ ] **Everything merges on green**: Fastest.
- [ ] **Everything needs your review**: Slowest.
- [ ] Other: ______

Why: Lucas mostly writes quests and docs.

**Decision:** Docs and data merge on green; code needs one review (Marc, 2026-12-15). In CLAUDE.md rule 9 and AGENTS.md.

## Launcher keys and releases

### 4.1 Content-signing key for the launcher

*Blocks work now* · launcher thread, #89

**Create a separate signing key for launcher manifests?** You run manifest_tool keygen and add it as a CI secret in SkyblockUltimate-Data. Until then the launcher installs only from local dev manifests.

- [ ] **Yes, separate key, written backup with Lucas** (recommended): A leak of one key never touches the other.
- [ ] **Reuse the data repo key**: One key less; one leak breaks both.
- [ ] Other: ______

Why: Separate keys limit damage.

**Decision:** Yes, separate key, written backup with Lucas (Marc, 2026-12-15). Steps: docs/guides/marc-steps.md §3.

### 4.2 Where signed manifests live

*Before beta* · #89, #17, #81

**Publish launcher-stable.json and .sig as release assets in SkyblockUltimate-Data?** Public downloads wait for #17 or a Cloudflare front on the website (#81).

- [ ] **Data repo releases** (recommended): Reuses the signed-release setup we already run.
- [ ] **Website only**: Needs #81 first.
- [ ] Other: ______

Why: Already built and signed there.

**Decision:** Data repo releases (Marc, 2026-12-15).

### 4.3 Launcher self-update key

*Before beta* · #89

**Create a Tauri updater key (tauri signer generate) the same way?** Signs launcher self-updates. Same handling: CI secret plus a written backup.

- [ ] **Yes, now** (recommended): Updates work from the first public build.
- [ ] **At first public build**: One step less now.
- [ ] Other: ______

Why: A lost key means users reinstall by hand.

**Decision:** Yes, now (Marc, 2026-12-15). Steps: docs/guides/marc-steps.md §3.

### 4.4 Module download tokens

*Can wait* · #89

**Where do closed-module download tokens come from in profile mode?** Only matters once the first closed module exists.

- [ ] **Decide with the first closed module** (recommended): Design against a real module.
- [ ] **Decide now**: Earlier, but guessing.
- [ ] Other: ______

Why: Nothing to protect yet.

**Decision:** Decide with the first closed module (Marc, 2026-12-15).

## Look and feel

Defaults chosen by the design thread on 2026-12-14 ([design-system.md](design-system.md)); all are
one-line changes in `core/ui/Themes.java` if you want something else.

**Try them in the game first:** `/sbu settings appearance` flips the accent blue, the card opacity
and Reduce motion live while you watch the HUD (steps in [guides/visual-test.md](guides/visual-test.md)).

### 5.1 Accent blue

*Can wait* · #127

**Keep the brighter blue `#69ADFF` (was `#7AA2F7`)?** Brighter reads better on dark navy cards and over sky.

- [ ] **Keep #69ADFF** (recommended): Clear titles and meters, still calm.
- [ ] **Back to #7AA2F7**: Softer, a bit purple, lower contrast.
- [ ] Other: ______

Why: Contrast on small 8 px text.

**Decision:** Other (Marc, 2026-12-15): moved to [Decisions for Marc 2](decisions-for-marc-2.md). Current default stays meanwhile.

### 5.2 How see-through HUD cards are

*Can wait* · #127

**Cards at 85 % opacity?** The old panels were 56 %, which washes out against a bright sky.

- [ ] **85 %** (recommended): Same readability everywhere; the world still shows a little.
- [ ] **70 %**: More world, weaker text on bright backgrounds.
- [ ] **Player setting, 85 % default**: Most flexible; one more setting.
- [ ] Other: ______

Why: Numbers you glance at must read the same in a cave and in daylight.

**Decision:** Other (Marc, 2026-12-15): moved to [Decisions for Marc 2](decisions-for-marc-2.md). Current default stays meanwhile.

### 5.3 Motion on by default

*Can wait* · #127

**Widgets fade in, fade out and glide by default, with a "Reduce motion" switch?**

- [ ] **On, with a switch** (recommended): Smooth, which was your brief; off for anyone who dislikes it.
- [ ] **Off by default**: Static like the other mods.
- [ ] Other: ______

Why: Motion is the most visible thing the other mods lack.

**Decision:** Other (Marc, 2026-12-15): moved to [Decisions for Marc 2](decisions-for-marc-2.md). Current default stays meanwhile.
