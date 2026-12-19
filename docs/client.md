# The client and the mod: two tracks

Status: **plan, adopted direction** (Marc, 2026-12-14); decisions from the Marc and Lucas call are in
[section 11](#11-decided-marc-and-lucas-2026-12-14). Issue #72. Researched 2026-12-14; prices, approval
processes and rules change, so re-check before acting. Not legal advice.

Related: [architecture.md](architecture.md) (§9 add-ons, §10 rules, §19 cosmetics),
[backend.md](backend.md), [monetization.md](monetization.md), [roadmap.md](roadmap.md),
[license.md](research/license.md), [commercial-clients.md](research/commercial-clients.md),
`LICENSE-ADDONS.md`.

## 1. What Marc decided

- **Two products, built in parallel, not mod first.**
  1. **The mod**: free, open source (LGPL-3.0-or-later), published on Modrinth and CurseForge,
     works in Prism, the Modrinth App, the official launcher, Lunar's Fabric mode and anything else.
     It has the full information and QoL feature set.
  2. **The client**: our own launcher that installs the same mod plus **closed add-on modules** for
     the bigger features, and carries the monetization.
- **No written Mojang permission will be sought** (Mojang does not give it). Marc accepts the risk
  of selling cosmetics and a supporter tier around the client; if Mojang or Microsoft objects, we
  take the paid parts offline. [Section 8](#8-takedown-contingency-plan) is that plan.
- **Growth** comes from Lucas's SkyBlock YouTube audience plus being more polished than SkyHanni,
  Skyblocker and SBO.

Why the split works: the mod stays the safe, trusted base that every launcher can use and nobody
can take away. Everything that carries risk (paid items, account sign-in, our servers) sits in the
client and its services, where it can be switched off without touching the mod.

## 2. What goes in the mod and what goes in the client

The rule of thumb: **reading the game and showing information is the mod. Our servers, our
signature experiences and anything sold are the client.**

| Area | Mod (free, open, any launcher) | Client only (closed add-ons and services) |
| --- | --- | --- |
| QoL features | All of them: every roadmap milestone (Everyday HUD, prices and items, combat and fishing, garden, dungeons, mining, Kuudra, Rift, Diana...) | Nothing held back. Never paywall or withhold a QoL feature |
| HUD and customization | HUD editor, widgets, rules, values, themes, packs | Cloud sync of layouts and settings across PCs |
| Performance | SkyBlock-aware FPS features (architecture §18) | One-click bundle of Sodium and friends, tuned presets |
| Progression (Lucas) | Local, light version: a "what to do next" checklist and local achievements, so Prism players see the idea | **The full system**: quest tree through the whole game, mod XP and mod level, rewards, synced across PCs (#51) |
| Guidance | In-game guides menu (#54) | **Ghost guide** (#69), in-client tutorial videos (#70) |
| Cosmetics | Local cosmetics only the player sees (themes, HUD skins, own-player looks) | **Shared cosmetics** other client users see, free reward track, store (#53) |
| Social | | **Leaderboards and mod ranks** (#52), **party finder with Discord voice** (#56) |
| Account | None needed | Microsoft sign-in in the launcher, Mojang-verified identity for our backend |

Notes:
- Progression split (decided 2026-12-14): a light checklist in the mod, the full system in the client,
  so Prism players meet the idea and have a reason to try the client.
- Hypixel rules apply to both products the same way (architecture §10). A closed add-on gets no
  capability the API does not have; nothing in the client automates, reveals hidden information or
  sends anything for the player.

## 3. How the client reuses the mod and the backend (no rework)

The foundation already has every seam this needs.

- **Closed modules are ordinary add-on jars** (architecture §9 tier 2): Fabric mods that depend
  on our `api` jar and declare their modules through the `skyblockultimate:modules` entrypoint,
  with `@RegisterModule` / `@RegisterFeature` exactly like `features/everyday`. The kernel gives
  them the same lifecycle, settings, kill switches and profiler as built-in features.
- **Licence**: `LICENSE-ADDONS.md` already lets an add-on that uses only the public API carry any
  licence. Two rules keep that clean: (1) a closed module never contains code copied from the mod,
  only calls to `api`; (2) any outside contribution to a closed module needs a contributor
  agreement (monetization question 8). The mod's own source stays public at first release (#17).
- **API maturity**: `api` is `@Experimental` until §4's bar is met, which normally means "no
  outside add-ons yet". Our own closed modules are fine before that because the client always
  installs a **matching pair** (mod version + module versions built and tested together), and an
  add-on with the wrong API range is refused cleanly (§9). Outside add-on authors still wait for
  `@Stable`.
- **The mod never downloads or executes code** (§9) stays true. The **launcher** downloads mod and
  module jars **before the game starts**, like Prism or the Modrinth App do. Nothing inside the
  running game fetches code.
- **Backend**: the client's services are exactly [backend.md](backend.md)'s plan (Cloudflare
  Workers, D1, Durable Objects, R2). Identity stays the **Mojang session-server join check** in the
  game; the launcher's Microsoft sign-in is only for starting Minecraft. Added for the client:
  an add-on download endpoint (signed jars in R2) and, later, entitlements for store items.
- **Data repository** keeps delivering patterns, quests (Lucas's catalogue as data), notices and
  the kill switch to both products.
- **Repositories**:
  - `SkyblockUltimate` (this one): the mod, public at release.
  - ~~`SkyblockUltimate-Client` (new, private)~~: the launcher is open source (§11) and lives in
    `launcher/` in this repository ([launcher.md](launcher.md), decided 2026-12-14).
  - `SkyblockUltimate-Plus` (new, private): the closed modules. Builds against the `api` jar
    published from this repo (GitHub Packages Maven), in its own Gradle build with the same
    processor and test kit.
  - `SkyblockUltimate-Data` and the backend Worker as today.

## 4. Client architecture

```
 Launcher (Tauri 2: Rust core + web UI)                 Our services (Cloudflare)
 ──────────────────────────────────────                 ───────────────────────────────
 Sign-in: MSAL auth code + PKCE in system browser        Release feed: launcher updates,
   → Xbox Live → XSTS → Minecraft token                    mod + module manifests (signed)
   (tokens in the OS keychain)                           R2: module jars, cosmetic assets
 Installer: Mojang version manifest, Java runtime,       api Worker (backend.md): sign-in via
   Fabric loader, Fabric API, mod, modules,                Mojang join, progress, boards,
   perf mods from Modrinth (unmodified)                    cosmetics, party finder, store
 Updater: launcher self-update + content update          Tebex (merchant of record) for sales
 Profiles: "SkyBlock" instance, perf presets
 Launch: builds the JVM command, starts the game
```

### 4.1 Launcher technology

**Recommended: Tauri 2** (Rust core, web front end). Installers of a few MB instead of Electron's
100+ MB, a built-in updater plugin that checks Ed25519 signatures on every update, and a web UI we
can make look as polished as the HUD. The UI can share the HUD's design tokens (themes as JSON).

Alternatives considered:
- **Fork Prism Launcher**: mature (accounts, Java management, Modrinth integration), but C++/Qt,
  GPL-3.0 (our launcher would have to be GPL too), its own UI look, and every Prism update becomes
  a merge job. Good for a fallback, not for a polished branded product.
- **Electron**: fastest to write for web developers, but heavy installers and memory, which clashes
  with an FPS-focused product.
- **Java launcher (JavaFX)**: one language with the mod, but needs a bundled JRE before Minecraft's
  own and looks dated.

### 4.2 Microsoft sign-in (official flow)

- Register our own **Microsoft Entra (Azure) app** (public client, no secret) and use **MSAL**:
  authorization code with PKCE in the system browser (or device code), then Xbox Live → XSTS →
  `api.minecraftservices.com` login and entitlement check, the documented chain every launcher uses.
  Tokens and refresh tokens live in the OS keychain, never in our backend or logs.
- **Mojang allow-list**: new apps must apply at <https://aka.ms/mce-reviewappid>; Mojang reviews
  and manually adds them to an allow list (existing launchers keep access). There is no published
  timeline or criteria, so **apply in phase 0**; it is the longest lead time in this plan. Never
  borrow another launcher's client id.
- If approval takes long or is refused, the client still ships in **profile mode** (4.6).

### 4.3 Install, update and launch

- Minecraft itself is **never redistributed**: game files, libraries and assets come from Mojang's
  servers after sign-in, as in every launcher. Java comes from Mojang's runtime manifest (or
  Adoptium). Fabric Loader and Fabric API (Apache-2.0) from Fabric's servers.
- **Content manifest**: one signed JSON per channel (stable, beta) listing the mod, module and perf
  mod versions with hashes. The launcher verifies our signature and every hash before writing a
  file; a failed check means no launch with that file.
- **Self-update**: Tauri updater, signed bundles, checked at start; content updates apply before
  the game starts, never while it runs.
- **Channels**: stable and beta (beta = supporter early access to new client features, monetization
  B2; never fixes held back).
- **Crash reports**: opt-in upload with the user's consent per report; architecture §10 privacy
  rules apply.

### 4.4 Bundled performance mods

- Sodium, Lithium, ImmediatelyFast, Entity Culling, More Culling, ModernFix and similar, as a
  tested set per Minecraft version, plus Iris as an opt-in. Decided per mod after checking its
  licence and asking the author where the licence is unclear.
- **Downloaded unmodified from Modrinth at install time**, like any launcher, never patched and
  never re-hosted by us (avoids redistribution questions; lesson from Lunar's patched Sodium in
  commercial-clients.md). Our own SkyBlock FPS features stay in the mod.
- Compatibility test: the client's CI starts the game with the full set and runs the self-test
  (`-PsbuSelfTest`) before a set is published.

### 4.5 Protecting the closed modules (honestly)

- **Java bytecode can always be decompiled.** Obfuscation (ProGuard on closed modules only) slows
  copying a little, costs crash-report readability, and stops nobody determined. Do it lightly or
  not at all.
- **The real protection is that the value lives on our servers**: the quest catalogue and progress
  sync, shared cosmetics, leaderboards and party lobbies all need the backend, which knows the
  account (Mojang join) and can refuse unknown clients. A copied jar in Prism gets a ghost guide
  with no route data and a party finder with no lobbies.
- Module downloads need a signed-in launcher session; jars are signed and stored per instance. A
  leaked jar is a nuisance, not a loss: nothing sold is in it.
- Also make the closed modules **not worth stealing as malware bait**: signed releases, a public
  hash list, and a clear "only download from our site" message (fake SkyBlock clients are a common
  account-stealer route).

### 4.6 Profile mode (fallback and first release)

A smaller first version that needs no Microsoft approval: the client app installs and updates a
"Skyblock Ultimate" profile in the **official Minecraft Launcher** (as the Fabric installer does) or
an instance in Prism or the Modrinth App, with the mod, modules and perf set. The official launcher
does the sign-in and the launch. Updates apply when the client app is opened. Used for phase 1, and
kept as the fallback if Mojang's allow-list review is slow or the client id is ever revoked.

### 4.7 Code signing

- **Windows**: unsigned installers trigger SmartScreen warnings, which kill trust for a SkyBlock
  download. **Azure Artifact Signing** (formerly Trusted Signing) from about $9.99 a month,
  identity-validated with a government ID, open to individuals in some regions (US, Canada; check
  Marc's country) and to organizations in the US, Canada, EU, UK and Australia. Otherwise an OV
  certificate from a CA, a few hundred dollars a year on a hardware token.
- **macOS**: Apple Developer Program, $99 a year, for signing and notarization.
- **Linux**: AppImage and Flatpak, no cost.
- Signing keys (Tauri update key, manifest key, Windows/Apple) live in CI secrets and a written
  backup procedure, never in a repo (rule 5). Two people hold the recovery copy.
- **Decided by Marc (2026-12-15):** Azure Artifact Signing with individual validation; the client
  ships for **Windows first** (macOS and Linux later). Steps: [guides/marc-steps.md](guides/marc-steps.md).

## 5. Monetization under the split

This revises [monetization.md §5](monetization.md#5-recommended-model) for the client.

**The mod** stays "free and complete, supported by the community": donations, Patreon or Ko-fi
with off-game perks, Modrinth and CurseForge rewards. No paid features, no store, no ads. That keeps
the mod inside every written rule and on every platform without the "Contains Paid Features" label.

**The client** adds, in this order:
1. **Free to download and use, every feature free.** All client features (full progression, ghost
   guide, party finder, leaderboards, shared cosmetics, the free reward track) work without paying.
   Paywalling them would be "paying for an advantage" on Hypixel, the worst look a SkyBlock product
   can have (monetization C4, red on every count). *Update 2026-12-14: replaced by §11 item 1 (the really large client features may be paid).*
2. **Supporter subscription ("Ultimate+")**: a monthly tier with a supporter badge, extra cosmetics
   each month, more cosmetic slots or outfits, beta channel access, Discord role. Reference: Lunar+.
3. **Cosmetics store**: hats, wings, pets, emotes, name styles, HUD skins, sold through **Tebex**
   (merchant of record: handles VAT, refunds, chargebacks and minors' payment rules). Never random
   rewards (no loot boxes), never tradable, never anything with real-world or SkyBlock-coin value.
4. **Premium reward-pass track** next to the free one: later, only once seasons have content.
5. **Creator codes**: Lucas first, then other SkyBlock creators, with FTC-style disclosure.

**Still never**: paid gameplay features, anything tied to SkyBlock coins, items or carries, loot
boxes, in-game ads, data sales (monetization table E). **Capes**: Mojang's Usage Guidelines name
capes and cape-like items as the one cosmetic servers may not sell; this plan keeps "never sell
capes" (Marc's risk call covers the general rules, but this is the most explicit line and the one
most likely to draw a takedown). Capes may still be **earned for free** in the reward track
(confirmed 2026-12-14).

**What Marc accepted** (2026-12-14): the Usage Guidelines forbid a mod that verifies out-of-game
purchases to unlock in-game content, and the EULA says not to make money from mods. Lunar, LabyMod
and others sell cosmetics anyway and are tolerated. We do the same without asking for permission,
and prepare to switch the paid parts off (section 8). The mod track is not exposed to this.

## 6. Hypixel and platform fit

- Hypixel's allowed-modifications list is about what a client does, not who made it: the same
  feature rules apply. A client gets no extra capability. Using third-party clients is at the
  player's own risk on Hypixel; say so on the download page.
- "Not affiliated with Hypixel or Mojang" on every page and in the launcher's About screen; no
  Hypixel or Minecraft logos; "Minecraft" never in the product name.
- The mod's Modrinth and CurseForge pages may mention the client in the description, without
  banners (CurseForge rule) and without paid-feature labels, because the mod itself sells nothing.

## 7. Trust and polish (how we win)

- The launcher must not be the weak spot: login problems and slow launches are the top complaints
  about Lunar (commercial-clients.md). MSAL in the system browser, keychain tokens, start-up under
  3 s to the main screen, and profile mode as a fallback.
- No ads, no store banners on the play screen. The store is one tab.
- Open-source the launcher (decided 2026-12-14) so players can see it does not steal accounts; the
  closed parts are game modules, not the code that touches the Microsoft login.
- Lucas's launch: a video showing the guided progression and ghost guide in the client, with the
  free mod mentioned for Prism users. Both downloads on one website.

## 8. Takedown contingency plan

Built so that **any one part can go offline in minutes without breaking the others**, and the free
mod is never affected.

| Who objects | To what | What we do | Within |
| --- | --- | --- | --- |
| Mojang / Microsoft (e.g. enforce@minecraft.net) | Paid cosmetics or the subscription | Store and new subscriptions off (backend flag); existing paid items stay visible or are converted to free for everyone; pro-rata refunds of running subscriptions through Tebex | 24 h |
| Mojang / Microsoft | The launcher or its sign-in (client id revoked) | Switch the client to profile mode (4.6): the official launcher signs in and launches; our modules keep working | Same day |
| Mojang / Microsoft | The whole client | Take downloads offline; publish a one-click "keep the free mod" guide for Prism and the Modrinth App; services wind down after 30 days with data export | 48 h |
| Hypixel | A feature | Data-repository kill switch for that feature (both products, about 10 min) | Hours |
| Hypixel | Shared cosmetics or the backend | Backend kill switch; mod and client work without it (architecture §10) | Hours |
| Tebex or a payment provider | The store | Store off; subscriptions paused | 24 h |

Preparation (before the first sale):
- Terms of sale that say cosmetics are a licence to use, can be withdrawn, and that running
  subscriptions are refunded pro rata if the service stops. Tebex's own terms cover the rest.
- A **refund reserve**: keep at least the last 3 months of net revenue available until the store
  has run a year without objections.
- No "lifetime" items or prepaid years at the start.
- Store, subscription, shared cosmetics, party finder and each closed module have their own remote
  switch (backend flag plus data-repository kill switch), tested in CI.
- A short pre-written public notice and a contact address that one of us reads daily.
- A business entity before real money flows (closer to launch, decided 2026-12-14): keeps liability off Marc personally.

## 9. Costs (estimates, not measured)

| Item | Cost | When |
| --- | --- | --- |
| Backend (backend.md §12) | $0 to 1k daily users; about $12 to $25 a month at 10k; $60 to $100 at 50k | Phase 1 on |
| Windows code signing | About $10 a month (Artifact Signing) or a few hundred dollars a year (OV certificate) | Before the first public client |
| Apple Developer Program | $99 a year | When a macOS build ships |
| Domain and website | About $15 a year; hosting free on Cloudflare Pages | Phase 1 |
| Tebex | A share of each sale (check current rates); no fixed cost | Phase 4 |
| Cosmetic art | The largest cost: commissioned 3D models and textures per item; start with a small set and grow with revenue | Phase 2 on |
| Business registration, accountant | Depends on country | Before the first sale |
| Lawyer review of terms of sale | One short paid consultation | Before the first sale |

## 10. Phased plan (both tracks in parallel)

| Phase | Mod track | Client track | Backend and other |
| --- | --- | --- | --- |
| 0, now | Milestones continue (M3 part 2, M4...) | Apply at aka.ms/mce-reviewappid with an Entra app; create the two private repos; Tauri skeleton | Decisions in §11; backend.md decisions |
| 1 | Public beta on Modrinth and CurseForge (#17: repos public); local progress checklist | **Profile-mode client** (4.6): installs and updates the mod and perf set into the official launcher, Prism or Modrinth App; Windows signing | Backend phase 1 (sign-in, kill switch, `/sbu privacy`); website |
| 2 | Further milestones | **Own launcher** with MSAL sign-in once approved; first closed module: shared cosmetics + free reward track (#53); ghost guide (#69) | Backend phases 2 and 5 (cosmetics, party finder) |
| 3 | Further milestones | Full progression with Lucas (#51): quests, mod XP and level, sync; leaderboards (#52); party finder (#56) | Backend phases 3 and 4 |
| 4 | | **Monetization on**: Ultimate+, cosmetics store, creator codes; Lucas launch video | Business set up, terms of sale, Tebex, refund reserve |

Phases 1 to 3 can overlap; the only hard order is approval before the own launcher, and business
setup before the first sale.

## 11. Decided (Marc and Lucas, 2026-12-14)

*Updated 2026-12-19 (Meeting topics 2, [decisions.md](decisions.md)): item 1 is now concrete. The
client is a **one-time purchase of about $10** (client plus the full mod pack, baseline cosmetics
included), **bound to one Minecraft account** (UUID, entered at checkout; transfers by support
ticket from the website's help section). **Individual cosmetics** are sold on top, and
**Ultimate+** (name kept, about $3 to $5 a month, set later) carries a battle pass and maybe extra
QoL. Section 5 item 1 ("free to download") no longer holds for the client; the mod stays free.
Selling the client itself is a bigger EULA risk than selling cosmetics; section 8 covers it.*

Answered at the Marc and Lucas call; full entry in [decisions.md](decisions.md), items in
[meeting-agenda.md](meeting-agenda.md).

1. **Client features**: not all free. Everything the popular free mods offer stays free and the
   free version must beat all of them, but **the really large client features may be paid**.
   Never a SkyBlock advantage (Hypixel rules); covered by the takedown plan (§8).
2. **Progression split**: light checklist in the mod, full system in the client.
3. **Capes**: never sold; earned capes are fine.
4. **Launcher**: open source; the game modules stay closed.
5. **Technology**: Tauri 2.
6. **Business**: revenue is split between Marc and Lucas (terms handled privately); a company is
   set up closer to launch.
7. **Names**: the client is called **Skyblock Ultimate**; "Ultimate+" is a placeholder to revisit.
8. Also decided: apply for Microsoft sign-in now from a project account (#80); the client gets its
   own website (#81); the **supporter badge is visible in the mod too** (#83), which brings a small
   part of the Usage Guidelines risk into the mod, so it gets its own remote switch.

## Sources

Checked 2026-12-14.
- Mojang, Java Edition game service API review process (new apps apply at aka.ms/mce-reviewappid):
  https://help-redesign.zendesk.com/hc/en-us/articles/38994884924941-Java-Edition-Game-Service-API-Review-or-Application-Process
- Microsoft authentication scheme (MSAL → Xbox Live → XSTS → Minecraft services):
  https://minecraft.wiki/w/Minecraft_Wiki:Projects/wiki.vg_merge/Microsoft_Authentication_Scheme
- Azure Artifact Signing pricing: https://azure.microsoft.com/en-us/pricing/details/artifact-signing/
- Artifact Signing for individuals (from $9.99 a month, ID verification):
  https://techcommunity.microsoft.com/blog/microsoftsecurityandcompliance/-/4273554
- Artifact Signing regions (organizations in Australia from July 2026):
  https://learn.microsoft.com/en-us/answers/questions/5834570/when-will-azure-artifact-signing-support-australia
- Tauri 2 updater (signed updates): https://v2.tauri.app/plugin/updater/
- Minecraft EULA and Usage Guidelines, Tebex, Lunar+: see [monetization.md](monetization.md#sources)
- Commercial clients: [research/commercial-clients.md](research/commercial-clients.md)
