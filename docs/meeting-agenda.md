# Meeting agenda: decisions for Marc and Lucas

Prepared 2026-12-14 for a call between Marc and Lucas. 32 open decisions, grouped by topic and ordered by urgency inside each group. Each has the question, short context, the options with their trade-offs, our recommendation and a space for the answer. Tracking: issue #74. Phone-friendly version with tick boxes and a Copy decisions button: https://claude.ai/artifact/ARTIFACT_SLUG

**Decided 2026-12-14:** the answers from the call are on each item's Decision line and in [decisions.md](decisions.md).

Urgency labels: **Blocks work now** (something is waiting on it today), **Before first release**, **Can wait**.

## If you only have 20 minutes

- [ ] 1.1 Who owns what: Which areas does each of you own, with the final say there?
- [ ] 1.2 Time each of you can give: Roughly how many hours a week can each of you put in, and is Lucas's time for design and content or also code?
- [ ] 2.1 Where progression splits between mod and client: Does the free mod get a light version of progression, or is progression only in the client?
- [ ] 2.2 XP and level pacing: How much mod XP for a quest versus an achievement, and how fast should levels come?
- [ ] 2.3 Progress made before installing: Does progress the player already had count when they install the mod?
- [ ] 2.4 Level per account or per profile: Is the mod level one number per Minecraft account, or per SkyBlock profile?
- [ ] 2.5 Who writes the quests, and in what form: Does Lucas write the first quest chain, and in what format?
- [ ] 3.1 Apply for Microsoft sign-in (Mojang review): Who applies, from which Microsoft account, and can we apply this week?
- [ ] 3.2 Launcher technology: Tauri 2 or a fork of Prism Launcher?
- [ ] 3.3 Open-source the launcher: Is the launcher's own code public?
- [ ] 5.2 All client features free: Are all client features (full progression, ghost guide, party finder, leaderboards, free reward track) free to use?
- [ ] 5.3 Capes: Keep never selling capes, while still giving capes away free in the reward track?

## Contents

1. [Team and ownership](#1-team-and-ownership)
2. [Progression design (Lucas)](#2-progression-design-lucas)
3. [Client (launcher)](#3-client-launcher)
4. [Release and launch](#4-release-and-launch)
5. [Money and business](#5-money-and-business)
6. [Backend (our server)](#6-backend-our-server)
7. [Already decided (do not re-open)](#already-decided-do-not-re-open)

## 1. Team and ownership

Settle these first: every later answer depends on who decides and who does the work.

### 1.1 Who owns what

*Blocks work now* · Source: new, not in any doc yet

**Question:** Which areas does each of you own, with the final say there?

Two people, each with an AI assistant, working in one repo. Lucas designs progression; Marc has driven the code, docs and decisions so far. Nothing written says who decides when you disagree.

- [ ] **One owner per area.** Fast and clear. Suggested split: Marc owns engineering, mod, client and backend; Lucas owns progression design, quest and guide content, cosmetics style, community. Money, legal and anything public need both.
- [ ] **Both decide everything together.** Fair, but slow, and every call waits for a meeting.
- [ ] **Marc decides, Lucas advises.** Fastest, but weak buy-in from the person who brings the audience.
- [ ] Other: ______

**Recommended:** One owner per area, with money, legal and public announcements needing both. Write it in docs/decisions.md.

**Decision (2026-12-14):** One owner per area (money, legal and public announcements need both).

### 1.2 Time each of you can give

*Blocks work now* · Source: new, not in any doc yet

**Question:** Roughly how many hours a week can each of you put in, and is Lucas's time for design and content or also code?

Both tracks (mod and client) run in parallel, so the plan only holds if the time is there. This sets how fast phases 1 to 3 can go.

- [ ] **Write down a weekly rough number each.** Lets the assistants plan realistic milestones.
- [ ] **Leave it open.** No planning basis; milestones slip silently.
- [ ] Other: ______

**Recommended:** Write down a rough number each and revisit monthly.

**Decision (2026-12-14):** Handled privately.

### 1.3 Written agreement between you two

*Before first release* · Source: client.md §11 Q6, monetization.md §6 Q2

**Question:** Do you put ownership of the code, art and brand, and the money split, in writing now?

Needed before any money flows (CurseForge and Patreon payouts need an adult account holder; a shared payout needs an agreement). It also says what happens if one of you leaves. Monetization question 2, client question 6.

- [ ] **Short written agreement now.** One page: who owns what, split, what happens if someone leaves. Cheap now, painful later.
- [ ] **Handshake until money flows.** Fine while nothing is sold, but disputes are hardest once there is money or an audience.
- [ ] Other: ______

**Recommended:** A one-page agreement now; a proper business entity before the first sale (see Money).

**Decision (2026-12-14):** Handled privately.

## 2. Progression design (Lucas)

The top priority and Lucas's area. These block the progression work and the quest data format.

### 2.1 Where progression splits between mod and client

*Blocks work now* · Source: client.md §11 Q2, issue #51

**Question:** Does the free mod get a light version of progression, or is progression only in the client?

Marc decided the full quest system, mod XP and level, rewards and sync live in the client. The open part is what Prism and Modrinth players get.

- [ ] **Light checklist in the mod, full system in the client.** Mod players meet the idea and get a reason to try the client. Some duplicated design work.
- [ ] **Progression only in the client.** Simplest, strongest reason to use the client, but the mod looks thinner next to SkyHanni and Skyblocker.
- [ ] **Full progression in the mod, client adds only sync, leaderboards and cosmetics.** Biggest reach and goodwill, weakest pull to the client.
- [ ] Other: ______

**Recommended:** Light local checklist plus local achievements in the mod; the full quest tree, mod level and rewards in the client.

**Decision (2026-12-14):** Light checklist in the mod, full system in the client.

### 2.2 XP and level pacing

*Blocks work now* · Source: issue #51

**Question:** How much mod XP for a quest versus an achievement, and how fast should levels come?

Pacing decides whether progression feels rewarding. The data format needs to know if XP is fixed per quest or computed by tier.

- [ ] **Fast early, slower later (curve).** New players hook in quickly; late levels stay meaningful.
- [ ] **Flat XP per level.** Easy to explain, but early game drags or late game flies.
- [ ] **Seasonal track that resets plus a permanent level.** Gives reasons to come back; more design and art each season.
- [ ] Other: ______

**Recommended:** Curve that is fast early; quests give more XP than achievements; seasons later. Lucas drafts the numbers.

**Decision (2026-12-14):** Flat XP: every quest gives the same XP, a level is a fixed number of quests (for example 10); later quests take longer.

### 2.3 Progress made before installing

*Blocks work now* · Source: issue #51

**Question:** Does progress the player already had count when they install the mod?

We can read skill levels, collections and some menus on first use. Without back-fill, an endgame player starts at level 1.

- [ ] **Back-fill from menus and tab list.** Fair to existing players; less XP drama if back-filled quests give reduced XP. Needs the player to open some menus once.
- [ ] **Only count from now on.** Simple and cheat-resistant, but feels bad for veterans (most of Lucas's audience).
- [ ] **Back-fill marks quests done but gives no XP.** Middle ground: tree is correct, level still earned.
- [ ] Other: ______

**Recommended:** Back-fill marks quests done with reduced XP, so veterans start at a sensible level.

**Decision (2026-12-14):** Not yet: first list every quest we cannot prove from game data (#77), then decide.

### 2.4 Level per account or per profile

*Blocks work now* · Source: issue #51

**Question:** Is the mod level one number per Minecraft account, or per SkyBlock profile?

Players often have several profiles (ironman, stranded, co-op). Quests are naturally per profile.

- [ ] **Level per account, quest progress per profile.** One identity for rank and cosmetics; quests still match the profile you play.
- [ ] **Everything per profile.** Pure, but rewards and rank split across profiles.
- [ ] **Everything per account.** Simple, but quests get confusing across profiles.
- [ ] Other: ______

**Recommended:** Level and rewards per account; quest progress per profile.

**Decision (2026-12-14):** Everything per profile; cosmetic unlocks carry over between profiles.

### 2.5 Who writes the quests, and in what form

*Blocks work now* · Source: issue #51, roadmap.md

**Question:** Does Lucas write the first quest chain, and in what format?

Quests ship as data in SkyblockUltimate-Data, so no code is needed to write them. The assistants can build the format around how Lucas wants to write.

- [ ] **Lucas drafts in a shared sheet, assistants turn it into data.** Easiest for Lucas; one conversion step.
- [ ] **Lucas writes the data files directly.** No conversion, but JSON is fiddly for design work.
- [ ] **Assistants draft from the wiki, Lucas edits.** Fastest start, but the design voice is less his.
- [ ] Other: ______

**Recommended:** Lucas drafts the early-game chain (about 20 quests) in a sheet; we provide the template and convert it.

**Decision (2026-12-14):** Lucas drafts in a shared sheet, assistants turn it into data; templates with examples, and quest menus show the NPC, boss and mob skins (#78).

### 2.6 Cosmetics: who makes them, what style

*Before first release* · Source: issue #53, client.md §9

**Question:** Who makes cosmetic models and textures, and what look should they have?

Art is the largest cost in the client plan. Rewards for levels and the free reward track need items. Compatibility with other cosmetic mods matters.

- [ ] **Commission a small first set.** Quality from day one; costs money before revenue.
- [ ] **Make them ourselves.** Free, slower, uneven quality.
- [ ] **Community creators, credited.** Grows the scene; needs an artwork licence and review.
- [ ] Other: ______

**Recommended:** Start with a small own or commissioned set in one clear style; grow with revenue.

**Decision (2026-12-14):** Later: where cosmetics come from is decided down the road.

### 2.7 Ghost guide: how it looks

*Can wait* · Source: issue #69

**Question:** Should the ghost be the player's skin, a glowing outline, or our own guide character?

The ghost only you see walks routes (fairy souls, parkour, NPCs). It is a client feature. A guide character could become a mascot.

- [ ] **Player's own skin, translucent.** Instantly understood; no art needed.
- [ ] **Own guide character.** Brandable mascot; needs art.
- [ ] **Glowing outline or trail only.** Lightest; less charming.
- [ ] Other: ______

**Recommended:** Translucent player skin first; a mascot later as a cosmetic.

**Decision (2026-12-14):** Own guide character: a slightly translucent mascot (#79).

### 2.8 Who keeps guides current

*Can wait* · Source: issue #54

**Question:** Who writes guides and fixes them after game updates?

Guides are data in SkyblockUltimate-Data. The official wiki closed in July 2026, so we cannot just link it.

- [ ] **Lucas and the assistants at first, community later.** Quality control early, scale later.
- [ ] **Community from the start.** Scales, but needs review work right away.
- [ ] Other: ______

**Recommended:** Us first; open to community contributions after release, reviewed through pull requests.

**Decision (2026-12-14):** Lucas and the assistants at first, community later.

## 3. Client (launcher)

Phase 0 work that is waiting on you. The Microsoft application has the longest lead time of anything in the plan.

### 3.1 Apply for Microsoft sign-in (Mojang review)

*Blocks work now* · Source: client.md §4.2, §10 phase 0

**Question:** Who applies, from which Microsoft account, and can we apply this week?

Our own launcher needs its own Microsoft Entra app, and Mojang must add it to an allow list (aka.ms/mce-reviewappid). Mojang publishes no timeline or criteria, so it should go in early. Until approved the client ships in profile mode (installs into the official launcher, Prism or Modrinth App). Never borrow another launcher's client id.

- [ ] **Apply now from a project account.** Longest lead time starts now; the account should belong to the project, not one person's main Microsoft login.
- [ ] **Apply once the launcher exists.** Mojang may want to see something, but the wait then blocks the own launcher.
- [ ] Other: ______

**Recommended:** Apply this week; Marc does it, from a dedicated project Microsoft account, with the launcher's planned name.

**Decision (2026-12-14):** Apply now from a project account (#80, Marc).

### 3.2 Launcher technology

*Blocks work now* · Source: client.md §4.1, §11 Q5

**Question:** Tauri 2 or a fork of Prism Launcher?

Blocks the launcher skeleton in phase 0.

- [ ] **Tauri 2 (Rust plus a web UI).** Installers of a few MB, signed updates built in, polished UI that can share the HUD's themes. We write account and Java handling ourselves.
- [ ] **Fork Prism Launcher.** Mature and complete, but C++/Qt, forces GPL-3.0 on the launcher, Prism's look, and every Prism update is a merge job.
- [ ] **Electron.** Quick to write, but 100+ MB and heavy memory: wrong for an FPS-focused product.
- [ ] Other: ______

**Recommended:** Tauri 2.

**Decision (2026-12-14):** Tauri 2.

### 3.3 Open-source the launcher

*Blocks work now* · Source: client.md §7, §11 Q4

**Question:** Is the launcher's own code public?

Paid SkyBlock tools have a reputation as account stealers. The launcher is the part that touches the Microsoft login. The closed parts are the game modules, not the launcher. Decides how the client repos are set up in phase 0.

- [ ] **Open launcher, closed game modules.** Players can check it does not steal accounts; little to lose.
- [ ] **Closed launcher.** Hides our work, but costs trust exactly where trust matters most.
- [ ] Other: ______

**Recommended:** Open-source the launcher.

**Decision (2026-12-14):** Open launcher, closed game modules.

### 3.4 Product names

*Before first release* · Source: client.md §11 Q7

**Question:** Keep Skyblock Ultimate Client for the launcher and Ultimate+ for the subscription?

Changeable until the first release. Minecraft may never be the main name; Hypixel cannot appear at all. It should be a name you both like.

- [ ] **Keep the defaults.** Consistent with the mod; no work.
- [ ] **Pick new names now.** Better brand if there is a strong idea; must be settled before anything public.
- [ ] Other: ______

**Recommended:** Keep the defaults unless Lucas has a stronger brand idea; lock them before the first public release.

**Decision (2026-12-14):** The client is called Skyblock Ultimate; Ultimate+ is a placeholder to revisit.

## 4. Release and launch

When the world first sees the mod and where.

### 4.1 First public release: when and what

*Before first release* · Source: client.md §10, issues #48, #60

**Question:** When does the mod go public, and with which features?

Shipped on main: Everyday HUD, prices and items, slayer tracker and sea creature alerts. None of it has been checked on the live server yet (issues #48 and #60). Phase 1 of the plan is a public beta of the mod plus a profile-mode client.

- [ ] **Quiet public beta of the mod after in-game checks pass.** Real users find bugs before the big launch; builds trust on Modrinth early.
- [ ] **Wait until the mod has the light progression checklist.** Launches with our identity feature, but later.
- [ ] **Launch mod and client together.** One big moment, but more risk of a buggy first impression.
- [ ] Other: ______

**Recommended:** Quiet mod beta once #48 and #60 pass; save the big launch for the client with progression and the ghost guide.

**Decision (2026-12-14):** No date set.

### 4.2 Where we publish

*Before first release* · Source: monetization.md §5, client.md §6

**Question:** Modrinth, CurseForge, or both?

Both are recommended in the monetization plan; both pay creators a small reward share. CurseForge has rules on how a client can be mentioned (no banners).

- [ ] **Both, plus GitHub releases.** Widest reach; two pages to keep current (can be automated).
- [ ] **Modrinth only.** Less upkeep; misses CurseForge's users.
- [ ] Other: ______

**Recommended:** Both, released together by a workflow.

**Decision (2026-12-14):** Modrinth, CurseForge and GitHub releases; the client gets its own website (#81).

### 4.3 Making the repos public

*Before first release* · Source: issue #17, monetization.md §6 Q8, license.md §4

**Question:** When do the main repo and the data repo go public, and do we need a contributor agreement first?

The LGPL means the source must be public from the first release (issue #17). The data repo is already public. A contributor agreement only matters if we might ever sell something built from outside contributions; the closed client modules are ours only.

- [ ] **Public at the first beta, no contributor agreement.** Simple; outside code stays LGPL in the mod only.
- [ ] **Public at the first beta, with a contributor agreement.** Keeps options open; puts off some contributors.
- [ ] Other: ______

**Recommended:** Public at the first beta, no contributor agreement, and closed client modules written only by us.

**Decision (2026-12-14):** Public at the first beta, no contributor agreement.

### 4.4 Artwork licence

*Before first release* · Source: monetization.md §6 Q7

**Question:** Keep cosmetic models and textures under a separate all-rights-reserved licence?

Code is LGPL, so forks can reuse it. Without a separate licence, forks could reuse our paid cosmetics too. Must be decided before the first artist contributes.

- [ ] **Separate all-rights-reserved licence for cosmetic art.** Protects the client's value; normal for clients.
- [ ] **Everything LGPL.** Simplest, but forks can ship our art.
- [ ] Other: ______

**Recommended:** Separate licence for cosmetic art.

**Decision (2026-12-14):** Separate all-rights-reserved licence for cosmetic art.

### 4.5 Beta testers

*Before first release* · Source: monetization.md §1.2

**Question:** Do we run a closed test group before going public, and from where?

Players are warned that asking players to test a mod is a common scam, so test builds must only come from our own official channels. Lucas's Discord is the obvious pool.

- [ ] **Small closed group from Lucas's community.** Real feedback; needs a clear official download place.
- [ ] **No closed group, straight to public beta.** Simpler; first bugs hit everyone.
- [ ] Other: ______

**Recommended:** Small closed group (about 20 to 50), downloads only from our GitHub or Modrinth.

**Decision (2026-12-14):** Small closed group from Lucas's community.

## 5. Money and business

Marc already chose: the mod stays free; the client may sell cosmetics and a supporter tier, accepting takedown risk. These are the remaining calls.

### 5.1 What the money is for

*Before first release* · Source: monetization.md §6 Q1

**Question:** Cover costs only, or earn real income?

Decides how hard to push the store and subscription, and how much business setup is worth.

- [ ] **Cover costs first, grow into income.** Low pressure; prices stay friendly.
- [ ] **Aim for income from the start.** Justifies more art and features; more pressure on monetization design.
- [ ] Other: ______

**Recommended:** Cover costs first; decide on income once there are real numbers.

**Decision (2026-12-14):** Aim for income from the start.

### 5.2 All client features free

*Blocks work now* · Source: client.md §5, §11 Q1

**Question:** Are all client features (full progression, ghost guide, party finder, leaderboards, free reward track) free to use?

Paywalling a SkyBlock feature is paying for an advantage on Hypixel, the worst look a SkyBlock product can have. Money would come only from cosmetics and Ultimate+.

- [ ] **All free, money only from cosmetics and Ultimate+.** Keeps trust and Hypixel's tolerance.
- [ ] **Some features paid.** More revenue, high risk with Hypixel and the community.
- [ ] Other: ______

**Recommended:** All free.

**Decision (2026-12-14):** Everything the popular free mods offer stays free and the free version must beat them all; the really large client features may be paid.

### 5.3 Capes

*Blocks work now* · Source: client.md §5, §11 Q3

**Question:** Keep never selling capes, while still giving capes away free in the reward track?

Capes are the one cosmetic Mojang's Usage Guidelines name as not for sale. It is the most likely thing to draw a takedown.

- [ ] **Never sell capes, earned capes are fine.** Stays clear of the most explicit rule.
- [ ] **Sell capes as part of the accepted risk.** Popular item, but the likeliest trigger for Mojang.
- [ ] Other: ______

**Recommended:** Never sell capes.

**Decision (2026-12-14):** Never sell capes; earned capes are fine.

### 5.4 Business entity, country and payout split

*Before first release* · Source: client.md §8, §11 Q6, monetization.md §6 Q2, Q9

**Question:** Do you set up a company, where, and how is money split between you?

Needed before the first sale (phase 4): keeps liability off Marc personally, decides tax, and decides whether individual Windows code signing is possible. Payouts need an adult (18+) account holder.

- [ ] **Set up an entity before the first sale.** Proper protection; a cost and paperwork.
- [ ] **Sell as individuals at first.** Cheaper, but personal liability and messy shared payouts.
- [ ] Other: ______

**Recommended:** Entity before the first sale; agree the split now in the written agreement. Country depends on where you live.

**Decision (2026-12-14):** Money is split between Marc and Lucas (terms handled privately); a company waits until close to launch.

### 5.5 Donations for the mod: Patreon or Ko-fi

*Can wait* · Source: monetization.md §6 Q3

**Question:** Which platform for supporter memberships on the free mod?

Perks stay off-game for the mod (Discord role, credits, roadmap votes).

- [ ] **Ko-fi plus GitHub Sponsors.** Cheaper fees; less known.
- [ ] **Patreon.** Better known; higher fees.
- [ ] Other: ______

**Recommended:** Ko-fi and GitHub Sponsors at the first release.

**Decision (2026-12-14):** Ko-fi plus GitHub Sponsors (#82).

### 5.6 Supporter badge

*Can wait* · Source: monetization.md §6 Q4, client.md §5

**Question:** Where does a supporter badge appear?

Originally asked for the mod. With the split, Ultimate+ in the client includes a badge; the mod would keep perks off-game.

- [ ] **Badge in the client (Ultimate+) only.** Mod stays clean of any paid perk.
- [ ] **Also in the mod.** More visible; small rule risk in the mod.
- [ ] Other: ______

**Recommended:** Client only.

**Decision (2026-12-14):** Also in the mod, so mod users can see who runs the paid client (#83).

### 5.7 Early access for supporters

*Can wait* · Source: monetization.md §6 Q5

**Question:** Do supporters get new big features early, and how early?

Only for big new features, never fixes or live-event features.

- [ ] **One week.** Small perk, little resentment.
- [ ] **Two weeks.** Stronger perk, more resentment.
- [ ] **No early access.** Cleanest.
- [ ] Other: ______

**Recommended:** One week, big features only.

**Decision (2026-12-14):** Two weeks.

## 6. Backend (our server)

Needed for shared cosmetics, leaderboards, party finder and sync. Not built yet; these set how it gets built.

### 6.1 Where it runs

*Before first release* · Source: backend.md §14 Q1

**Question:** Cloudflare, a rented VPS, or Supabase?

Estimated $0 up to about 1,000 daily users and about $12 to $25 a month at 10,000 on Cloudflare. The Discord bot already runs there.

- [ ] **Cloudflare (Workers, D1, Durable Objects).** Cheap, nothing to maintain, already in use.
- [ ] **VPS.** Full control; we run and patch a server.
- [ ] **Supabase.** Quick database start; another vendor.
- [ ] Other: ______

**Recommended:** Cloudflare.

**Decision (2026-12-14):** Cloudflare.

### 6.2 How much we trust reported progress

*Before first release* · Source: backend.md §14 Q2, issue #52

**Question:** Global leaderboards with checks, or friends-only boards at first?

Progress is read on the player's PC, so it can be faked. Stakes are cosmetic only.

- [ ] **Global boards: plausibility rules plus review, opt-in.** The exciting version; needs moderation.
- [ ] **Friends-only boards first.** Faking is pointless; less exciting at launch.
- [ ] Other: ______

**Recommended:** Plausibility rules, opt-in global boards reviewed at the top, friends view by default.

**Decision (2026-12-14):** Cosmetic progression only from things we can confirm.

### 6.3 Our own Hypixel API key for spot checks

*Can wait* · Source: backend.md §14 Q3

**Question:** Ask Hypixel for a server-side key to verify top leaderboard entries?

We never ask players for keys. A key of our own on our server would need Hypixel's approval for a monetized project.

- [ ] **Ask later, once leaderboards exist.** Real use case to show Hypixel.
- [ ] **Never.** No dependency on Hypixel approval; weaker anti-cheat.
- [ ] Other: ______

**Recommended:** Ask later.

**Decision (2026-12-14):** Never; the mod confirms things itself from game data.

### 6.4 Party finder voice channels

*Can wait* · Source: backend.md §14 Q5, issue #56

**Question:** A fixed pool of Discord voice channels, or a bot that creates channels on demand?

Party finder listings can offer a Join voice button.

- [ ] **Fixed pool of channels.** Simple, works with the existing Cloudflare bot.
- [ ] **Always-on bot creating channels.** Unlimited, but needs a server running all the time.
- [ ] Other: ______

**Recommended:** Fixed pool.

**Decision (2026-12-14):** Fixed pool of channels.

### 6.5 Named privacy contact

*Before first release* · Source: backend.md §14 Q6

**Question:** Who is the named contact for privacy requests and reports?

Required for the privacy notice once the backend stores anything. Should be an adult who reads it daily.

- [ ] **Marc.** Already runs the infrastructure.
- [ ] **Lucas.** Closer to the community.
- [ ] **Shared project address both read.** Best coverage; still needs one responsible person.
- [ ] Other: ______

**Recommended:** A shared project email address with one named responsible adult.

**Decision (2026-12-14):** Marc.

## Already decided (do not re-open)

From [decisions.md](decisions.md); listed so the call does not spend time on them.

- Two products: free open-source mod plus our own client with closed add-ons (2026-12-14)
- No written Mojang permission; paid cosmetics and a supporter tier accepted in the client, with a takedown plan
- Mod is never paywalled; all QoL features stay free and in the mod
- Guided progression is the top priority and Lucas designs it
- Java on Fabric, Minecraft 26.4; licence LGPL-3.0-or-later with an add-on exception
- Default ids: skyblockultimate, /sbu, SkyblockUltimate-Data
- Cosmetics and FPS optimisation are in scope
- No player API keys, no proxy backend; keyless Hypixel endpoints only
- Lowest BIN prices come from our data repository
- Every big plan gets a Discord thread; issues stay in sync with the work
