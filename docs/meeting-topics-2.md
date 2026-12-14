# Meeting topics 2

For Marc and Lucas together. New since the first call; nothing already decided. Written 2026-12-14 while Marc was away; every item has a recommended option so work can go ahead on it until you answer. Page with tick boxes and Copy answers: https://claude.ai/artifact/JfTY9NRR5qpPqSz3ancED1

Answers go into [decisions.md](decisions.md). Urgency: **Blocks work now**, **Before beta**, **Can wait**.

**Lucas, start here:** answer this list with Marc, then run `node tools/todo.mjs` for your items (first #92, the quest chains, then #48, the guided recording). Setup: [guides/lucas-setup.md](guides/lucas-setup.md).

## Progression

### 1.1 Progress before install

*Blocks work now* · #93, docs/progression/provable-quests.md

**How do veterans get credit for what they did before installing?** The proof list sorts every quest into provable now, provable from install on, or not provable.

- [ ] **Sync menus + credit by implication + redo cheap ones** (recommended): Veterans land near their real level after one menu sync. Self-report only for manual quests, never for cosmetics.
- [ ] **Count only from install**: Simple and strict; veterans start at level 1.
- [ ] **Self-report anything**: Fast for players; nothing self-reported can earn cosmetics (6.2).
- [ ] Other: ______

Why: Honest, cheap, and it keeps cosmetics proof-only.

**Decision:** ______

### 1.2 Achievement XP

*Blocks work now* · #92

**Do achievements give XP like quests?** Quests give flat XP (about 10 per level). Achievements were not covered.

- [ ] **Same XP as a quest** (recommended): One rule to explain; fits flat XP.
- [ ] **Half a quest**: Quests stay the main path.
- [ ] **No XP, titles and badges only**: Achievements become pure bragging rights.
- [ ] Other: ______

Why: Flat and simple, like the quest rule.

**Decision:** ______

### 1.3 Implied quests and cosmetics

*Blocks work now* · #93

**Does a quest credited by implication count toward cosmetics?** Clearing Floor 1 proves you talked to Mort. It is confirmed by later progress, not reported.

- [ ] **Yes, it is proven** (recommended): Consistent with 6.2; veterans unlock fairly.
- [ ] **XP only, no cosmetic credit**: Stricter; veterans grind cosmetics again.
- [ ] Other: ______

Why: Later progress is real proof.

**Decision:** ______

### 1.4 Co-op progress

*Before beta* · provable-quests.md

**Do quests on shared co-op stats (collections) complete from the co-op total?** The game shows the co-op total; per-member shares are not reliably visible.

- [ ] **Yes, say so in the quest text** (recommended): Works with what the game shows.
- [ ] **Skip shared stats for quests**: Cleaner, but loses many early quests.
- [ ] Other: ______

Why: Only option the game data supports well.

**Decision:** ______

### 1.5 Leaderboard metric

*Before beta* · #52

**Progress is per profile. What does a leaderboard rank?** Leaderboards count only confirmable progress.

- [ ] **Each player's best profile** (recommended): One entry per player; fair across game modes.
- [ ] **Every profile separately**: Ironman and stranded can compete on their own boards.
- [ ] **Sum of all profiles**: Rewards alts; easy to inflate.
- [ ] Other: ______

Why: Simple; add per-mode boards later.

**Decision:** ______

### 1.6 Reward-track seasons

*Can wait* · #53

**Do reward tracks reset in seasons from launch?** Seasons bring players back but need new items each time.

- [ ] **No seasons at launch** (recommended): Build the content library first.
- [ ] **First season at launch**: Return reason from day one; art pressure.
- [ ] Other: ______

Why: Art source is still open.

**Decision:** ______

## Paid client and Ultimate+

### 2.1 Which big features are paid

*Blocks work now* · decision 5.2, #89

**You decided the really large client features may be paid. Which ones?** Blocks the module boundary in the launcher. Nothing paid may give a SkyBlock advantage.

- [ ] **Ultimate+: full ghost-guide library, cloud sync, premium track, extra cosmetic slots** (recommended): Progression, party finder and leaderboards stay free, so the community and Lucas's audience can all join.
- [ ] **Full progression system paid**: Strongest pull, but it is our identity; fewer players means emptier boards.
- [ ] **Party finder paid**: Kills the network effect it needs.
- [ ] Other: ______

Why: Free features that need crowds stay free; paid ones are extras, not advantages.

**Decision:** ______

### 2.2 Ultimate+ price

*Before beta* · decision 5.1

**What price range for the subscription?** Check current competitor prices before launch.

- [ ] **Around $3 a month**: Easy yes for younger players.
- [ ] **Around $5 a month, cheaper yearly** (recommended): More income per supporter; yearly locks in fans.
- [ ] **Decide at beta with real numbers**: No guess now.
- [ ] Other: ______

Why: Income from the start (5.1); yearly plan rewards loyal players.

**Decision:** ______

### 2.3 Subscription name

*Can wait* · decision 3.4

**Keep Ultimate+ or rename?** It is a placeholder (3.4).

- [ ] **Keep Ultimate+** (recommended): Short and clear.
- [ ] **Pick a new name at beta**: Room for a better brand.
- [ ] Other: ______

Why: Short, clear, matches the client name.

**Decision:** ______

### 2.4 Supporter badge default

*Before beta* · #83

**Is the badge shown by default?** The badge is visible in the mod (5.6). Has its own off switch.

- [ ] **Shown, supporters can hide theirs** (recommended): Visible by default is what supporters pay for.
- [ ] **Hidden until the supporter turns it on**: Quieter; fewer people see it.
- [ ] Other: ______

Why: Visibility is the point.

**Decision:** ______

## Ghost guide and guides

### 3.1 Mascot direction

*Before beta* · #79

**What is the guide mascot?** Slightly translucent, our own character (2.7).

- [ ] **Small floating spirit** (recommended): Reads well translucent, easy to animate, no skin issues.
- [ ] **Humanoid guide**: Most like a person showing the way.
- [ ] **SkyBlock-flavoured animal**: Cute and brandable; harder to show exact paths.
- [ ] Other: ______

Why: Clear silhouette, cheap to make, works in every light.

**Decision:** ______

### 3.2 First ghost routes

*Before beta* · #69

**Which routes ship first?** Routes are recorded with the mod and shipped as data.

- [ ] **Hub fairy souls** (recommended): Everyone needs them; great demo.
- [ ] **Parkours**: Flashy; fewer players care.
- [ ] **Hard-to-find NPCs**: Useful but small.
- [ ] Other: ______

Why: Biggest audience, best first impression.

**Decision:** ______

### 3.3 First five guides

*Can wait* · #54

**Which guides first?** Lucas and the assistants write them (2.8).

- [ ] **Fairy souls, first days, skills and collections, Garden unlock, first Dungeon** (recommended): Covers the new-player path.
- [ ] **Money making first**: Most searched, but changes with every update.
- [ ] Other: ______

Why: Matches the quest chain Lucas writes first.

**Decision:** ______

## Beta and community

### 4.1 Ready for closed beta when

*Before beta* · #60, #103, #116, #99

**What must work before the first testers get it?** Nothing is verified on the live server yet.

- [ ] **In-game checks, settings screen, backend sign-in** (recommended): #60, #103, #116, #99. First impression is polished.
- [ ] **Ship now, fix with testers**: Faster feedback, rougher start.
- [ ] Other: ______

Why: Testers judge the settings screen first.

**Decision:** ______

### 4.2 Player Discord

*Before beta* · 4.5

**Where do players and testers gather?** Our dev server is private and full of tooling channels.

- [ ] **New public server at beta** (recommended): Clean, ours, separate from dev.
- [ ] **Lucas's existing server**: Audience already there; mixed with his channel.
- [ ] **Our dev server**: No setup; messy.
- [ ] Other: ______

Why: Keeps the dev server private.

**Decision:** ______

### 4.3 Who handles reports

*Before beta* · decision 1.1, 6.5

**Who moderates party notes, names and reports?** Marc is the privacy contact (6.5).

- [ ] **Lucas community, Marc privacy and legal** (recommended): Plays to each owner's area.
- [ ] **Marc everything**: One inbox, more load.
- [ ] Other: ______

Why: Matches one owner per area.

**Decision:** ______

### 4.4 Crash reports

*Before beta* · new

**Do we collect crash or usage data?** Nothing is collected now.

- [ ] **Opt-in crash reports only** (recommended): Fix real crashes; no tracking.
- [ ] **Nothing**: Purest; blind to crashes.
- [ ] **Anonymous usage stats, opt-out**: Most insight; looks like tracking.
- [ ] Other: ______

Why: Trust first.

**Decision:** ______

## Cosmetics

### 5.1 First cosmetics

*Can wait* · #53, decision 2.6

**Where does the first small set come from?** Deferred at the first call (2.6). Cosmetic art is all rights reserved.

- [ ] **Make a starter set ourselves, commission later** (recommended): No cost now; grow with income.
- [ ] **Commission now**: Polished from day one.
- [ ] **Community creators**: Grows the scene; needs review.
- [ ] Other: ______

Why: Income first, then art budget.

**Decision:** ______
