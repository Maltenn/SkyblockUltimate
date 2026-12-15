# Round 4: health and mana bars from real MMOs and ARPGs

Research for Marc's round 4 brief (2026-12-15): "review some other games and MMO health and mana
bars for design inspo ... the goal is to basically turn this MMO in Minecraft into looking more
like an actual MMO, just with the option to change the visuals back." The working stat bars
(hunger row to mana, hearts to a numbered health bar, armour row to defence) are being built in
parallel (design-language.md 9.10); this page is the design direction for where they go next.
Mock: [design/overhaul/mocks/r4-bars.html](../../design/overhaul/mocks/r4-bars.html)
([PNG](../../design/overhaul/mocks/r4-bars.png)). The look switch Marc asked for is
[docs/themes.md](../../themes.md).

Rule from design-language.md: games are read for how they communicate, not copied for looks. No
asset, texture or exact layout below is reproduced; each "what we take" is an idea we redraw in
our own tokens.

---

## 1. Findings per game

### World of Warcraft (default UI, and the frames players replace it with)

- **Shape and place.** A player frame top left: portrait, then a horizontal health bar over a
  thinner power bar (mana, rage, energy), name and level above. Since Dragonflight's Edit Mode the
  frame can be moved and resized; the most popular replacements (ElvUI, Shadowed Unit Frames,
  oUF layouts) move it **next to the character, low and centred**, above the action bars, because
  players found they watched the corner too little in combat.
- **Absorbs and prediction.** The default UI lays **incoming heals** and **damage absorbs** over
  the health bar as separate layers, and an absorb that exceeds the missing health shows as a thin
  glow line on the bar's right edge ("overshield"). **Heal absorbs** (health that must be healed
  back before it counts) are a red overlay that eats in from the fill's end, the opposite way.
  Shadowed Unit Frames draws all three from Blizzard's prediction data; ElvUI plug-ins add
  absorb bars that work in parallel with heal prediction.
- **Numbers.** Off by default on the player frame in older versions; replacement frames almost
  always show `current / max` or a short value (`24.1k`) on the bar, percentage optional.
- **What players praise in redesigns:** frames near the centre, thin power bar under a thicker
  health bar, flat dark fills with one colour per resource, absorbs visible at a glance.

Sources: [SUF absorb and prediction layers](https://www.wowace.com/projects/shadowed-unit-frames?page=40),
[ElvUI absorb plug-in](https://github.com/Zidras/ElvUI_ProjectZidras),
[default overshield glow line](https://www.curseforge.com/wow/addons/miniovershields/files/8004260),
[heal absorbs as a red overlay](https://www.wowace.com/projects/shadowed-unit-frames/issues/1585),
[incoming heals and absorbs share one option](https://www.wowinterface.com/forums/archive/index.php/t-52981.html).

### Final Fantasy XIV

- **Parameter bar:** HP, then MP (or CP / GP for crafters and gatherers), with the **number
  printed under each bar** in a large, clean numeral, plus the level progress. Bars are long,
  thin and flat-ended, with a soft gloss.
- **HUD Layout** lets every element be moved, scaled and made transparent, and target info can be
  split into separate HP, status and cast bars. Players still ask for HP and MP to be separable
  and re-stackable, so a fixed pair is a known complaint.
- **Damage:** a lighter trailing segment drains after a hit. Low HP turns the number and bar
  colour warmer; the screen edge does not pulse by default.

Sources: [official HUD guide](https://na.finalfantasyxiv.com/uiguide/know/know-hud/hud-name.html),
[target info split](https://na.finalfantasyxiv.com/uiguide/battle/battle-target/ecast_setting.html),
[HUD layout blog](https://na.finalfantasyxiv.com/blog/002170.html),
[player request to separate HP and MP](https://forum.square-enix.com/ffxiv/threads/463257-Community-Proposed-QoL-updates-to-the-UI).

### Guild Wars 2 (the health orb)

- **One orb, centred,** splitting the skill bar: weapon skills on the left, heal and utilities
  on the right. There is no mana; the second resource (**endurance**, for dodging) is a thin
  yellow arc-bar sitting **on top of the orb**. Profession mechanics (F1 to F5) sit above.
- The orb is the most praised part: your health is always where your eyes already are (on the
  skill bar), and one round shape is unmistakable. Criticism is about later spec mechanics being
  bolted on above it without a shared design.

Sources: [GW2 wiki: UI](https://wiki.guildwars2.com/wiki/UI),
[endurance bar above the orb](https://wiki.guildwars2.com/wiki/Endurance),
[skill bar layout](https://wiki.guildwars2.com/wiki/Skill_bar).

### Diablo III and Diablo IV (the orbs)

- **Two globes at the ends of the skill bar:** red life left, class resource right, each a
  liquid that sloshes, with a glass highlight. Numbers on hover (or a setting).
- **Diablo IV** keeps the globes and adds a **ring around the life globe** for Fortify and a
  **barrier** overlay; players found the ring confusing ("what does the red ring mean"), a
  lesson that an extra state drawn as a second ring around a round shape is hard to read. A
  graphic designer's feedback thread found the ornament behind the globes "forced" and asked for
  quieter empty globes. Diablo IV also offers a **centred or left-corner** layout.
- **Low life:** the globe darkens, the screen edge goes red, a heartbeat plays.

Sources: [D4 HUD layout options](https://destructoid.com/?p=386375),
[players confused by Fortify ring](https://www.gamepressure.com/newsroom/key-diablo-4-indicator-is-confusing-player-by-beinbg-too-complica/z45ae9),
[designer feedback on the globes](https://us.forums.blizzard.com/en/d3/t/diablo-iv-ui-ux-feedback-from-a-graphic-designer/9549),
[a D4-style orb as a shader](https://80.lv/articles/diablo-style-health-orb-shader-made-with-unreal-engine-5/).

### Lost Ark

- Isometric ARPG-MMO in the Diablo line: **HP and MP orbs** at the bottom either side of the
  skill bar, plus identity gauges above it. HUD scale 80 to 110 %. Its most common criticism is
  clutter: even with chat minimised, too much blocks the view.

Sources: [HUD size](https://www.sportskeeda.com/esports/how-change-hud-size-lost-ark),
[clutter complaint](https://www.pcgamer.com/lost-ark-guide-tips-and-tricks/).

### Path of Exile 2

- **Life globe left, mana globe right.** Energy shield is a blue band layered around or beside
  the life globe; with Chaos Inoculation the life globe becomes the ES globe. Numbers on hover or
  always on (setting). Reserved mana shows as a darker, unusable part of the globe, with a setting
  to show the globes "full regardless of reservation".
- Lesson: an **overlay on the same shape** (ES over life) reads better than a separate meter,
  and **reservation** is the same idea as SkyBlock's mana cost preview.

Sources: [UI guide](https://mobalytics.gg/poe-2/guides/user-interface),
[ES beside the life orb](https://sportskeeda.com/mmo/path-exile-2-poe2-beginner-guide-simplified),
[ES guide](https://mobalytics.gg/poe-2/guides/energy-shield).

### Elden Ring and Dark Souls (thin bars)

- **Three thin bars top left:** HP (red), FP (blue), stamina (green), each **as long as the stat
  is high**, so the bar itself shows growth. No numbers on screen. Minimal HUD is praised for
  letting the world lead (Kotaku, UX Collective); criticism is about vague status icons, not the
  bars.
- **Trailing damage:** a pale yellow segment shows the chunk just lost, then drains after a
  short pause. This is the clearest "you just took that much" signal in the genre.
- Lesson: the bar is a gauge, not a label. And a bar that **grows with the stat** feels like
  progression, which SkyBlock is about.

Sources: [Kotaku on Elden Ring's UI](https://kotaku.com/elden-ring-ui-ux-user-experience-interface-fromsoftware-1848637410),
[UX Collective](https://uxdesign.cc/the-ux-and-ui-of-elden-ring-42036ad0e24c),
[Dark Souls UI thoughts](https://wurb.com/stack/?p=6774),
[icon criticism](https://gamingbible.com/news/elden-ring-players-all-share-the-same-single-complaint-about-the-game-20220309).

### Destiny 2

- The player's own health is a **thin segmented bar** that appears only while damaged, top
  centre, then fades; the super and ability charges sit bottom left. Boss bars are split into
  **thirds** so damage phases are readable, and Bungie removed the enemy level from bars so the
  bar answers one question. Clean, futuristic, mostly white with one accent: the closest match
  to our design language.
- Lesson: **show-on-damage** (our "When active") works for health in a game where you are full
  most of the time. **Segments** help judge chunks.

Sources: [UX changes from Destiny 1 to 2](https://gamedeveloper.com/design/ux-enhancements-from-destiny-1-to-destiny-2),
[Final Shape HUD overhaul](https://dotesports.com/?p=1195862).

### Genshin Impact

- **Health bar under the active character, bottom centre,** with the number in it; stamina is a
  small **wheel next to the character** that appears only while sprinting or climbing; party
  portraits right. Praised for staying out of the way while exploring.
- Lesson: a resource that matters only sometimes (stamina, for us Rift time or overflow mana)
  appears only then, close to where the player looks.

Sources: [mobile UI review](https://pixune.com/blog/best-examples-mobile-game-ui-design/),
[minimal UI essay](https://www.gfinityesports.com/article/the-less-things-you-see-in-a-video-games-ui-the-better).

### Black Desert

- HP and the class resource as **bars with numbers to the right of a diamond** (the Black Spirit
  rage gauge below). A **Custom HP bar** option detaches HP into a movable bar near the
  character. Lesson: even a corner-frame MMO gives players a near-centre option.

Sources: [official wiki: HUD](https://www.naeu.playblackdesert.com/en-US/Wiki?wikiNo=9),
[Custom HP bar](https://www.blackdesertfoundry.com/ui-and-controls-guide/).

### General writeups

- **Trailing (ghost) bar:** a second bar in a different colour lags behind, so a big hit keeps
  draining and *feels* heavy; players look at the bar right after a hit, so the feel matters more
  than frame-by-frame accuracy. Virtua Fighter uses two shades: last hit and whole combo. Common
  implementation: hold for a short delay, reset the delay on each new hit, then ease down.
  ([Damage presentation](https://derek-daniels.squarespace.com/blog/2013/3/1/damage-presentation),
  [delayed bar how-to](https://dennolouis.github.io/mycode/CustomizableDelayedHealthBar.html),
  [delay reset on new damage](https://devforum.roblox.com/t/healthbar-damage-effect/1240580))
- **Low health warnings:** never colour alone. Pair it with a second channel (sound, a symbol,
  motion), keep any flashing under 3 per second, avoid saturated red flashing, and honour reduce
  motion. A permanent red screen is widely disliked; a short reminder works better.
  ([Microsoft: multiple channels](https://learn.microsoft.com/en-us/training/modules/games-and-platforms1/02-key-information),
  [Xbox guideline 118, photosensitivity](https://learn.microsoft.com/en-ie/gaming/accessibility/xbox-accessibility-guidelines/118),
  [player discussion](https://tildes.net/~games/wee/enough_with_the_red_screen_of_almost_death))

---

## 2. Patterns across them

| Question | What the praised games do | Verdict for us |
| --- | --- | --- |
| Bar or orb | Orbs in ARPGs with a fixed bottom skill bar (Diablo, PoE, Lost Ark, GW2); bars everywhere else | Both can work around the hotbar. Orbs are the strongest "this is an MMO" signal but cost width and read worse in small sizes; bars carry numbers better |
| Where | Near the action bar wins (GW2, Genshin, WoW addon layouts, BDO custom bar). Corner frames (FF XIV, Souls) are for games with a calm centre | Above the hotbar, where vanilla's bars already are: no new eye travel, no layout fight with other mods |
| Chip / ghost | Everyone except Diablo's liquid globes: a light segment that holds ~0.4 s then drains | Yes, on health; on mana only for big spends |
| Heal and regen | Incoming heal as a pale forward segment (WoW); regen usually not drawn | A soft forward shimmer on the fill end while health rises, no separate layer |
| Low health | Colour shift plus pulse, often plus sound and screen edge | Bar pulse plus the number turning `danger`, plus a heartbeat sound (setting), at most 1 pulse per second. No full-screen red by default |
| Overshield / absorb | Overlay on the same bar; overflow as a glow line or a band past the end (WoW, PoE ES) | Absorption as a gold band past the end of the fill, on the same bar |
| Numbers | On the bar or under it (FF XIV, Genshin, addons); hidden in Souls and Diablo | On the bar, `current/max`, tabular, compact above 10k. Setting: Number / Percent / None |
| Segment ticks | Destiny boss thirds, WoW combo points, fighting-game bars | Faint ticks only where they mean something (every 25 %), never a tick per heart |
| Readable without crowding | Thin bars, one colour per resource, numbers inside, hide when full (Destiny, Genshin) | Health and mana always visible (SkyBlock combat is everywhere), defence as a quiet number, the rest only when active |

---

## 3. What we take, applied to SkyBlock

SkyBlock's stats differ from those games in two ways: **health numbers are huge** (from 100 to
over 10 000) and change by large chunks, and **the server sends them only as action bar text**
(read through `actionbar.health`, `actionbar.mana`, `actionbar.defense`). Every effect below runs
on those values; nothing reads or sends anything new.

### Health (most important)

- **A horizontal bar above the hotbar, left half**, where the hearts were. Fill `danger` lit from
  above; track `surface_sunken`. `current/max` inside, centred, Medium, tabular, compact from 10k
  (`12.4k/15.0k`).
- **Damage ghost:** on a drop, a light segment (`#FFE0E6`, 85 %) holds 400 ms then eases out over
  350 ms; each new hit resets the hold, so a combo reads as one chunk (the fighting-game rule).
- **Hit flash:** the fill brightens for 80 ms. No shake.
- **Heal:** the new fill end glows briefly (`success` tint 30 % at the leading edge, 300 ms). Regen
  ticks do not animate, only real heals (rise over 5 % of max).
- **Low health (under 30 %):** the fill breathes (opacity and glow, 1.2 s period, under the 3 per
  second flashing limit), the number turns `danger` bold, and a 1 gp `danger` glow sits under
  the bar. Optional heartbeat sound and a faint edge vignette (both settings, vignette off by
  default). Reduce motion holds a static glow instead.
- **Segment ticks** at 25, 50, 75 %, 1 gp, `surface_sunken` at 40 %: a quick read of how many
  more hits you can take.

### Absorption and health over maximum

- SkyBlock shows health above max (absorption, golden apples and some armour abilities) in gold.
  We draw it as a **gold band past the end of the full fill**, inside the same capsule (the bar
  rescales so `max + absorption` fits), with a 1 gp gold edge, and the number turns `warning`:
  `2.9k/2.4k`. Like WoW's overshield and PoE's energy shield, the extra is on the same shape.

### Mana

- **Right half above the hotbar**, mirroring health (the hunger row). Fill `info`. Same number.
- **Spend preview** (later, needs the item's mana cost): holding an ability item shows the cost
  as a darker segment at the fill end, like PoE's reserved mana. Not enough mana: the segment
  turns `danger`.
- **Overflow mana** (`ʬ`): a thin **violet line on top of the mana bar** (accent gradient), its
  length overflow / max, with `+120` in `accent_text` beside the number. Appears only when there
  is overflow.

### Defence

- Not a bar (it is not a pool). A **small shield badge with the number** between or beside the
  two bars, `success` shield, `text` number. Optional: effective health (`EHP 48.2k`) on hover of
  the HUD key. It changes rarely, so it never animates except a 160 ms tick when it changes.

### Rift time

- In the Rift the health bar's role is taken by **time left** (`ф`). The health bar becomes a
  **time bar** in `rarity_divine`-ish teal-green, number as `12:30`, draining live; the damage
  ghost shows time lost to hits. Under 1 minute it uses the low-health pulse. Outside the Rift it
  never shows.

### Other SkyBlock stats (only when active)

- Absorption, overflow mana and Rift time appear only when present, matching Genshin's
  show-when-needed stamina and Density first.
- Speed, strength, crit and so on stay off the HUD; they live in the stat menu and our tooltips.

### The four directions in the mock

1. **Sleek** (thin bars with chip damage): Souls and FF XIV thinness, Destiny's restraint.
2. **Orbs** (left and right of the hotbar): Diablo, PoE, GW2.
3. **Frame** (compact player frame): WoW and BDO player frame, moved next to the hotbar.
4. **Segmented** (futuristic, Destiny-style cells): 20 cells per bar, chamfered ends.

## 4. Art direction passes on the mock

Each pass: render with Playwright (Edge), read the PNG as a harsh art director, fix.

1. **First render (3 × 4 grid):** the hotbar plus orbs was wider than a cell, so the orbs and the
   segmented readouts were clipped; the level number collided with the bars; the number over the
   white ghost could not be read; the hit flash frame washed the whole fill out. Fixed by a 2 × 2
   layout with the states stacked, the level as a pill on the XP line, defence between the bars,
   a warm ghost (`#FFF6E8`, not pink-white) and a pale blue ghost on mana.
2. **Second render:** the in-bar numbers were 11 px, 5.5 gp at GUI scale 2, well under the 8 gp
   floor, so the mock flattered density. Bars went to 9 gp (18 px, as the built bar) with ~7.5 gp
   numbers; the Frame's mana number moved out of its 4 gp bar; Sleek's bars stopped touching the
   defence badge; orbs got a deeper liquid with an inner shade; a hard four-way outline made the
   digits look embossed, so it became a soft drop plus halo.
3. **Final check:** everything sits inside 90 px above the hotbar's bottom (45 gp); the overflow
   tag no longer overlaps the mana readout.

What the passes taught:
- **Sleek** holds up on all three backdrops, including snow; its numbers are the easiest to read
  and it adds nothing the eye has to learn.
- **Orbs** are the most "MMO" at a glance, but they add 84 px of width on each side, the empty
  orb dominates the low state, and the number is harder to read on a sloshing round fill. Good as
  an option, not as the default.
- **Frame** adds a card that is always on screen, against Density first, and the mana value has
  no room inside a thin bar.
- **Segmented** looks the most futuristic but its numbers must live outside the bar, which pushes
  them to the screen edge, and on snow the empty cells read as noise.

## 5. Recommendation

**Sleek** as the Overhaul default: it keeps Minecraft's footprint (the bars sit exactly where
vanilla's rows were), carries numbers best at GUI scale 2, and its ghost and breathing read
clearly on every backdrop. Offer **Orbs** later as a "Bar style" choice for players who want the
strongest ARPG look. Take two ideas from Segmented into Sleek as options (quarter ticks, and the
chamfered ends) instead of shipping it as a style. Drop Frame.

What the built bar (design-language.md 9.10) still needs to match the mock: the ghost hold reset
on each new hit (fighting-game rule), the defence badge between the bars instead of the armour
row, overflow mana as a line above the mana bar, absorption as a gold band past the end of the
same bar, and the Rift time bar. Those are follow-ups for after the parallel build lands, not
edits to it.

In the **Lite** look the vanilla hearts and hunger row stay; in **Classic** nothing changes
([docs/themes.md](../../themes.md)).
