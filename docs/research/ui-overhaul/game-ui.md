# Futuristic but clean: lessons from game and app UI outside Minecraft

Research for the visual overhaul (Marc, 2026-12-15: "looks pretty tacky", wants "really clean,
minimalistic menus", purple-blue theme, futuristic). Scope: what the best non-Minecraft game and app
UIs do, translated into rules our renderer can follow (rounded rects, no blur shader yet, Minecraft's
bitmap font, GUI-scaled pixels). Ideas and observations only; no code from anyone.

## What each reference teaches

| Reference | What to take | What to avoid |
| --- | --- | --- |
| **Destiny 2** (Bungie) | Free cursor over a spatial layout; large invisible hit areas around small targets; hover reveals detail instead of opening new screens; hierarchy through size and colour; equipment icons are carefully layered art. Few clicks to do anything. | Flashy reactions on every action "get old fast"; over-simplified menus can make a game feel shallow. |
| **Valorant** (Riot) | Strict semantic colour (green ally, red enemy, yellow = ready); primary number big, secondary number small (health vs armour, clip vs reserve); locked state = greyed, not hidden. Riot's 2022 overhaul aimed at removing clutter and improving readability. | Agent-select backgrounds and key art are heavy; we have no room for illustration. |
| **Apex Legends** (Respawn) | Radial/contextual menus keep focus on the world; "base level simplicity" for casual players. | Respawn itself acknowledged visual overload; players ask for a HUD toggle. Density without a hide option is a complaint magnet. |
| **Halo Infinite** (343) | One design language ("VISR OS") across menus, HUD, weapons and vehicles: consistency is what reads as futuristic. | 3D in-world menus were explored and dropped: spectacle loses to clarity. |
| **Cyberpunk 2077** (counter-example) | Health and stamina appear only when relevant; optional chromatic aberration ties HUD to the character's optics. | Too much of one colour (red everywhere), decorative "high tech" FUI elements that look identical to real data, map turned into an icon checklist, tooltips no bigger than the icon. Decoration must sit visibly lower in the hierarchy (smaller, fainter, different colour) or go. |
| **Linear** | Whole theme from three inputs (base, accent, contrast) in LCH, so surfaces and text steps are perceptually even; accent used sparingly so the UI feels neutral; contrast slider gives a high-contrast theme for free; strict vertical and horizontal alignment of labels and icons; compact sidebar. | Nothing; it is the model for our token system. |
| **Raycast** | Principles "fast, simple, delightful"; one big search field as the centre; one consistent bottom action bar (title + toast left, actions with key hints right); outline icons on shared stroke and corner rules; optional Compact Mode hides everything non-essential. | n/a |
| **Arc** | Chrome collapses into one sidebar that can be hidden entirely; the content is the hero. | Serif/colourful branding is not our style. |

## What "futuristic but clean" means concretely

1. **One accent, used rarely.** Neutral cool surfaces carry 90 % of the screen; the accent marks only
   focus, selection, progress and titles (Linear, Halo). Status colours (good, warn, bad) are
   separate and never decorative (Valorant; Cyberpunk shows what happens otherwise).
2. **Hairlines instead of boxes.** 1 px low-opacity strokes (white or accent at roughly 8 to 16 %
   alpha) separate and give "thickness" to a panel; avoid thick borders, drop shadows and bevels.
   NN/g recommends exactly this low-opacity stroke on glass panels.
3. **Glass only with real blur, else solid.** NN/g: translucency without strong blur loses contrast
   over busy backgrounds; test text against the busiest backdrop; offer reduce-transparency. Minecraft
   game worlds are busy. Without a blur pass, use a near-opaque dark fill (85 to 92 %) rather than
   see-through panels; only full-screen menus, where vanilla already blurs the world, can go lighter.
4. **Numbers are the hero, labels whisper.** Big primary value, small muted label, units smaller
   still (Valorant). Changing numbers need fixed-width digits so they do not jitter (tabular figures;
   Apple's `monospacedDigit`, VLC's time-label bug). Right-align numbers in columns.
5. **Motion is information, not flourish.** Short eased fades and slides (about 120 to 200 ms) on
   open, hover and value change; brief colour flash for an event seen in peripheral vision (Destiny);
   nothing loops or pulses idly; a reduce-motion switch.
6. **Density by context.** Show a value only when it matters (Cyberpunk's best idea: contextual
   health/stamina); a compact mode and a hide-all key (Raycast, Apex feedback).
7. **Consistent geometry.** One corner radius family, one spacing scale, one icon stroke, every row
   aligned to the same columns (Linear, Raycast). Consistency reads as "designed", variety as tacky.
8. **Keyboard and hover first.** Search field on top, key hints next to actions, hover for details,
   big hit areas (Raycast, Destiny).

## Recommendations for Skyblock Ultimate

- **Theme from three inputs.** Generate the purple-blue theme from base (cool near-black with a violet
  tint, e.g. LCH hue around 270 to 285), accent (blue-violet, hue around 280 to 300) and contrast, as
  Linear does; derive surface steps, hairlines and text steps from them so every screen matches and a
  high-contrast variant comes free. Accent covers under 10 % of any screen.
- **Kill decoration.** No gradients on every card, no thick borders, no glow, no fake "tech" glyphs.
  Panel = flat fill + 1 px hairline + small radius (4 to 6 GUI px at scale 2). If an element carries no
  data or action, delete it.
- **Solid, not glass, over the world.** HUD cards use a near-opaque dark fill until we have a real
  blur pass; full-screen menus may sit lighter on Minecraft's own blurred background. Always check text
  contrast against bright sky and snow.
- **Typographic hierarchy with one font.** Minecraft's bitmap font has fixed sizes, so build hierarchy
  through colour steps (primary, secondary, muted) and only 1x / 2x scale, never in-between sizes.
  Values bright, labels muted, units muted and short. Keep digit width fixed for timers and counters
  (verify the font's digit advances; pad or align right if not).
- **Settings and menus like Raycast.** One search field at the top, a compact list of rows aligned to
  one grid, one bottom bar with the screen title left and key hints right, hover shows the detail.
  Every row the same height; no nested boxes.
- **HUD cards like Valorant.** One big number per card, small label, status colour only for state
  (ready, warning, bad). Default to fewer widgets; show contextual ones only on the island or event
  where they matter; a compact mode and a "hide HUD" key.
- **Motion with purpose.** 150 ms ease-out on open/close and hover, a short accent flash when a tracked
  value crosses a threshold, numbers tween instead of jump; nothing idle-animates; honour reduce motion.
- **One icon language.** Outline icons on a shared grid, one stroke width, one corner rule (Raycast),
  in the muted text colour by default and the accent only when active. SkyBlock item icons stay as they
  are; they are the content.
- **Consistency across Minecraft, SkyBlock and our UI.** Halo's lesson: the same surfaces, hairlines,
  radii and accent on the title screen, pause menu, chest menus, tooltips and our own cards are what
  makes the overhaul feel like one futuristic system rather than skins on skins.
- **Test like Cyberpunk's critics.** Review each screen for anything that competes with the main data
  (same colour, same size, no function) and for anything that could appear only when relevant.

## Sources

- Linear, [How we redesigned the Linear UI](https://linear.app/now/how-we-redesigned-the-linear-ui) and [Behind the latest design refresh](https://linear.app/blog/behind-the-latest-design-refresh)
- Raycast, [A fresh look and feel](https://www.raycast.com/blog/a-fresh-look-and-feel)
- Nielsen Norman Group, [Glassmorphism: definition and best practices](https://www.nngroup.com/articles/glassmorphism/)
- Game Developer, [What to steal from Destiny's UI](https://gamedeveloper.com/design/what-to-steal-from-destiny-s-ui)
- GDC Vault, [Tenacious Design and the Interface of Destiny](https://gdcvault.com/play/1023107/Tenacious-Design-and-The-Interface)
- Interface In Game, [Interview with Ryan Klaverweide](https://interfaceingame.com/articles/interview-with-ryan-klaverweide/)
- Riot Games, [Preview the future of VALORANT's interface](https://playvalorant.com/en-us/news/game-updates/preview-the-future-of-valorant-s-interface/); Evil Geniuses, [Screen Studies: VALORANT](https://geniusguide.evilgeniuses.gg/p/screen-studies-valorant)
- NME, [Apex Legends developer suggests plan to tackle visual clutter](https://www.nme.com/news/apex-legends-developer-suggests-plan-to-tackle-visual-clutter-3133025); UX Collective, [The power of the radial menu (Apex)](https://uxdesign.cc/the-power-of-the-radial-menu-a-love-letter-to-apex-legends-from-a-ux-designer-and-perpetual-noob-1bec9b05e805)
- Windows Central, [343i details Halo Infinite ... UI improvements](https://www.windowscentral.com/halo-infinite-inside-oct-2021); PureXbox, [Halo 5 and Infinite UI concepts](https://www.purexbox.com/news/2022/07/bungie-designer-shows-off-awesome-halo-5-and-halo-infinite-ui-concepts)
- Interface In Game, [Cyberpunk 2077 UX/UI critique](https://interfaceingame.com/articles/cyberpunk-2077-ux-ui-critique); Super Jump, [A UX analysis of Cyberpunk 2077's HUD](https://medium.com/super-jump/a-ux-analysis-of-cyberpunk-2077s-hud-f74afe6b9961)
- Arc: [Wikipedia](https://en.wikipedia.org/wiki/Arc_(web_browser)), [Inverse design interview](https://www.inverse.com/input/design/the-browser-company-arc-design-interview)
- Tabular figures: [Apple `monospacedDigit()`](https://developer.apple.com/documentation/swiftui/view/monospaceddigit()), [When numbers jitter in tables](https://www.mediaatelier.com/en-CH/Posts/Tabular-Figures)
