# Round 2: animated gradients, done tastefully

Research for the UI overhaul, round 2. Marc's feedback on round 1: more shading and texture, and
"maybe even slight gradient animation to the colors". The indigo-violet palette stays. Visual
references here are only praised games and premium apps, never Minecraft mods or clients.

This changes one rule of [design-language.md](../../design/overhaul/design-language.md) section 7
("no pulse, no glow, no shimmer, nothing loops"). The rest of section 7 (durations, easing, no value
tweens, instant chest menus) stays. The proposal below lets a small number of accent elements move
slowly, and keeps everything that carries information still.

## 1. What the praised references do

| Reference | What moves | What stays still | Lesson for us |
| --- | --- | --- | --- |
| **Apple Intelligence / Siri edge glow** (iOS 18.1+) ([9to5Mac](https://9to5mac.com/2024/11/03/new-apple-intelligence-siri-looks-different-works-the-same/), [SlashGear](https://www.slashgear.com/1865686/iphone-glowing-around-edges-reason/)) | A soft multi-colour light running round the screen edge while Siri is active | All content inside; you keep scrolling and typing | Animated colour lives on an **edge**, not on content, and only while a state is active. A rebuild guide describes it as layered strokes of a rotating angular gradient, blurred until it reads as light, all driven by one clock ([VP0 tutorial](https://vp0.com/blogs/apple-intelligence-siri-overlay-clone-swiftui), third-party reconstruction) |
| **Stripe homepage gradient** ([bram.us](https://www.bram.us/2021/10/13/how-to-create-the-stripe-website-gradient-effect)) | A large, very slow, noise-driven mesh gradient in the hero area | Every word and button over it | A slow drifting gradient is a **background** device; text sits on a calm area. Caveat from practitioners: the WebGL version "sucks up a ton of battery" ([GreenSock forum](https://greensock.com/forums/topic/24837-animating-gradients/)), so cheap geometry beats a full-screen shader |
| **Persona 3 Reload menus** ([Automaton](https://automaton-media.com/en/news/20240207-26873/), [GamesRadar](https://gamesradar.com/persona-3-reloads-ui-goes-hard-and-one-indie-dev-reckons-theyve-figured-out-why)) | Flowing water and bubbles in a single blue theme behind the menu | Menu items and their labels | Motion comes from **one theme idea** (water) in **one hue family**. Ours: a slow indigo-to-violet drift, one idea used everywhere |
| **Destiny 2 menus** ([GamesRadar](https://gamesradar.com/destiny-2-menu), [GDC talk by David Candland](https://gdcvault.com/play/1023107/Tenacious-Design-and-The-Interface)) | "Subtly animated" portraits behind the class trees | The inventory grid, stats, numbers | Animation behind, data in front. A former D2 UI artist notes static or "slightly animated bitmaps" are often the best way to keep the look within constraints ([LinkedIn](https://uk.linkedin.com/in/seandxyz)) |
| **Hearthstone golden cards** ([Blizzard dev blog](https://playhearthstone.com/en-sg/news/18053404), [wiki](https://hearthstone.wiki.gg/wiki/Golden_card)) | A shimmer in the frame and a living illustration, as a cosmetic tier | Card text, cost, attack and health | The team cut effects that **could be mistaken for a gameplay state** (smoke vs. Stealth). For us: no animation that could be read as an alert, a cooldown or a danger state |
| **Apple Liquid Glass** (iOS 26) ([TidBITS](https://tidbits.com/2025/10/09/how-to-turn-liquid-glass-into-a-solid-interface/), [9to5Mac on 26.4](https://9to5mac.com/2026/03/23/ios-26-4-offers-two-liquid-glass-customization-updates/)) | Specular glints on control rims that shift with device motion | Content | Even Apple had to add stronger opt-outs after launch (26.1 and 26.4). Ship the off switch on day one |
| **Apple Music full-screen lyrics** ([9to5Mac](https://9to5mac.com/2023/10/11/apple-music-mac-fullscreen-lyrics/)) | A slow colour field derived from the album colours | The lyric lines (they move only to follow the song) | The colour field is low-contrast and blurred, so text over it stays readable |
| **Skeleton shimmer in design systems** ([eBay Playbook](https://playbook.ebay.com/design-system/components/loading-skeleton/?tab=motion), [SAP Fiori](https://www.sap.com/design-system/fiori-design-ios/v24-12/components/progress-indicators/skeleton-loading/usage), [Hungarian gov DS](https://services.gov.hu/design-system-dev/webcomponents/skeleton)) | A soft band sweeping left to right; 1.5 s ease-in-out is a common default, SAP uses a band at only 8 % opacity | Everything else | Shimmer means "working / progressing". Slow, steady sweeps feel shorter than fast ones ([uxdesign.cc](https://uxdesign.cc/what-you-should-know-about-skeleton-screens-a820c45a571a)). Keep the band faint and all shimmers moving the same way |

Common thread: **colour moves, shapes do not; edges and backgrounds move, content does not; one
clock, one hue family, one idea.**

## 2. Accessibility and motion sensitivity

- Animation of non-moving properties (opacity, colour, blur) is the safest kind; large-area
  motion, parallax and multi-speed layers are the main vestibular triggers
  ([A List Apart, Val Head](https://alistapart.com/article/designing-safer-web-animation-for-motion-sensitivity/)).
  So our loops animate **colour and gradient phase**, never position, scale or rotation of panels.
- WCAG 2.2.2 (Pause, Stop, Hide) covers content that moves on its own for more than 5 s; a
  setting that stops it is an accepted way to meet it. WCAG 2.3.3 covers motion triggered by
  interaction; the reduce-motion preference is the sufficient technique
  ([W3C Understanding 2.3.3](https://w3.org/WAI/WCAG21/Understanding/animation-from-interactions),
  [C39](https://www.w3.org/WAI/WCAG22/Techniques/css/C39.html)).
- C39's pattern fits us: **the static design is the base**, motion is added only when reduce
  motion is off. Under reduce motion a sweep should become nothing (or a static fill), not a faster
  sweep ([MDN](https://developer.mozilla.org/en-US/docs/Web/CSS/Media_Queries/Using_media_queries_for_accessibility)).
- Apple's guidance in the same spirit: under Reduce Motion keep the state change, replace movement
  with a short cross-fade ([HIG Motion](https://developer.apple.com/design/human-interface-guidelines/motion)).

## 3. Where it belongs, with numbers

All loops read one global phase from `AnimationClock` so every accent on screen drifts in step
(no beat patterns between elements). Loops use a sine (or cosine) of the phase, which is eased by
nature and has no seam; never a linear sawtooth on colour (it snaps at the wrap).

| Element | Effect | Period / duration | Amplitude | Easing |
| --- | --- | --- | --- | --- |
| **Accent gradient fills** (HUD meters, XP bar, boss bar; section 2.3 places only) | The `#5B8CFF` → `#A66BFF` midpoint drifts left and right | 10 s loop | Midpoint moves ±15 % of the run; end colours stay fixed so the bar never reads as a different colour | sine |
| **Selected tab underline / selected row marker** | Same drift as above, phase-shared | 10 s loop | ±15 % | sine. The move to a new tab keeps `duration` 120 ms ease-out |
| **Progress meters in menus** (mod level XP, quest progress, collection %) | Shimmer band: white at 12 % alpha, soft edges, band width 25 % of the bar (min 8 gp) | 1.6 s sweep ease-in-out, then 3.4 s rest (5 s cycle) | Alpha 12 %, never above 18 % | ease-in-out |
| **HUD meters** | No looping shimmer. One sweep, once, when the value goes up (skill XP gain, pest timer reset) | 600 ms, once | 12 % | ease-out |
| **Hover glow** (buttons, cards, rows) | Soft accent rim fades in; no size change, no position change | In 120 ms ease-out, out 200 ms ease-in | Rim: accent at 0 → 24 % alpha, 2 gp falloff outside the shape | section 7 curves |
| **Animated border, one hero element per screen** (title screen primary button, level-up card, "new" release notice) | Gradient border whose colour stops rotate around the shape | 8 s per turn | Border alpha 40-60 %, 1 gp wide | linear phase (a turn has no seam) |
| **Title screen / our full-screen backdrops** | 2-3 large, very soft indigo and violet glows drifting on slow Lissajous paths, plus a faint grain for texture | 24-30 s per path | Centre moves ≤ 8 % of the screen width; glow alpha ≤ 20 %; grain ≤ 2 % luminance | sine |

Texture (Marc's "more shading and texture") pairs with this: a fixed 1-2 % noise/dither layer on
large gradients removes 8-bit banding (see [motion-effects.md](motion-effects.md), "Gradients"),
and a static top-lit vertical gradient on panels gives shading without any motion.

## 4. Where it must never go

- **Text and numbers.** No animated colour on glyphs, labels, values or titles. Titles stay
  `accent_text`, static.
- **Dense data:** tables, lists, stat sheets, tooltips and lore, chat, the settings list body.
- **SkyBlock item slots and chest menus.** Rarity and item colours carry meaning; chest menus stay
  instant (section 7).
- **Anything that signals state**: warnings, danger tone, cooldowns, timers about to expire,
  alerts. Hearthstone's lesson: decoration must not look like a game state. A shimmer on an alert
  card would read as "urgent".
- **HUD during combat.** In dungeons, slayer bosses, Kuudra and any context the HUD marks as
  combat, all HUD loops freeze at phase 0 and one-shot sweeps are skipped. HUD loops also freeze
  while a HUD alert is showing.
- **Large moving shapes.** No panel slides, zooms, parallax or rotation as ambience.
- **More than one loop competing.** At most one looping accent element plus the backdrop on a
  screen; on the HUD at most the gradient drift of the meters, which all share one phase.

## 5. Reduce motion and the setting

- `appearance.style.reduce_motion` (exists in `platform/ui/Appearance`) **freezes every loop at
  phase 0**, which is exactly the round 1 static design, and removes shimmer and one-shot sweeps.
  Hover glow becomes an instant colour change. The backdrop glows stop where phase 0 puts them.
- Add a separate toggle **"Ambient motion"** (on by default) for players who want transitions but
  no loops. Reduce motion implies it is off. This is the WCAG 2.2.2 control.
- Pause loops when the window is unfocused or the game is minimised, and when the frame rate drops
  under about 30 fps (nobody misses a drift, everybody misses frames).

## 6. Performance: no per-frame relayout

- Layout and draw lists stay cached (design-language section 11: whole UI under 0.3 ms). An
  animated element records a **colour op with a phase input**, not baked colours. At submit time
  the painter evaluates the colours from the clock; layout, text and geometry are not rebuilt.
- Colour drift can be evaluated at client tick rate (20 Hz): a 10 s loop over ±15 % changes each
  8-bit channel by well under one step per frame, so 20 Hz is indistinguishable from 144 Hz and
  costs a few vertex colours per tick. Shimmer bands and hover fades move position or alpha
  visibly, so they use the render-frame time (`AnimationClock.now()`).
- Geometry needed is cheap and shader-free: horizontal gradients and drifting midpoints are two
  quads with per-vertex colours (the horizontal gradient primitive already planned in section 11).
  The rotating border is four edge strips whose corner colours rotate with the phase (a turning
  gradient approximated by per-vertex interpolation), no conic shader. The title backdrop glows
  are a few large soft quads or one small pre-baked radial texture tinted and moved, not a
  full-screen noise shader (Stripe's battery cost).
- Skip all animated work when the element's alpha is 0 or it is off screen; stop the clock-driven
  repaint entirely when no loop is visible.

## Recommendations

1. Replace design-language section 7's "nothing loops" with: **colour may loop on accent elements
   only; text, data, item slots and state signals never animate**, and nothing ever moves shape,
   position or scale as ambience.
2. One global 10 s sine phase drives every accent drift (meter gradients, selected tab underline,
   selected marker); midpoint moves ±15 %, end colours `#5B8CFF` / `#A66BFF` stay fixed.
3. Menu progress meters get a faint shimmer: white 12 % band, 25 % of the bar wide, 1.6 s
   ease-in-out sweep left to right, then 3.4 s rest. HUD meters only sweep once (600 ms) when a
   value rises, never on a loop.
4. Hover glow: accent rim 0 → 24 % alpha, 2 gp falloff, in 120 ms ease-out, out 200 ms; no size or
   position change.
5. At most one animated border per screen (hero element only): 1 gp, 40-60 % alpha, colour stops
   rotating once per 8 s, built from per-vertex corner colours, no shader.
6. Title screen and our full-screen backdrops: 2-3 soft indigo/violet glows drifting on 24-30 s
   paths (≤ 8 % of screen width, ≤ 20 % alpha) plus a fixed 1-2 % grain for texture and to kill
   banding.
7. Freeze all HUD loops in combat contexts and while a HUD alert is showing; never animate
   warnings, timers or danger tones, so decoration is never mistaken for a game state.
8. Reduce motion freezes every loop at phase 0 (the static round 1 look) and drops shimmer and
   sweeps; add an "Ambient motion" toggle (default on) and pause loops when unfocused or under
   ~30 fps.
9. Performance: animated elements store a phase-driven colour op in the cached draw list; colour
   drift evaluates at 20 Hz, sweeps and fades at frame time; no relayout, no text rebuild, no
   full-screen shader; skip invisible animated ops.
