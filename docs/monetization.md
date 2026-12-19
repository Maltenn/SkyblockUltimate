# Monetization options

> **Update 2026-12-14 (Marc): mod and client split.** The mod stays free and complete (this
> doc's §5 still applies to it). Our own client carries the monetization: every client feature
> free, money from a supporter subscription and a non-cape cosmetics store through a merchant of
> record. No written Mojang permission will be sought; Marc accepts that risk, with a takedown
> plan. See [client.md §5 and §8](client.md#5-monetization-under-the-split). Where this doc says
> "Phase 3 only after asking Mojang", client.md replaces it.

Design only: nothing here is built, and nothing here is decided. This is the full list of ways
Skyblock Ultimate could make money, what each would take, how players would react, and whether the
rules we live under allow it. It ends with a recommended model and the questions only Marc (and
Lucas) can answer.

Researched 2026-12-14 from the primary pages listed in [Sources](#sources). Rules change; read the
originals again before turning anything on. **Not legal advice.** If real money starts flowing,
a short paid consultation with a lawyer who knows games and the EU/US consumer rules is worth it.

Related: issue #62 (this doc), #53 (cosmetics and the free reward track), #51 (mod progression),
#57 and [backend.md](backend.md) (our server side; its question 4 asks whether cosmetics stay free), [license.md](research/license.md),
[hypixel-rules.md](research/hypixel-rules.md), architecture §10 (rules) and §19 (cosmetics).

## Contents

1. [The rules that decide everything](#1-the-rules-that-decide-everything)
2. [How to read the catalogue](#2-how-to-read-the-catalogue)
3. [The catalogue](#3-the-catalogue) (21 options in five groups)
4. [Comparison table](#4-comparison-table)
5. [Recommended model](#5-recommended-model)
6. [Open questions for Marc](#6-open-questions-for-marc)
7. [Sources](#sources)

## 1. The rules that decide everything

Five sets of rules apply. Most options in the catalogue are decided by one or two of them, so they
come first.

### 1.1 Minecraft EULA and Usage Guidelines (Mojang/Microsoft)

- **The EULA** says mods you make from scratch belong to you and you can do what you want with
  them "as long as you don't sell them for money / try to make money from them". The **Usage
  Guidelines** are described as extra permissions on top of the EULA that Mojang can withdraw at
  any time, and they say anything they do not cover needs Mojang's written permission.
- **Mods section of the Usage Guidelines** ("Extended functionality and modifications") allows
  making and distributing a mod if you distribute only the mod, not a modified game, and:
  - "The mod doesn't create a play-to-earn function where players earn real-world or out-of-game
    currency".
  - "The mod cannot be used to directly or indirectly verify whether a player owns or has access to
    out-of-game content". Their example (an NFT that unlocks skins) "is not ok".
  The mods section says nothing about charging for a mod, donations or ads.
- **Servers section** (the closest written guidance for anything sold around Minecraft):
  donations are fine "so long as you don't offer the donor something that only they can use";
  server-wide rewards when a donation goal is met are fine; selling cosmetics is fine "except for
  capes or anything that attempts to visually act like the feature of a Minecraft player cape";
  nothing sold may give a competitive advantage or hurt other players' experience; in-game
  currencies must have no real-world value and must not look like Minecoins. Since 2020 a server
  may run as a business "within the rules" (Mojang's own summary: "don't do evil things to
  players").
- **Branding**: "Minecraft" may appear in a secondary title but never as the main name, and
  anything public needs "NOT AN OFFICIAL MINECRAFT [PRODUCT]. NOT APPROVED BY OR ASSOCIATED WITH
  MOJANG OR MICROSOFT". Paid influencer deals must be disclosed (FTC rules are linked).

What this means in practice. The whole Minecraft mod scene lives on donations, Patreon and the
platforms' ad-revenue share, and Mojang has never acted against that; those are the safe zone.
**Selling the mod, or selling anything the mod unlocks, is where the written rules bite**: a mod
that checks a purchase made outside the game to unlock something in the game is close to the
literal wording of the "verify out-of-game content" clause, and the EULA's "don't make money from
them" covers selling a mod outright. Big clients (Lunar, Feather/Dawn, LabyMod, Essential) do sell
cosmetics and subscriptions; they are tolerated, several are large companies, and none of that is
a written permission we could rely on. **Capes are the one cosmetic the written rules name: never
sell anything cape-like.**

### 1.2 Hypixel rules

- Mods may only be performance, aesthetics, cosmetic HUD and brightness; everything else is
  tolerated at best (see [hypixel-rules.md](research/hypixel-rules.md)). **Nothing sold may give
  a SkyBlock advantage**: a paid feature that is a better tracker, solver or alert is "an advantage
  you paid for", which is the worst possible look for a mod Hypixel already only tolerates.
- **Real-world trading is banned.** Buying coins, items or services for real money gets accounts
  punished and profiles wiped. We must never sell, reward or advertise anything tied to SkyBlock
  coins, items, carries or account services, and never partner with anyone who does.
- **Public API policy**: never ask for or ship keys, no proxy backend; "monetised projects on keyed
  endpoints need a Production application and a free tier". We use keyless endpoints only, so this
  stays out of the way as long as that holds.
- Every public page must say the mod is not affiliated with or endorsed by Hypixel. The Hypixel
  name and logo must not appear on anything we sell.
- "Asking players to test a mod" is listed as a common scam, and paid SkyBlock mods have a
  reputation for being account stealers or macro clients. Anything paid starts with that distrust.

### 1.3 Modrinth

- **Rewards program**: 75% of Modrinth's ad revenue goes to creators, split by points (one point
  per page view and per in-app download), paid by PayPal, Venmo or gift cards about 60 days after
  the month ends. Every uploaded project takes part automatically.
- **Paid features must be disclosed** with the project label "Contains Paid Features" (unlockable
  content, locked features, cosmetics, ranks). **Projects "locked entirely behind a paywall are not
  permitted."** "Off-platform alternate content" for donors, such as **early access builds**, needs
  no disclosure.
- Ads and sponsorships inside a project (sponsored chat messages, promotions) must be disclosed.

### 1.4 CurseForge

- **Rewards program**: points from downloads and other activity, cashed out through PayPal or
  Payoneer (minimum 100 points), or gift cards. **Individuals 18 or older only**; a team member
  registers and splits points themselves. Points expire after three years.
- **Moderation policies**: donation links (Ko-fi, Patreon) are allowed but must be at the bottom of
  the project description; hosting banners are not allowed except the integrated BisectHosting
  one; external download links are not allowed. Nothing written on paywalls.

### 1.5 Our own license (LGPL-3.0-or-later)

- **Everyone who gets the mod gets the source and may rebuild and redistribute it.** Any check
  in the mod ("is this player premium?") can be removed in a fork in minutes, and that fork is
  legal. So **paywalling code inside the mod does not work**: it only stops honest players.
- **What LGPL does not touch**: our own servers (a cosmetics service is a separate program and can
  be closed and paid), our artwork if we license it separately (models and textures can be "all
  rights reserved" and not part of the LGPL code), our name (LGPL grants no trademark; we can ask
  forks to rename), and services like Discord roles or votes.
- So in an LGPL mod, anything sold has to live **on our server or outside the mod**, not in the
  jar.

## 2. How to read the catalogue

Each option has the same fields:

- **How it works**: what the player sees and does.
- **Revenue potential**: rough, for a mod in the size class of Skyblocker or SkyHanni (tens of
  thousands of active players). These are informed guesses, not measured numbers. **Low** = tens of
  dollars a month, **medium** = hundreds, **high** = thousands.
- **Cost and effort**: work for us and running costs.
- **Player reception risk**: how the SkyBlock community is likely to react.
- **Allowed?**: green (clearly fine), yellow (fine with care or tolerated in practice), red (against
  a written rule or blocked by the license).

## 3. The catalogue

### A. Support that asks nothing of players

#### A1. Donations: Ko-fi, GitHub Sponsors, PayPal

- **How it works**: a "Support the mod" link on Modrinth, CurseForge, GitHub, Discord and in the
  mod's About screen. One-off or monthly, no rewards or only a thank-you.
- **Revenue**: low to medium. Usually well under 1% of players ever give.
- **Cost**: an hour to set up. Fees: Ko-fi takes 0% on one-off donations on Free and Gold (5% on
  Standard; memberships and shop 5% unless Gold at $12 a month), plus Stripe or PayPal fees.
  GitHub Sponsors takes no fee on personal accounts.
- **Reception**: very positive. Every big SkyBlock mod does this.
- **Allowed**: green. Mojang allows donations if the donor gets nothing only they can use.
  CurseForge wants the link at the bottom of the description.

#### A2. Patreon (or Ko-fi memberships) with out-of-mod perks

- **How it works**: monthly tiers ($2 to $10). Perks stay **outside the mod**: a Discord supporter
  role and channel, name in the credits screen and on the website, a vote on the next milestone,
  dev-log posts, a monthly dev stream or Q&A.
- **Revenue**: medium. Recurring money is the most predictable kind.
- **Cost**: perks take time every month (posts, streams). Patreon takes 10% for creators who joined
  after 4 August 2025, plus payment fees (2.9% + $0.30 for cards in USD, more in other currencies).
  Ko-fi Gold memberships cost less once income passes about $120 a month.
- **Reception**: positive while the mod stays complete for free.
- **Allowed**: green. Credits and Discord perks are not something "only they can use" inside the
  game. Patreon requires creators to be 18 or older (or a parent's account).

#### A3. Platform ad-revenue share (Modrinth Rewards, CurseForge Rewards)

- **How it works**: passive. The download sites pay us out of their own ad revenue.
- **Revenue**: low to medium, growing with downloads. Costs nothing and annoys nobody.
- **Cost**: none beyond publishing on both sites. CurseForge pays individuals 18+ only.
- **Reception**: invisible to players.
- **Allowed**: green.

#### A4. Community goals that unlock things for everyone

- **How it works**: "When supporters reach $300 this month, everyone gets the Winter HUD theme" or
  "funds the leaderboard server for a year". A progress bar on the website and in Discord.
- **Revenue**: adds to A1 and A2; goals make people give more.
- **Cost**: needs a goal page and content to unlock.
- **Reception**: very positive; nobody is left out.
- **Allowed**: green. Mojang names this exact pattern: "you may offer all players server wide
  rewards if donation goals are met."

#### A5. Running costs covered openly ("server fund")

- **How it works**: once the backend runs (leaderboards, shared cosmetics, party finder), publish
  what it costs each month and how much of it is covered. A variant of A1 with a clear purpose.
  [backend.md §12](backend.md) estimates $0 to $5 a month up to about 1,000 daily users, rising
  with scale, so early on this mostly funds art and time rather than servers.
- **Revenue**: covers costs, rarely more.
- **Reception**: very positive; people like paying for something concrete.
- **Allowed**: green.

### B. Perks for supporters

#### B1. Supporter badge or cosmetic inside the mod

- **How it works**: Patreon or Ko-fi supporters get a badge next to their name, a supporter-only
  HUD theme or cape that other mod users see. Our server links the payment to their Minecraft UUID.
- **Revenue**: raises A2 noticeably; a visible badge is the strongest reason to subscribe.
- **Cost**: needs the backend (#57) and account linking (Discord or Patreon OAuth to Minecraft
  UUID), and moderation of the badge list.
- **Reception**: mostly positive if purely cosmetic.
- **Allowed**: **yellow to red**. It is "something only the donor can use", and the mod would
  verify an out-of-game purchase to unlock it: both written lines in §1.1. Lunar and others do it
  and are tolerated. **A supporter cape is red** (capes are named). The safest version keeps the
  badge off the game: Discord role, website, credits (that is A2).

#### B2. Early access builds

- **How it works**: supporters get new versions one or two weeks before the public release, as a
  Patreon or Discord download.
- **Revenue**: low to medium. Works best when releases are exciting (new milestone, new area).
- **Cost**: a second release channel; already half built (`test-build.yml` makes pre-releases).
- **Reception**: mixed. Accepted for big features, resented if fixes or event features (Diana,
  Jerry's Workshop) are held back while the event is live. Never hold back bug or safety fixes.
- **Allowed**: green to yellow. Modrinth explicitly allows donor early access off-platform. LGPL
  means supporters may share the build and its source; that is fine, it is a head start, not a
  lock. Mojang's donor rule is about in-game advantages, and a week-early tracker is a mild one, so
  keep early features to non-competitive ones.

#### B3. Supporter voice in the roadmap

- **How it works**: supporters vote on which roadmap area comes next, or get a "priority idea"
  slot. Fits our GitHub issues and `/review` board.
- **Revenue**: adds to A2.
- **Cost**: near zero; we already track everything as issues.
- **Reception**: positive if votes are advisory and core work (progression, safety) is not for
  sale.
- **Allowed**: green.

#### B4. Name in the game's credits or on a "Supporters" HUD panel

- **How it works**: a credits screen in the mod lists supporters (opt-in), refreshed from the data
  repository.
- **Revenue**: small boost to A1 and A2.
- **Cost**: small; the data repository already delivers signed lists.
- **Reception**: positive.
- **Allowed**: green to yellow. A credits list is something everyone sees, not something the donor
  uses; keep it a plain list, not a perk.

### C. Selling things in or around the mod

#### C1. Paid cosmetics (store)

- **How it works**: a store sells hats, wings, pets, emotes, name styles, HUD skins. Other mod
  users see them through our cosmetics server. Lunar's model.
- **Revenue**: **high**, the biggest earner for every commercial client.
- **Cost**: **very high**. A steady stream of 3D models and textures (artists), the cosmetics
  backend, a payment provider that handles VAT and refunds (Tebex is the Minecraft standard and
  acts as merchant of record), account linking, chargebacks, support, moderation, consumer law for
  minors (many SkyBlock players are under 18). Probably a company or at least a registered business.
- **Reception**: mixed to negative for a SkyBlock mod. SkyBlock players accept it from Lunar
  because Lunar is a full client; from a free community mod it reads as a cash grab, and players
  complain about upsells even in Lunar.
- **Allowed**: **yellow to red**. Mojang's server rules allow selling non-cape cosmetics, but the
  mods section forbids a mod that verifies out-of-game ownership to unlock in-game content, and the
  EULA forbids making money from mods. Tolerated for big clients, not a written permission. Modrinth
  requires the "Contains Paid Features" label. LGPL: the check can be removed in a fork, but only
  for the player themself; what others see still comes from our server, so it works technically.
  **Never sell capes or anything cape-like.**

#### C2. Premium track of the reward pass (#53)

- **How it works**: the free reward track (#53) stays; a paid "premium" track per season adds more
  cosmetics, earned by the same mod XP.
- **Revenue**: high if the cosmetics are good; seasonal passes are proven in games.
- **Cost**: everything in C1, plus a season of new content every few months.
- **Reception**: risky. It changes the progression system (the mod's core identity) into a sales
  funnel, and it would arrive in a community that values SkyHanni and Skyblocker for being free.
- **Allowed**: **yellow to red**, the same as C1. Also, it must never be "play-to-earn": no
  rewards with real-world value, no tradable or sellable items, no currency that can be cashed out.

#### C3. Subscription tier ("Skyblock Ultimate+")

- **How it works**: a monthly fee unlocks a bundle: cosmetics, extra themes, more cloud profile
  slots, a supporter badge. Lunar+ ($6.99 a month) is the reference.
- **Revenue**: medium to high, recurring.
- **Cost**: as C1, plus a reason to stay subscribed every month.
- **Reception**: mixed. Accepted only if everything gameplay-related stays free.
- **Allowed**: **yellow to red** for anything unlocked in the mod (the §1.1 clauses). Fine for
  out-of-mod perks (that is A2 under another name).

#### C4. Paywalled features

- **How it works**: some trackers, solvers, overlays or the whole mod need a paid key.
- **Revenue**: in theory high; in practice low, because of the license (below).
- **Cost**: licence-key server, cracking arms race, support.
- **Reception**: **very negative**. In SkyBlock, paid mods are associated with macros and account
  stealers; a paid tracker is "pay for an advantage".
- **Allowed**: **red on every count**. EULA (making money from the mod), Usage Guidelines (verifying
  out-of-game purchases), Hypixel (a paid advantage), Modrinth (a fully paywalled project is not
  permitted; partial ones need the label), and LGPL (anyone may legally publish a fork without the
  check). **Do not do this.**

#### C5. Paid cloud features (sync, backups, extra storage)

- **How it works**: free basic sync; paid plan adds more saved layouts, profile history, backups.
- **Revenue**: low to medium.
- **Cost**: the backend (#57) plus storage.
- **Reception**: mixed; players expect settings sync to be free in 2026.
- **Allowed**: yellow. It is a service, not mod code, so LGPL does not block it, but the in-mod
  check is still "verifying out-of-game access". Safer as a donor-funded free service (A5).

#### C6. Merchandise

- **How it works**: shirts, stickers, mouse pads with **our own** logo and art, through a
  print-on-demand shop (Fourthwall, Spreadshirt).
- **Revenue**: low; only meaningful with a large, loyal community.
- **Cost**: design work; no stock to hold.
- **Reception**: neutral to positive.
- **Allowed**: green if it uses only our own art. Anything with Minecraft or Hypixel assets, names
  or logos is not allowed (Minecraft's hand-crafted product rules are tight; Hypixel's marks are
  theirs).

#### C7. Paid add-ons by us

- **How it works**: the core mod stays free; we sell separate add-ons.
- **Revenue**: low.
- **Allowed**: **red**, same as C4 (EULA, Usage Guidelines, Hypixel). Third parties may write paid
  add-ons under `LICENSE-ADDONS.md`, which is their own risk; we should not encourage it.

### D. Partners and advertising

#### D1. Sponsorships

- **How it works**: a company (gaming gear, VPN, a hosting company) pays for a line on the Modrinth
  page, in the README, in a Discord channel, or in YouTube showcase videos.
- **Revenue**: low to medium, irregular.
- **Cost**: finding and vetting sponsors; contracts.
- **Reception**: fine on web pages and Discord; **bad inside the game** (sponsored chat messages or
  HUD banners).
- **Allowed**: yellow. Modrinth wants sponsorships disclosed; the FTC (linked from Minecraft's
  guidelines) wants paid deals disclosed. Never in game, never anything SkyBlock-economy related.

#### D2. Hosting partnerships and affiliate links

- **How it works**: affiliate link for a Minecraft server host (BisectHosting, Apex) on our pages.
- **Revenue**: low: SkyBlock players play on Hypixel and rarely rent servers.
- **Allowed**: yellow. CurseForge does not allow hosting banners except its own integrated one;
  Modrinth wants it disclosed.

#### D3. In-game advertising

- **How it works**: a banner or rotating message in the HUD or chat.
- **Revenue**: low to medium.
- **Reception**: **very negative**; ads are the first complaint about commercial clients.
- **Allowed**: red to yellow. Modrinth labels it; it fights our own "clean HUD" promise and could
  look like chat spam to Hypixel.

#### D4. Creator codes

- **How it works**: YouTubers and streamers get a code; purchases with it give them a share and the
  buyer a small discount. Lunar's model.
- **Revenue**: only multiplies C1 to C3; nothing on its own.
- **Cost**: payout tracking and contracts.
- **Allowed**: follows whatever it is attached to. Creators must disclose paid deals (FTC). Without
  a store, use a free version instead: a **creator program** that gives creators an exclusive
  free cosmetic, early access and a "featured" spot, which costs nothing and spreads the mod.

#### D5. Selling data or analytics

- **How it works**: selling usage data, price data or player statistics.
- **Allowed**: **red**. Hypixel's API policy forbids building player-tracking data and harming
  game integrity; it would also break our privacy promise (architecture §10) and EU law.
  **Do not do this.**

### E. Ruled out entirely

| Idea | Why not |
| --- | --- |
| Selling SkyBlock coins, items, carries, or anything for coins | Hypixel real-world-trading ban; accounts get wiped |
| Rewards with real-world value, crypto, NFTs, cashable currency | Minecraft "play-to-earn" and out-of-game verification clauses |
| Random paid rewards (loot boxes, paid crates) | Gambling rules for minors in several countries (Belgium, Netherlands, others under review); terrible reception |
| Anything that sells a gameplay advantage | Hypixel rules; Minecraft "competitive advantage" rule |
| Selling capes or cape-like cosmetics | Named in Minecraft's Usage Guidelines |
| Closing the source to protect a paywall | LGPL-3.0: source must stay available; outside contributions cannot be relicensed |

## 4. Comparison table

| # | Option | Revenue | Cost and effort | Reception risk | Allowed |
| --- | --- | --- | --- | --- | --- |
| A1 | Donations (Ko-fi, GitHub Sponsors) | Low to medium | Very low | Very low | Green |
| A2 | Patreon with out-of-mod perks | Medium | Low (monthly perks) | Low | Green |
| A3 | Modrinth and CurseForge rewards | Low to medium | None | None | Green |
| A4 | Community goals unlock for everyone | Boosts A1/A2 | Low | Very low | Green |
| A5 | Open server fund | Covers costs | Low | Very low | Green |
| B1 | Supporter badge in the mod | Boosts A2 | Medium (backend, linking) | Low | Yellow to red (red for capes) |
| B2 | Early access builds | Low to medium | Low | Medium | Green to yellow |
| B3 | Roadmap votes | Boosts A2 | Very low | Low | Green |
| B4 | Credits list | Small | Low | Very low | Green to yellow |
| C1 | Paid cosmetics store | High | Very high | Medium to high | Yellow to red |
| C2 | Premium reward-pass track | High | Very high | High | Yellow to red |
| C3 | Subscription tier | Medium to high | High | Medium | Yellow to red |
| C4 | Paywalled features | Low (cracked) | High | Very high | Red |
| C5 | Paid cloud features | Low to medium | Medium | Medium | Yellow |
| C6 | Merch with own art | Low | Low | Low | Green |
| C7 | Paid add-ons | Low | Medium | High | Red |
| D1 | Sponsorships (off-game) | Low to medium | Medium | Low | Yellow |
| D2 | Hosting affiliates | Low | Low | Low | Yellow |
| D3 | In-game ads | Low to medium | Low | Very high | Red to yellow |
| D4 | Creator codes | Multiplier only | Medium | Low | As attached |
| D5 | Selling data | n/a | n/a | Very high | Red |

## 5. Recommended model

**"Free and complete, supported by the community."** Everything in the jar stays free for
everyone; money comes from support that does not change the game. This keeps us inside every
written rule, matches what the community expects from SkyHanni and Skyblocker, protects the
progression system as the mod's identity rather than a store, and is the only model the LGPL does
not undermine.

**Phase 0, now (private repo):** nothing to set up. Keep cosmetics and reward-track art in a form
we could later license separately (own artwork, clear authorship), and design the backend (#57) so
a "supporters" list could exist without changing the mod.

**Phase 1, first public release:**
- A1 Ko-fi (one-off) and GitHub Sponsors; A3 publish on both Modrinth and CurseForge.
- A2 Patreon or Ko-fi memberships with off-game perks only: Discord supporter role, credits on the
  website, B3 roadmap votes, dev logs.
- A4 one community goal at a time, unlocking a free cosmetic or theme for **all** players.
- A "Support" button in the About screen and a link at the bottom of the Modrinth and CurseForge
  pages (CurseForge requires that place).

**Phase 2, when the backend runs:**
- A5 open server fund with a public cost page.
- B2 early access for supporters, only for big new features and never for fixes or live-event
  features.
- D4 as a free creator program (exclusive free cosmetic and early access for creators).

**Phase 3** (superseded on 2026-12-14 by [client.md §5](client.md#5-monetization-under-the-split):
paid cosmetics and a supporter tier move into our own client, without asking Mojang first)**:**
- A supporter badge (B1, never a cape) and possibly non-cape paid cosmetics (C1) on our server.
  Before that: email Mojang's commercial usage team for written clarity on the "verify out-of-game
  content" clause for cosmetics in a client mod, set up a business and a merchant-of-record
  provider (Tebex), and add the Modrinth "Contains Paid Features" label.

**Never:** paywalled features (C4), paid add-ons (C7), in-game ads (D3), data sales (D5), and
everything in table E.

## 6. Answers (Marc and Lucas, 2026-12-14)

The questions this section asked were answered at the Marc and Lucas call
([decisions.md](decisions.md), [meeting-agenda.md](meeting-agenda.md)):

1. **Goal of the money**: aim for income from the start.
2. **Who receives it**: split between Marc and Lucas (handled privately); a company closer to launch.
3. **Ko-fi plus GitHub Sponsors** for the mod (#82).
4. **Supporter badge**: also visible in the mod (#83), with its own remote switch.
5. **Early access**: two weeks, big features only.
6. **Paid cosmetics**: yes, in the client, without asking Mojang first (client.md §5); never capes.
   The really large client features may also be paid (client.md §11).
7. **Artwork licence**: cosmetic art under a separate all-rights-reserved licence.
8. **Contributor agreement**: none; repos go public at the first beta.
9. **Business and taxes**: later, close to launch.

## 7. Answers (Meeting topics 2, 2026-12-19)

The client is a **one-time purchase, about $10**, for the client and the full mod pack, with
baseline cosmetics included and bound to one Minecraft account. Individual cosmetics are sold on
top. **Ultimate+** stays the name: a subscription of about $3 to $5 a month with a battle-pass
style track and maybe more QoL, priced once its contents are set. The supporter badge is shown by
default and can be hidden. No reward-track seasons at launch. The mod stays free (section 5 still
holds for it). Selling the client itself is option C7-like and red under the EULA (section 1.1);
Marc accepts that risk for the client track ([client.md](client.md) section 8). Details:
[decisions.md](decisions.md).

## Sources

Checked 2026-12-14.

**Mojang / Minecraft**
- Minecraft EULA: https://www.minecraft.net/en-us/eula
- Minecraft Usage Guidelines (mods, servers, branding): https://www.minecraft.net/en-us/usage-guidelines
- "Commercial usage guidelines updated" (2020 server monetisation change): https://www.minecraft.net/en-us/article/commercial-usage-guidelines-updated

**Hypixel**
- Allowed Modifications: https://support.hypixel.net/hc/en-us/articles/6472550754962
- SkyBlock security and real-money trading: https://support.hypixel.net/hc/en-us/articles/5520970481042
- API Policy: https://developer.hypixel.net/policies
- Our summary: [research/hypixel-rules.md](research/hypixel-rules.md)

**Platforms**
- Modrinth Rewards Program: https://modrinth.com/legal/cmp-info
- Modrinth project labels (paid features, paywalls, early access, ads): https://support.modrinth.com/en/articles/16567675
- Modrinth Content Rules: https://modrinth.com/legal/rules
- CurseForge Moderation Policies: https://support.curseforge.com/support/solutions/articles/9000197279
- CurseForge Rewards Program terms: https://support.curseforge.com/support/solutions/articles/9000197898-rewards-program-terms-of-service

**Payments and references**
- Patreon fee for new creators (from 4 August 2025): https://support.patreon.com/hc/en-us/articles/36426991446797
- Ko-fi fees compared (2026): https://www.builtbyfoundry.io/blog/patreon-vs-ko-fi-2026-same-1000-month-189-or-101
- GitHub Sponsors: https://docs.github.com/en/sponsors/getting-started-with-github-sponsors/about-github-sponsors
- Lunar+ (reference subscription): https://store.lunarclient.com/category/plus
- Commercial clients' models: [research/commercial-clients.md](research/commercial-clients.md)
- License reasoning: [research/license.md](research/license.md)
