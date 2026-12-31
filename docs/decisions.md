# Decisions

Newest first. One entry per decision: date, what was decided, why.

- **2026-12-30**: **A size slider for almost everything in the setup tour, and smaller numbers on the bars** (Marc, #160). This replaces his round 10
  wish that chat size is the only size there. A size set in the tour and one set in the HUD editor are the same value.
- **2026-12-30**: **Build what players wish for, except the old item look** (Marc, #1685: "Start working on all of them besides the second one, we can
  just make our modpack compatible with that one"). So: the party finder for every activity, no doubled features beside SkyHanni or Skyblocker, the quest
  and chapters tracker, and the small ones. Evidence: [player-wishes.md](research/player-wishes.md).
- **2026-12-30**: **Answers to an NPC stand in the small dialogue box, never on a card** (Marc: "when there are options there should be the
  ability to more easily click the option you want but we dont ever need these big pop ups on the screen"). The Confirm card and its big title are
  gone. Each answer has a number key while you talk with that NPC. A question nobody started takes no number key and stays in chat, unless a Yes
  or No key is bound.
- **2026-12-30**: **The best upgrades are those with the most gain per coin** (Marc, #1649: "not just the cheapest upgrade as a lot of upgrades are
  useless"). Missing upgrades and Gear upgrades sort by what a step does for the job of the piece, divided by its price, and leave out what does nothing.
  On fighting gear only damage and defense count, equally (Marc: "just focus on whatever would raise damage or defense the most on that specific item").
  The estimates behind it are ours: [upgrade-value.md](research/upgrade-value.md).
- **2026-12-30**: **Using an item never asks, and being rare is no reason to ask** (Marc: "Still way too many rare item protections. It even asks me
  before I drink a god potion"). Consumable and Quick Craft protection are off, salvage and trades ask only about locked items, an NPC sale from 1M
  coins lost. What still asks: [prices.md](prices.md#item-protection-itemguard-service).
- **2026-12-29**: **No sunbursts anywhere** (Marc, #160: "looks pretty unprofessional"). A new drop opens the **Door** by default, and every design of
  it ends with the item in its slot of the collection. Also his picks: motion Slide, tab list columns below each other, and the number of a stack in the
  game's own letters, half size and gray. For a new level he wanted other designs: Track, Band and Crest are built, his pick is open.
- **2026-12-30**: **Pets show themselves, not our marks** (Marc: "so you can actually see what the pets are"). No held-item letters, a level half the
  size, none on a maxed pet. He also asked for a list of his most used pets where a click equips one: [Most used pets](prices.md#most-used-pets-itemsfrequent_pets).
  One press is one click. It is **on by default** with 5 pets (Marc: "Yes on by default for everyone. Can be turned off"), the only exception
  to his rule of 2026-12-28 that what clicks for the player starts off.
- **2026-12-30**: **The NPC dialogue box is never in the way** (Marc: "more often than not it is an annoyance rather than a benefit"). One small box over the
  hotbar with everything an NPC says as one text, nothing to click through, gone for any menu or other screen and not back after it, and only for lines you have not
  read before. Hotbar, crosshair and chat stay in sight; this replaces "it should cover your hotbar" of round 5. How: [design-language.md](design/overhaul/design-language.md), 9.10a.
- **2026-12-30**: **Whoever takes commissions says nothing in the dialogue box** (Marc: "The player will know they can turn in their commissions"): the
  King, the Emissaries in the mines and Queen Mismyla on the phone, their first greeting too. The lines stay in chat. The **Hand in** mark no longer
  lists the finished commissions over the NPC.
- **2026-12-29**: **The NPC dialogue box is only for what is said to you** (Marc: Don Expresso "shouldn't open a text box when he sends his messages
  to everyone in the lobby"). The game marks both kinds of line the same way, so the player's own click, answer in chat or ringing Abiphone decides,
  not a list of names. An NPC who speaks up by themselves as you walk by stays in chat too (`core.dialogue.NpcTalk`).
- **2026-12-29**: **Far waypoint names may be small** (Marc: big ones are "too distracting"). They shrink beyond 32 blocks instead of 64, down to half,
  and by real distance, so a name at the edge of the screen is no larger than in the middle. The setting is Text shrinks beyond.
- **2026-12-29**: **A picked up dot sounds like a light key press** (Marc: like our typing sound, but "slightly lighter and cleaner", "isn't distracting but
  is satisfying"). Light is the default, Clean and Wood tap are options, picked by ear from six; the click with a note and the plain click are gone. Light
  and Clean are made from our own five Deep keys, Wood tap from the wood recordings beside them (sources in `docs/design/overhaul/mocks/snd16/SOURCES.md`, all CC0).
- **2026-12-29**: **Guide lines find their own way over the real ground** (Marc asked for best routes from scanned maps, #1612). The mod reads the
  chunks the game loads anyway and keeps only where a player can stand, on the player's PC. We ship no copy of Hypixel's builds.
- **2026-12-29**: **Dots to pick up as a third look of the guide line** (Marc: "a pacman trail aswell", with a satisfying sound). The flat dots stay the
  default, as he chose on 2026-12-28. The sound is his own item click with one vibraphone note (both CC0 and already ours), on a calm scale, not a coin sound.
- **2026-12-29**: **One activity card and one Now line under the scoreboard** (Marc, #1597), drawn in whichever scoreboard style the player picked. The
  card changes with what you do, the line says the most urgent thing on any island, and both are usually empty. Garden rates wait for the details key, the
  dungeon map stays on by default, Critter Safari has no standing line. Cards the player added or moved stay. Rules: [quiet-screen.md](quiet-screen.md).
- **2026-12-29**: **Notes from the setup tour** (Marc, #160): every card style docks, No panel has nothing behind it, holiday edges are on by
  default, the logo and the tour follow the color set: [feedback-round18.md](design/overhaul/feedback-round18.md).
- **2026-12-28**: **The screen stays quiet by default** (Marc, #1597). Everything stays the default preset but adds no cards. Off, kept as options:
  tunnel map, warp suggestion card, shaft pity, cold, Mining XP, gem distance, Vitality, and the same kind of card in every other area. The suggested
  warp gets a key. Chat stands beside the hotbar. Goal: the screen decides by itself what is needed now. Rules and counts: [quiet-screen.md](quiet-screen.md).
- **2026-12-28**: **Marc answered the holiday catch-up page**, 100 choices about looks, defaults, rules, the online service
  and prices. A plain "as built" below means that nothing changes.
  - **Looks, round 17** (#160). *The five big ones:* Lite's own screens and the game's match in pixels, one Bar frame for every
    screen, Spotlight behind an open screen, cards Docked, One number for how loud a card may be. *Defaults:* XP bar Matching,
    hotbar Slab, Lite cards Fade all, boss bars Inside, settings rows One block, title buttons Bottom row (Only words and Left
    column stay as options), player list Two halves (Side strip and Three numbers as options), level up Lift, best hit Heavy, warp
    Block wipe, collection log Into the slot, guide line Dots, Card edges at Halloween, Christmas and Easter (off by default).
    Pop-ups use Unroll and are **off by default**. Extra color sets: Tide first, then Moss and Graphite.
    *Next step in a dungeon:* under the crosshair, but more like a waypoint, with something like the ladder at the top of the
    screen; Role strip and Arrow block as options.
    *Small ones:* the settings screen gets a title, a screen closes with ×, facts in columns, "6m" instead of "6m 0s", fight
    timers "1m 23s", crop milestones show only the time, Heart of the Mountain and Forest only the next cost, "+4 more" with
    scrolling, event reminders in one line, no hotbar or crosshair on the death screen, our font for names in the world, softer
    beams, a dot that shows where you look on our maps.
  - **What players see by default** (#1577, #160, #175). The default preset is **Everything**. Inside it the Skill XP card stays
    hidden until added, the party card shows only when someone needs help, **no event reminders until the player turns them on**, and
    three alerts start off. Classic tooltips wait for Shift. One shopping list, one fishing clutter feature, one Bits card, one card
    size in the HUD editor, chat lines hidden only in Chat filter, color-blind colors in the setup tour, `/sbu find forget all`
    asks first. Wardrobe and Loadouts stay two features, because they are two menus. Distances stay "m". Three dungeon and chat
    cuts wait until Marc has played.
  - **Rules and features** (#1577). Allowed: Odin route packs as import, hiding the 2x2 crafting grid, a carry tracker, a Garden
    visitor guard (off by default), other movement and break keys while holding a farming tool, one key press for one click on a
    menu slot, a SkyCrypt button in Discord status. The Inferno minion guard is **on** by default. This makes narrow exceptions to our
    own rule against input ([hypixel-rules.md](research/hypixel-rules.md), section 5). Left out: keeping the SkyBlock resource
    pack between servers. **The SkyShards fusion list ships** (#1438): the project is MIT; that its data came from a wiki was part of
    the question. The five calls the assistants made on 2026-12-25 are fine: no published corpse places, no full-screen world map,
    no aiming points for the M7 dragons; the outline on a possessed Sven wolf and the question about Zorro's Cape stay.
  - **Client and pack browser.** The ghost guide comes first (#69); the free mod gets markers and a route line, Lucas records the Hub
    route, and the suggested settings are the start. The party finder screen is a closed part of the client (#100). The pack
    browser keeps its shape (#1507); Community opens at the beta **with a report button**; creators are asked much later, once Marc
    likes the current state.
  - **Online service** (#1578, [backend.md](backend.md)). As built: purchase records stay after a deletion, 7 days offline, a ban
    blocks online features only, a second order for the same account is refused, the off switch also stops purchase checks, the
    admin log keeps a deleted id for two years, bans have no end date, a player who never signed in cannot be banned. Changed: a
    party's voice channel stays open while people are in it and talking; if only AFK people are left, they move to an AFK channel and it
    closes. The older Discord to-do commands are for Developer only. **Players get a whole new Discord server** (#1579); the current one
    stays for development.
  - **Prices** (#1578). Clean prices count stacks per piece, New Year Cakes and skinned pets get prices of their own first, and
    we are told when prices stop for a day.
  - **Money.** Creator codes last 12 months on an account and start with 5 to 10 invited creators. The supporter badge comes after
    Ko-fi and GitHub Sponsors (#83), the contents of Ultimate+ later (#701). The figures are kept outside this repository.
  - **Website** (answered 2026-12-30). It goes online after new screenshots, not before (#81).
  - **Tidy-ups.** Decisions for Marc 2 and the self-hosted runner plan are closed, so are the last five roadmap areas (#26, #32, #34,
    #39, #40). The feature manager keeps choosing the order. A new launcher may be published once the Windows check has passed.

- **2026-12-24**: **Credits to other mods stay at an absolute minimum** (Marc: "keep credits to an absolute minimum"). New work
  adds only the notices a licence requires, in a licence file beside the data or code, not on in-game screens. Every required
  notice stays, because it is what allows the use, and we never claim to have collected others' data. Finished work stays as it is.
- **2026-12-24**: **Bobby's feature goes into our own mod** (Marc: "also worth integrating that bobby mod into our own"). This
  reverses the scoping of 2026-12-23. Our own code, off by default, drawn only: features and other mods never see
  remembered ground as loaded. An exception to architecture 18.2, rule 3, noted there.

- **2026-12-24**: **We may use other mods' data** (Marc: "Yes you can use other mods data i encourage it"), when its
  licence allows it and we credit the source. Allowed: MIT, BSD, Apache-2.0 and LGPL-3.0(-or-later) projects, from their
  published repository, with project, commit, licence and notice in or beside the file. Not allowed: GPL and AGPL data
  (it would change our own licence), LGPL-2.1-only, projects without a licence, and anything taken from a jar. SkyHanni's
  code stays ideas only; its separate data repository, SkyHanni-REPO, is MIT and may be used. This also settles what we
  already ship from NotEnoughUpdates-REPO (recipes, essence perks, reforge fees, minions, item sources) and the six fossil shapes from
  Skyblocker. Lists we did not check live say so and never claim to be complete.

- **2026-12-19**: **Meeting topics 2 answered** (Marc, for Marc and Lucas; all 18 items in
  [meeting-topics-2.md](meeting-topics-2.md), issue #130). They replace the working defaults of
  2026-12-14 below.
  - **Progression.** Veterans get credit by menu sync, credit by implication and redoing cheap
    quests (#93); revisit before launch so switchers do not feel behind long-time users, without
    giving progress away. **Achievements give no XP**, only titles and badges. Quests credited by
    implication count toward cosmetics. Quests on shared co-op stats complete from the co-op total
    and say so in their text. Leaderboards rank each player's best profile (#52). No reward-track
    seasons at launch (#53).
  - **Paying for the client** (replaces the module split of 2026-12-14). A **one-time purchase,
    about $10**, gives access to the client and the full mod pack, with a baseline set of cosmetics
    included. **Individual cosmetics are sold separately** on top. **Ultimate+** (name kept) is a
    subscription of about $3 to $5 a month with our version of a battle pass and maybe more QoL
    features; its price is set once its contents are. The free mod stays free and complete, and
    nothing paid gives a SkyBlock advantage or sells a cape (unchanged).
  - **Purchase bound to one Minecraft account.** The buyer enters their Minecraft account at
    checkout; the launcher works only when signed in with it (checked by account UUID, since names
    change). Typos and transfers go through a support ticket linked from the website's help
    section, not advertised elsewhere.
  - **Supporter badge** shown by default; supporters can hide theirs (#83).
  - **Ghost guide and guides.** Mascot: a small floating spirit (#79). First route: Hub fairy souls
    (#69). First five guides: fairy souls, first days, skills and collections, Garden unlock, first
    Dungeon (#54).
  - **Beta and community.** Marc and Lucas say when the closed beta is ready (no fixed checklist).
    A new public Discord server opens at beta. No general moderation: only what players do inside
    our client (party finder notes, names, voice) needs a report path; abuse in Hypixel chat,
    Discord or voice is handled with those platforms' block tools. Crash reports are opt-in only;
    no usage stats.
  - **Cosmetics.** We make a starter set ourselves and commission art later, once there is income.
  - **Risk noted.** Selling access to the client is the clearest case of the EULA's "don't make
    money from mods" ([monetization.md](monetization.md) 1.1), stronger than selling cosmetics.
    It falls under Marc's accepted takedown risk ([client.md](client.md) section 8); the free mod
    is not exposed to it.

- **2026-12-19**: **Health and mana are pixel bars with icons.** Marc sent a screenshot as the
  example to use; it replaces the thin gauge of round 7. Our own art, same place and data
  (design-language.md 9.10).

- **2026-12-19**: **Microsoft sign-in is on by default in the launcher.** Mojang approved our
  Entra app "Skyblock Ultimate" (`ede2a781-4681-4647-a818-7da3eba148eb`) for the Minecraft services
  allow list (#80). The client id is public, so it is built into every launcher build
  (`SBU_MSA_CLIENT_ID` can override it). Profile mode stays as the fallback.

- **2026-12-15**: **Proposal, awaiting Marc's OK: three looks, Overhaul, Lite and Classic.**
  Marc (round 4) wants the MMO look optional: "a toned down version of the full out UI redesign.
  So people don't feel forced into the visual overhaul". A Look is an Appearance preset over the
  existing `appearance.*` settings: Overhaul (everything restyled, theme `MODERN`), Lite (our cards,
  tooltips and menus in a calm new `LITE` theme; vanilla title, pause, hotbar, chat font and bars
  kept), Classic (theme `VANILLA`, game font, no vanilla surface restyled, every QoL feature kept).
  Picked on first launch before Minimal / Balanced / Everything, changeable anytime, overridable per
  surface in Advanced mode. Plan: [themes.md](themes.md). Bars direction for Overhaul: **Sleek**
  ([round4-mmo-bars.md](research/ui-overhaul/round4-mmo-bars.md)).

- **2026-12-15**: **Every PR names its issue, enforced by CI.** Lucas's first PR (#149) did the work
  well but skipped the claim and close steps, so the board showed #48 unassigned and #126 open. A
  "Linked issue" check (`.github/workflows/pr-issue.yml`) now fails a PR without `Closes #n`,
  `Part of #n` or `No issue: why`, and assigns the linked issue to the PR's author with `doing` if
  nobody holds it. PR template and an AGENTS.md pre-flight list carry the same steps.

- **2026-12-14**: **Working defaults while Marc is away** (*Meeting topics 2 part replaced by the 2026-12-19 entry above*; provisional; Marc asked the assistants to
  use their best judgment). Until Marc and Lucas answer [meeting-topics-2.md](meeting-topics-2.md)
  and Marc answers [decisions-for-marc.md](decisions-for-marc.md), work follows the recommended
  option of each item. The ones that unblock work now: veterans get credit by menu sync, credit by
  implication and redoing cheap quests, self-report only for manual quests and never for cosmetics
  (#93); achievements give the same XP as a quest; implied quests count toward cosmetics; the launcher
  treats progression, party finder and leaderboards as free modules and the ghost-guide route library,
  cloud sync, premium track and extra cosmetic slots as Ultimate+ (#89); the quests data set is added
  to the data repository (#94). Anything that spends money, creates accounts or goes public waits for
  Marc. Issue #130.

- **2026-12-14**: **Ordered "next" lists per person** (Marc: Lucas's assistant or the Discord
  server must hand him a list of what to do first). `docs/next.json` orders each person's items with
  a first step; `node tools/todo.mjs next`, `/next` and the board's "Next up" read it. A file, not
  labels, because order matters and a label cannot express it. Lucas's order: setup (#126), the
  guided recording (#48, which also covers most of #60, #96, #103), the first quest chains (#92),
  then the remaining in-game recordings, the progress-before-install decision (#93) and the mascot
  brief (#79).
- **2026-12-14**: **The launcher lives in `launcher/` in this repository** (delegated; Marc asked
  for the launcher to be started, issue #89). The launcher is open source since the Marc and Lucas
  call, so a separate private `SkyblockUltimate-Client` repo (client.md §3) no longer fits: one
  repo keeps one licence, one board, one CI and one PR for changes that touch the mod and the
  launcher. Closed modules still get their own private repo. Splitting later stays possible
  (`git subtree split`). Also chosen for the foundation ([launcher.md](launcher.md)): Rust core
  crate with a thin Tauri 2 shell and a no-build HTML UI; **profile mode first** (installs into the
  official launcher or Prism, which sign in) while Microsoft approval (#80) is pending; Microsoft
  sign-in built behind an interface and switched on by a build-time client id; a signed content
  manifest with its own Ed25519 key, SHA-512 hashes and a never-decreasing serial; closed modules
  installed only as a matching set and only with a backend token.

- **2026-12-14**: **Guides live in `docs/guides/` and as Discord threads** (Marc). Setup for Lucas,
  the guided recording walkthrough, and how both assistants hand work to each other (including the
  steps for turning a recording into verified patterns). Each is posted in full as its own `#plans`
  thread by the existing plans workflow and kept current from the doc, so the Discord copy is never
  stale and no new channel or secret was needed. Raw recordings never leave the recorder's PC except,
  at most, to `#dev-chat`; only scrubbed copies are committed.

- **2026-12-14**: **Shared to-do handoff** (Marc). Any assistant either of us uses (Claude Code,
  Codex, ChatGPT) must see the to-do list, claim items and follow the same rules straight from the
  repo. GitHub issues stay the list; a **claim** is assign yourself + `doing` + a comment, made with
  `node tools/todo.mjs claim <n>` (or `/start` in Discord), which refuses items someone else holds.
  Owner labels `for-lucas` / `for-marc`. CLAUDE.md "Start here" holds the flow; AGENTS.md (read
  by Codex and other agents) repeats the rules. A separate Discord `#handoffs` channel was not
  added: progress notes are issue comments and already appear in `#activity`. Issue #85.

- **2026-12-14**: **Decisions from the Marc and Lucas call** ([meeting-agenda.md](meeting-agenda.md),
  numbers below are its items). These replace the matching recommendations and open questions in
  client.md §11, backend.md §14 and monetization.md §6.
  - **Team.** One owner per area with the final say there (1.1); money, legal and public
    announcements need both. Time commitment and the terms between Marc and Lucas are handled
    privately, outside this repository (1.2, 1.3).
  - **Progression (Lucas).** Light checklist in the mod, full system in the client (2.1).
    **Flat XP:** every quest gives the same XP and a level is a fixed number of quests (for example
    10); quests take longer as the game gets harder (2.2). **Progress before install:** not decided
    yet; first list every quest the mod cannot prove from game data, then decide (2.3, issue #77).
    **Everything per profile** (quests, XP, level); cosmetic unlocks carry over between profiles
    (2.4). Lucas drafts quests in a shared sheet from our templates and the assistants turn them
    into data; quest menus show the skins of the NPCs, bosses and mobs involved (2.5, issue #78).
  - **Cosmetics and guides.** Where cosmetic art comes from is decided later (2.6). The ghost guide
    is **our own slightly translucent mascot** (2.7, issue #79). Lucas and the assistants keep
    guides current at first, the community later (2.8).
  - **Client.** Apply for Microsoft sign-in (Mojang allow list) **now, from a project account**
    (3.1, issue #80). **Tauri 2** (3.2). **Open-source launcher, closed game modules** (3.3). The
    client is called **"Skyblock Ultimate"**; "Ultimate+" is a placeholder to revisit (3.4).
  - **Release.** No date set (4.1). Publish on **Modrinth, CurseForge and GitHub releases**; the
    client gets **its own website** (4.2, issue #81). Repos **public at the first beta, no
    contributor agreement** (4.3, #17). Cosmetic art under a **separate all-rights-reserved
    licence** (4.4). A **small closed beta group** from Lucas's community, downloads only from our
    official channels (4.5).
  - **Money.** **Aim for income from the start** (5.1). **Client features:** everything the popular
    free mods offer stays free and the free version must be better than all of them, but **the
    really large client features may be paid** (5.2; this replaces "all client features free").
    **Never sell capes**; earned capes are fine (5.3). Revenue is split between Marc and Lucas; a
    company waits until close to launch (5.4). **Ko-fi plus GitHub Sponsors** for the mod (5.5, issue #82).
    **Supporter badge also visible in the mod**, so mod users can see who runs the paid client (5.6, issue #83).
    **Two weeks** of early access for supporters (5.7).
  - **Backend.** **Cloudflare** (6.1). **Cosmetic progression counts only what can be confirmed**
    (6.2) and **we never use our own Hypixel API key**; the mod must confirm things itself from what
    the game shows (6.3). **Fixed pool** of Discord voice channels (6.4). **Marc** is the named
    privacy contact (6.5).
  - Risks accepted with 5.2 and 5.6 (see [client.md §5](client.md#5-monetization-under-the-split)):
    a paid feature must never give a SkyBlock advantage (Hypixel rules), and a mod that shows a
    badge for an out-of-game purchase is close to the "verify out-of-game content" clause of
    Mojang's Usage Guidelines. Both fall under the takedown plan (client.md §8).

- **2026-12-14**: **Two products: the mod and our own client, built in parallel** (Marc).
  [client.md](client.md), issue #72.
  - The **mod** stays free, open source and complete for every launcher (Prism, Modrinth App,
    official launcher, Lunar): all QoL and information features, never paywalled or held back.
  - The **client** is our own launcher that installs the same mod plus **closed add-on modules**
    (ordinary add-on jars under `LICENSE-ADDONS.md`, using only the API) for the full progression
    system, ghost guide, shared cosmetics, leaderboards and party finder, and carries the
    monetization. The launcher downloads jars before the game starts; the mod itself still never
    downloads or executes code (architecture §9).
  - **No written Mojang permission will be sought** (Mojang does not give it). Marc accepts the
    risk of paid cosmetics and a supporter tier in the client and the team prepares to take paid
    parts offline if Mojang objects (client.md §8). This replaces monetization.md's "Phase 3 only
    after asking Mojang".
  - Why: the mod stays the safe, trusted base nobody can take away; risk (sales, sign-in, servers)
    is isolated where it can be switched off. Growth: Lucas's YouTube audience plus polish.
  - Recommended then, answered at the 2026-12-14 call (see above): all client features free; "never sell capes"
    kept; light progression checklist in the mod; open-source launcher; Tauri 2.

- **2026-12-14**: **Every big plan gets its own Discord thread** (Marc), in the `#plans` forum,
  posted and updated automatically from `docs/plans.json` when the doc changes on main.

- **2026-12-14**: **Issues stay in sync with the work** (Marc): every thread marks its issue `doing`
  when it starts and closes it with a link when done or approved, so the Discord board is current.
- **2026-12-14**: **Team rule approved** (Marc): nobody opens the Essential mod's own source
  repository (source-available licence forbids using it as a reference). Essential's open-source
  libraries (Elementa, Vigilance, UniversalCraft, LGPL-3.0) are fine. See research README §5.

- **2026-12-14**: **Guided progression is the top priority** (Marc). Quests through the whole game,
  custom achievements and a mod level that unlocks rewards (mainly cosmetics) are the mod's core
  identity. Lucas designs it; the foundation hooks it needs are listed in
  [roadmap.md](roadmap.md#top-priority-guided-progression-quests-achievements-mod-level).
  Meanwhile the first QoL milestone is **A, "Everyday HUD"** (custom widgets, clock and event
  timers, coin and skill trackers, chat alerts), chosen because it uses verified readers and builds
  the Triggers, rules and tracker storage that quests need. Default ids (`skyblockultimate`,
  `io.github.maltenn.skyblockultimate`, `/sbu`) approved the same day.
- **2026-12-14**: **UI toolkit and HUD model built** ([ui-toolkit.md](ui-toolkit.md)). Features
  describe HUD content as `Element` trees from a content function that reruns only when a value it
  read changes; draw lists are cached and replayed. Placement is target + two of nine anchors +
  offset + scale, clamped when drawn only; layouts are a base plus sparse per-context overrides in
  their own file. The editor model (snap, auto-anchor, attach, multi-select, undo/redo, resolution
  preview) is pure Java in `core`; only the painter and input plumbing are in `platform`.
- **2026-12-14**: Project tracking lives in **GitHub Issues** (labels `idea`, `todo`, `doing`; closed =
  done) and is mirrored into Discord: a GitHub webhook feed, a live board message edited by a GitHub
  Action, and slash commands served by a Cloudflare Worker. No always-on PC needed. See
  [discord.md](discord.md).
- **2026-12-14**: **Data repository delivery and integrity** ([data-repo.md](data-repo.md)).
  Data is published as signed GitHub releases (gzipped JSON bundle, Ed25519-signed index, the
  public key built into the mod); each data set has its own schema version folder and old
  versions are kept in parallel; a bad data set keeps its last good copy; no built-in key means
  bundled data only. Pattern overrides carry their own examples. Why: data must be fixable in
  minutes without a release, but never become a way to push anything into players' games.
- **2026-12-14**: **Hooks are optional, with polling as the fallback.** No mixin may be
  "required"; each hook reports to a `HookWatch` and its consumer polls while the hook is missing
  or unproven. Why: other mods and Minecraft updates break injection points, and that must
  degrade one capability, not crash the game.
- **2026-12-14**: **Feature registration by annotation processor** (`@RegisterModule` on the
  package, `@RegisterFeature` on the class), generating a `ModuleProvider` per module. Feature
  classes load only on first activation.
- **2026-12-14**: **License: LGPL-3.0-or-later**, with a written permission that add-ons and
  packs may use any license (`LICENSE-ADDONS.md`). Marc delegated the choice. Main reason: it is
  the only option that lets us adapt code from Skyblocker and NotEnoughUpdates (same license) while
  still absorbing MIT and Apache-2.0 code; forks must stay open; add-on authors are unrestricted.
  Cost: the source must be public from the first release. Changeable until the first public
  release or outside contribution. Full reasoning: [research/license.md](research/license.md).
- **2026-12-14**: **Target Minecraft 26.4** (Marc). The platform layer moves from 26.3 to 26.4;
  the port should touch only `platform` and version properties (architecture.md §20).
  **Done 2026-12-14:** it changed only the version lines and one call in `platform` (Minecraft
  renamed its text visitor to `visitUnbounded`). No leak into `api`, `core` or `domain`.
- **2026-12-14**: **Cosmetics are in scope** (Marc). Local cosmetics first; shared cosmetics need
  an optional service of ours and are a later decision (architecture.md §19).
- **2026-12-14**: **FPS optimisation is a product feature** (Marc): our own paths near zero cost,
  plus optional SkyBlock-aware culling features that only skip drawing and work alongside Sodium
  and Iris (architecture.md §18).
- **2026-12-14**: **Own UI toolkit** for the settings screen and HUD editor (no existing library
  fits; YACL at most a stopgap). Supersedes the earlier "replaceable GUI library" starting point.
  From the UI research (pull request 3); see architecture.md §17 for the other adopted findings.
- **2026-12-14**: **Settings storage**: values kept as JSON by stable id, unknown ids preserved,
  overrides (kill switch) in memory only, feature toggles are the settings `<feature id>.enabled`.
  JSON library: Gson (the one Minecraft already ships).
- **2026-12-14**: **Platform build**: Minecraft 26.3 (now 26.4, see above), Fabric Loader 0.20.1, Fabric API 0.169.4,
  Loom 1.20.2, Gradle 9.9.4 (Loom needs a newer Gradle than 9.1). Minecraft 26.4 is already out;
  moving up is a `platform`-only change once Hypixel players move.
- **2026-12-14**: **Hypixel Mod API**: compile against Hypixel's own library (`net.hypixel:mod-api`,
  compile only) and require the official Fabric mod (`hypixel-mod-api`) at runtime. We never
  bundle or reimplement it.
- **2026-12-14**: **Captured facts are recorded as JSON lines** (`{"tick":..,"type":..,"fact":{..}}`,
  Gson, not bundled in our jar because Minecraft ships it). Type names are a stable format: add
  freely, never rename.
- **2026-12-14**: **Command keybinds are in scope** (Marc): one deliberate key press or click may
  send one chat command; no chains, repeats, timers or game events as the cause.
- **2026-12-14**: **Features never import Minecraft classes: kept** after research
  ([research/minecraft-isolation.md](research/minecraft-isolation.md)); Marc leans the same way.
  Cost controls: API views implemented by Minecraft's own classes, intent-based drawing, adapter
  companions inside `platform`.
- **2026-12-14**: **No API keys and no proxy backend.** Hypixel's API policy forbids asking players
  for keys, shipping keys and proxying the API for third parties
  ([research/hypixel-rules.md](research/hypixel-rules.md)). Keyless public endpoints only.
- **2026-12-14**: **Default names** (Marc can change them until the first release): mod id
  `skyblockultimate`, package `io.github.maltenn.skyblockultimate`, command `/sbu`, data repo
  `SkyblockUltimate-Data`.
- **2026-12-14**: **Build**: Gradle 9 multi-project, Groovy build files, JUnit 5, warnings as
  errors, language level from the `javaRelease` property (25). GitHub Actions builds every pull
  request.
- **2026-12-14**: Foundation architecture adopted as written in [architecture.md](architecture.md)
  (proposed by review of the first design sketch; Marc to confirm the open questions in its §16).
  The individual decisions:
  - **Four layers, one-way dependencies**: `features` use only `api`; `core` (kernel), `domain`
    (Skyblock state) and `platform` sit below. Enforced by separate Gradle projects. Why: boundaries
    that are only conventions eroded in all three reference mods.
  - **Only `platform` touches Minecraft, Fabric and mixins.** Features compile without Minecraft on
    the classpath. Why: Hypixel SkyBlock is reported to accept only the two newest Minecraft
    versions, so ports are routine; this confines each port to one project and lets features be
    unit-tested without the game.
  - **Feature lifecycle with owned resources** (`FeatureContext`): the framework registers and
    releases everything a feature uses. Inactive features cost nothing. Why: none of the reference
    mods can truly disable a feature.
  - **Modules may depend on other modules' exported APIs** (declared, acyclic), never on internals.
    Replaces "modules never talk to each other", which was unworkable.
  - **API maturity levels**: all `@Experimental` until four probe features and three real feature
    areas have used it; then `@Stable` with its own semantic version. Why: freezing an unproven
    API is how foundations get reworked.
  - **Add-on shaped now, public add-on jars later** (after `@Stable`). The mod never downloads or
    executes code. Data-only **packs** are the first community extension.
  - **Customization spine: Values, Triggers, Actions.** Custom HUD, rules, packs and any future
    scripting are front-ends over these registries. A script engine is not built now.
  - **Data tiers**: data and fixed-schema declarative content in a schema-versioned data repo;
    logic stays in Java. Remote data may correct and disable, never enable, change user settings or
    deliver code.
  - **Threading**: all feature and domain code on the client thread; network thread only captures
    immutable facts; background work through the feature context.
  - **Hypixel rules in the design**: the API has no input, movement, packet or menu-interaction
    capability; one rate-limited outbound gateway for single user-initiated commands; rules rating
    per feature; remote kill switch.
  - **Features describe what to draw; `platform` draws.** One HUD system and one editor.
  - **Testing basis**: recorded game facts replayed without Minecraft; every pattern needs an
    example; architecture tests in CI.
  - **Settings GUI**: our own settings schema, rendered through a replaceable GUI layer. MoulConfig
    is ruled out (needs the Kotlin runtime). Supersedes the "YACL or MoulConfig" note in
    comparison.md §5.
- **2026-12-13**: The mod is written in **Java** (Marc). Java matches Skyblocker, needs no Kotlin
  runtime, and annotation processing covers compile-time registration. Planned platform: Fabric,
  MC 26.3, Java 25.
- **2026-12-13**: The project lives in a private GitHub repo shared by Marc and a friend. Findings
  are written to `docs/` and pushed between tasks so either side can pull them. Other mods' source
  stays local in `sources/` and is never committed.

## 2026-12-21: no dialogue box before a menu (#179)

Marc: "don't bring up the popups dialogue menu when you are talking to someone that is about to bring up a
menu like maddox." In the recordings Maddox's menu opens in the same tick as the line. So the box waits
0.3 s after a first line, a menu within 3 s of a line drops the dialogue instead of leaving it waiting
behind the menu, and that NPC's lines stay in chat until one of them brings no menu. No list of names, so
it covers every NPC (`NpcDialogue`).

## 2026-12-21: the setup tour (#691)

- Marc: presets for Vanilla, Lite and Overhaul paired from his feedback, a Customize that is appealing
  without being over the top, then a one-time self-guided tour that sets up the look like his UI
  reviews do. Built as [style-builder.md](style-builder.md), section 0.
- A menu's blocks and a tooltip's box are named outright (`modern`, `lite`, `vanilla`); the old "follow
  the look" value is gone, so the tour always shows one option picked.
- Scoreboards offered: Receipt (default), Cleaned Hypixel, Ledger, Place header, Tiles, Header receipt.
  Card designs: Badge (default), One line, Ring, Big number, Tiles, No panel. The earlier designs and
  the glass blur behind them are removed.

## 2026-12-21: the overhaul is settled, "Build everything" (#160)

From Marc's answers to round 16:

- **Sounds:** Typing is Deep and **off by default**, items are the Switch pair, buttons, tabs and sliders the
  Switch click, level up is Click, click, up, rare drop is Latch, huge drop is Two hits, rare mob is Ping and
  echo; the rest as in rounds 14 and 15. In the mod: `MenuSounds`, settings `appearance.sounds.*`.
- **Pause menu:** the Profile first card.
- **Pop-ups:** news is a card at the top right; lines that need a reaction this second stay near the
  crosshair as plain words (our choice, Marc can change it).

## 2026-12-21: round 16 of the visual overhaul (#160)

From Marc's answers to round 15 ([feedback-round16.md](design/overhaul/feedback-round16.md)):

- **Tab list:** Two halves (players left, everything else right), colour edges, 80 % panel.
- **Settings:** Branch; a feature with many options puts them in two columns.
- **Title screen:** build it, with the name Huge in block letters.
- **Dungeon card:** settled as in round 15 (Ring, tick timer on its own card).
- **Sounds:** Switch is Click and note, Open and close is Air and a note. Clicks go in more places:
  typing, picking up items, buttons and sliders. Rewards become quick. Round 16 settled the set;
  only the typing sound starts off, in every look (Marc, 2026-12-21).

## 2026-12-21: round 15 of the visual overhaul (#160)

From Marc's answers to round 14 ([feedback-round15.md](design/overhaul/feedback-round15.md)):

- **HUD cards:** Badge is the default (replaces One line, which stays offered).
- **Logo:** the island is only an icon (shortcut, taskbar, mod list). Everywhere else it is the words.
- **Title screen:** our blocky buttons, "Hypixel" first, the hub art, a bigger name.
- **Pause menu:** the name on the level card; More becomes a row of icons.
- **Settings rows:** Branch. **Boss bars:** name and value above, shortened words.
- **Pop-ups:** Icon card at the top right. **Dungeon card:** Ring; No panel backing 7 %.
- **Tab list:** colour edges on an 80 % panel; the layout is still open.
- **Sounds:** warm vibes (soft vibraphone) for Click, Done, Not possible, Notice, Coins, Rare mob and
  Timer done; the soft glass Warning. Switch, Open and Close, and the big moments are still open.

## 2026-12-21: round 14 of the visual overhaul (#160)

From Marc's answers to round 13 ([feedback-round14.md](design/overhaul/feedback-round14.md)):

- **HUD cards:** One line is the default (replaces Ring, which stays offered with Big number, Tiles, No
  panel and Badge). No panel gets a very light backing and no chip backdrops.
- **Scoreboard:** Header and tiles is dropped, next to Solid block.
- **Title screen:** the earlier mockup with the instant join Hypixel button is the direction (replaces
  "off by default until Marc approves it").
- **Dungeon card:** the moments stand; the F7 tick timer is a card of its own. Garden icon: Sunflower.
- **First setup:** no step for how many cards; only relevant cards show.
- **Kept as they are:** feature options, accent colour, potion effects, chat, HUD editor, chest buttons,
  health and mana bars, NPC dialogue, menu motion.
- **Sounds:** research first, his picks second ([rules](research/ui-sounds.md)).

## 2026-12-21: round 13 of the visual overhaul (#160)

From Marc's answers to round 12 ([feedback-round13.md](design/overhaul/feedback-round13.md)):

- **Scoreboard:** Receipt is the default in every look; every other design is offered except Solid
  block, and Cleaned Hypixel stays.
- **Tooltips:** his combo is the default (many diamond embers, more on rarer items); Burning frame,
  Aurora and Forge light are offered.
- **HUD cards:** Ring is the default in every look; One line, Big number, Tiles, No panel and Badge are
  offered. Icons follow Hypixel's own menus and pack art.
- **Sounds:** calm, quick and short; nothing loud like a gong or a bell. Every moment gets a sound.
- **Dungeon card:** only what is needed at that moment; score and secrets always, Blood once started.

## 2026-12-19: round 12 of the visual overhaul (#160)

From Marc's answers to round 11 ([feedback-round12.md](design/overhaul/feedback-round12.md)):

- **One card for things that never show together:** the dungeon card changes to Livid, a device, the
  puzzle or the score; each part keeps its own switch. Also Kuudra, area bosses and some Rift cards.
- **Icons:** a card never shows the same picture twice; a skill uses its item from Your Skills.
- **Sounds:** found, never made by us, and CC0 only, because the repository is public.
- **Scoreboard:** Cleaned Hypixel stays; people choose between a few designs, with one per look.
- **The first launch setup waits** until everything else is final.

## 2026-12-19: round 11 of the visual overhaul (#160)

Marc's picks from round 10 ([feedback-round11.md](design/overhaul/feedback-round11.md)):

- **Item tooltips:** icon block and price at the top right in all three looks; the best enchants first,
  the rest with Ctrl. Vanilla keeps the game's box, Lite a stepped colour band, Overhaul a smooth one.
- **HUD cards** are as wide as what they say; card opacity fades the border too.
- **HUD editor:** activities in a list at the side (tabs are a choice), few cards on by default.
- **Chest buttons:** the named row is gone; the side list has 8 buttons.
- **Chat:** never the name above the message, never a panel fading out to the right.
- **Scoreboard:** being redesigned from scratch; Frame stays until one is picked.

## 2026-12-19: round 10 of the visual overhaul (#160)

Marc and Lucas's picks from round 9 ([feedback-round10.md](design/overhaul/feedback-round10.md)):

- **Scoreboard:** Overhaul's own is **Frame**: a thin frame over the world, narrow and tall; new
  numbers rise into place. Glass stays a choice.
- **HUD cards:** an icon block by default, an icon chosen per card; plain and big number are choices.
- **Chest buttons:** tabs on the menu by default; side list (as tall as the menu) and named row are choices.
- **Settings:** raised rows with a two-part ON and OFF switch, purple and grey.
- **Chat:** our panel stays behind the text while playing (replaces round 9's "clear").
- **Pause menu:** the player's head with the name plate and level at the right of the buttons.
- **Tooltips** are being redesigned from scratch, per look, from a new set of mock-ups.

## 2026-12-19: round 9 of the visual overhaul (#160)

Marc's answers to walkthrough 8 ([feedback-round9.md](design/overhaul/feedback-round9.md)):

- **Font:** Oxanium replaces Space Grotesk in the mod (OFL, baked by `tools/fonts/bake.py oxanium`).
- **Menu motion:** a short sideways slide, between the round 8 Snap and Slide demos.
- **SkyBlock level:** ten blocks by default; level bar, banner and filling number are options; the
  name plate backs the name in all four. Official colours follow from Marc and Lucas.
- **HUD editor:** the eye hides a widget but keeps its feature on; a closed lock shows it only
  while doing its task; double click opens its page; the percent can be typed.
- **Chat:** clear while playing, our panel when open (default), or always, or never; the open chat
  starts at the crosshair's height.

## 2026-12-14: lowest BIN prices come from our data repository

Marc chose this over each client scanning the auction list itself (about 60 pages every few
minutes per player) and over a community price API (a third-party dependency, SkyHanni's weak
spot). A scheduled workflow in SkyblockUltimate-Data reads Hypixel's public auction list every 15
minutes and publishes `lowest_bin.json` on the release `prices`. Details: docs/prices.md.


## 2026-12-14: UI style: clean, minimal, blue

Marc: everything players see (mod HUD and screens, client, launcher) is really clean, smooth,
minimal in wording, responsive, and blue themed. The blue `modern` theme is now the HUD default.
Details: docs/ui-toolkit.md, Themes.

## 2026-12-14: better, not equal

Marc: "our goal is to entirely own this market so we have to make everything not equal but better
than existing mods." Rule 11 in CLAUDE.md (and AGENTS.md): a feature is done when it beats the best
of SkyHanni, Skyblocker and SBO. The running audit of where we stand is docs/better-than.md.

## 2026-12-14: design system

Decided by the design thread while Marc was away (his brief: beat the other mods on looks; clean,
smooth, minimal wording, responsive, blue). Every widget is built from `api.ui.Ui` components
(card, header, rows, meter, chip) and colours carry meaning only through `Tone`; the modern theme
is a deep navy with one blue (#69ADFF), 85 % opaque cards with flat text, a hairline and a soft
shadow; widgets fade in, fade out and glide. The HUD editor's help text is replaced by a control
bar, a contextual line and a shortcuts card. Spec and numbers: docs/design-system.md. Marc's
look-and-feel calls with the chosen defaults: docs/decisions-for-marc.md, section 5.

## 2026-12-15: Decisions for Marc, answered

Marc's answers to [decisions-for-marc.md](decisions-for-marc.md) (each Decision line there has the
detail). What needs his own accounts, money or keys is in [guides/marc-steps.md](guides/marc-steps.md).

- **Microsoft app and Mojang review (1.1):** yes, now, from a new project Microsoft account (#80).
- **Performance pack (1.2):** the `light` preset is on by default if measuring shows at least a
  10 % FPS gain and name tags stay visible; otherwise off. Waits on the measurement (#123).
- **Discord name map (1.3):** both ids are in `USER_MAP` (tools/discord/wrangler.toml); Marc
  redeploys the Worker.
- **Quests data set (1.4):** added to SkyblockUltimate-Data when Lucas's first chain is done (#94
  after #92).
- **NPC and boss skins (1.5):** Marc believes they are public assets that can be found online;
  Lucas may also have them through Hypixel's creator Discord. Lucas answers where they come from
  and what we may use (#155) before #95 is built.
- **Domain (2.1):** skyblockultimate.com. Free on 2026-12-15, about $11 a year at Cloudflare
  Registrar (same price on renewal); Marc buys it (#81).
- **Ko-fi and GitHub Sponsors (2.2):** Marc holds both, set up at the first beta (#82).
- **Windows code signing (2.3):** Azure Artifact Signing with individual validation (#144).
- **Client platforms (2.4):** Windows first; macOS and Linux later.
- **Backend (3.1):** deployed (since 2026-12-14), invite-only testing now; no public use until the
  privacy notice and the items in #102.
- **Cloudflare terms and limits (3.2):** data processing addendum and rate limits before the beta (#102).
- **Codex (3.3):** sessions on Marc's PC hand mechanical work to Codex by default (CLAUDE.md rule 13).
- **Lucas's pull requests (3.4):** docs and data merge on green; code needs one approving review
  (CLAUDE.md rule 9, AGENTS.md).
- **Launcher content key (4.1):** its own Ed25519 key, separate from the data repo key; private half
  only as a CI secret plus a written backup that Marc and Lucas each keep.
- **Signed manifests (4.2):** published as release assets in SkyblockUltimate-Data. *Changed 2026-12-19 (launcher thread, so Marc can play from the launcher):* published on this public repository's release `content-<channel>` instead, next to the workflow and the key (docs/launcher.md §5).
- **Launcher self-update key (4.3):** created now, same handling as 4.1.
- **Module download tokens (4.4):** decided with the first closed module.
- **Look and feel (5.1 to 5.3):** Marc chose "Other"; the three calls move to
  [decisions-for-marc-2.md](decisions-for-marc-2.md) and the current defaults (`#69ADFF`, 85 %
  cards, motion on with a switch) stay until he answers.

## 2026-12-15: visual overhaul, one purple-blue look

Marc (2026-12-15): menus looked tacky; he wants a full visual overhaul of Minecraft's screens,
SkyBlock menus and our own UI in one purple-blue theme, futuristic, clean, minimal, "less is
more". The language is [docs/design/overhaul/design-language.md](design/overhaul/design-language.md)
(made by four competing drafts from Claude and Codex, five judges, and critiqued mocks). It
replaces the 2026-12-14 blue style and decisions-for-marc-2 items 5.1 to 5.3:

- **Accent:** indigo-violet `#7C74FF` for shapes, `#B7B4FF` for coloured text, a `#5B8CFF` to
  `#A66BFF` gradient only on long meters. Indigo surfaces `#0B0C1D` to `#2D325E`, no shadows.
- **HUD card opacity:** 80 to 100 %, default 92 %, plus a "Text only" mode.
- **Motion:** 80 / 120 / 160 ms, nothing moves or zooms, chest menus open instantly; reduce motion
  sets every duration to 0.
- Open points (section 16: blur or opaque scrim, Hypixel quick-join, pause "More" default) use the
  doc's recommended option until Marc answers from the in-game screenshots. Tracked in #160.

## 2026-12-16: round 5, font, HUD symbols and the scoreboard (#160)

Marc's walkthrough 3 answers (design/overhaul/feedback-round5.md), built:

- **Font:** Space Grotesk, option A (Medium body, soft indigo edge), is the UI font of every look
  that draws our smooth text; Inter is removed. Digits frozen tabular. See
  [font-candidates.md](design/overhaul/font-candidates.md), "Round 5".
- **Potion effects:** never displayed, in every look; `appearance.game_ui.potion_effects` (off)
  brings the game's icons and inventory boxes back.
- **HUD cards:** symbols instead of words where the icon is clear (pests, crops, coins, Bits,
  cookie); the Garden profit says `Profit/h`. Hovering a card in the open chat expands it with an
  accent outline and a chevron tab; a click on the Garden card cycles the price source (Bazaar
  insta-sell by default, sell order, NPC), client-side only.
- **Scoreboard:** Overhaul gets a header and symbol rows, Lite the lighter label and value card,
  Classic the game's scoreboard.

## 2026-12-24: secret locations are plain facts (Marc, #1369)

Where a secret is belongs to Hypixel's rooms, so the mod ships the plain locations: room, kind and position, in our own format.
No code and no recorded routes of other mods come with them. Rule 4 in CLAUDE.md stays as it is for everything else.
