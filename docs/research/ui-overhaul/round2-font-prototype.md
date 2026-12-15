# Round 2: Inter in the game (prototype)

Part of #160. The first in-game test of the font chosen in round2-font-choice.md (Inter), drawn with
the vanilla `ttf` font provider, the first step in round2-font-rendering.md. Branch
`claude/font-prototype`; prototype only, not wired into our painter.

## What was built

- Inter 4.1 Regular, Medium and SemiBold (static TTF, unmodified, from the official
  `rsms/inter` GitHub release v4.1) with its OFL licence in
  `platform/src/main/resources/assets/skyblockultimate/font/inter/`. File names must be lower
  case: the game rejects `Inter-Regular.ttf` as an invalid resource location.
- 28 font definitions `assets/skyblockultimate/font/inter_<weight><size>_x<oversample>.json`
  (weights r, m, sb; sizes 8, 9, 10, 12, 14; oversample 1 to 4). Each is a `ttf` provider followed
  by a `reference` to `minecraft:default`, so characters Inter lacks (Hypixel's icons, the heart)
  fall back to the game font.
- A sample screen in the game test (`FontProtoScreen`) and a step in `SbuClientGameTest` that
  screenshots it at GUI scale 2 and 3 in three pages: Inter next to the Minecraft font, Inter with
  oversample 1 next to the matched one, and Inter under a pose scale.

## How it looks

Screenshots in `docs/design/overhaul/round2/font-ingame-*.png` (854 x 480 window).

- **Oversample equal to the GUI scale (scale 2 and 3): clean and sharp.** Hinted grayscale text at
  the exact device size, no pixel look, reads like a desktop app. This alone answers Marc's "not
  the pixely font". Baselines line up with the vanilla font at size 9 (cap height 6.7 against 7
  GUI px), so rows can mix both.
- **Oversample 1 (what a plain resource pack does): worse than vanilla.** Glyphs are rasterised at
  9 px and blown up with nearest sampling: grey, blocky and smeared, captions unreadable.
- **Pose scale 1.25 (mid-animation): uneven.** Some stems become two device pixels wide and others
  one ("t", "h", "1"), so a scale animation would shimmer. Pose 2.0 brings back visible pixel
  blocks. Oversample one above the GUI scale is nearly fine but a little uneven.
- **Small sizes:** 8 px captions at scale 2 are thin and light; use 9 px or Medium for anything
  that must be read in the HUD.
- **Spacing:** no kerning ("AV", "To", "Ty" gaps show), and hinted advances are rounded per size,
  so spacing is slightly uneven at scale 2. Widths also differ by a pixel or two between
  oversample values, so measuring must use the same font id as drawing.
- **Il1:** capital I and lower-case l look the same; the `cv05`/`cv08` variants are not baked in
  yet (needs fontTools at build time).
- **Fallback:** the heart and other symbols come from the vanilla font and keep their pixel look
  next to Inter. Fine for Hypixel's icons; our own icons should be drawn, not typed.

## Notes

- Resizing the game test window to 1920 x 1080 crashed the Vulkan backend
  (`VK_ERROR_DEVICE_LOST` after "swapchain out of date"), so scale 3 is forced with
  `Window.setGuiScale` on the 854 x 480 window. Worth a separate check before we rely on window
  resizes in tests.
- Font files add 1.2 MB unsubset; production should subset to Latin plus our symbols.

## Recommendation

Ship the matched-oversample `ttf` path as the production text for our UI now: pick
`inter_<weight><size>_x<GUI scale>` when drawing and measuring, never animate text scale with it
(fade and slide text, scale only panels), bake `tnum`, `cv05`, `cv08` and a subset in
`tools/fonts/`, and generate the definitions instead of hand-writing them. Build the MTSDF renderer
from round2-font-rendering.md afterwards only for what this path cannot do: kerning, smooth scale
animation, glow and gradient text.
