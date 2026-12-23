# Tenth pass: PR 1158

Letters of unchanged names are kept (`SteadyText`, `TextLettersMixin`), and names of mobs behind walls get our changes
(`CulledNameMixin`, `NameTagTextHook`). Checked against the bytecode of Minecraft 26.4 and of Entity Culling 1.12.3 for 26.4.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Names (`NameTagTextHook.culled`) | It told "already done" by the name still being our object. When another mod changes the name after us (Skyblocker's `EntityRendererMixin` does, at the same place), ours went on a second time, also for mobs in plain view: a text replacement "Zombie" to "Big Zombie" could show "Big Big Zombie" | It notes whether our renderer hook saw this mob, and then leaves the name alone |
| Names behind walls (`NameTagTextHook.culled`) | Only living mobs. A dropped item or cart with a name lost its text replacement behind a wall | Everything but item frames, whose renderer never asks us in plain view either |
| Kept letters (`SteadyText`) | A line whose colour, fade or background changes every frame (a text display fading in or out) kept each old look until the end of the second: at 300 frames about 300 copies of its letters, all searched every frame | At most 8 looks per line |
| Kept letters (`UnseenWork.letters`) | The one part of Smart skip without a safety net: if the font accessor does not apply, the game would crash | Smart skip switches itself off, letters are placed as usual |

The first and third have a test that fails without the fix. The second and fourth do not.

## Checked, nothing to fix

- **What decides the letters:** `Font.prepareText` reads the line, x, y, colour, shadow, background, the empty-area switch and the
  font. All are in the key, except the empty-area switch, with which nothing is kept. Light, size, position in the world and see-through mode are given when the
  letters are drawn, not when they are placed. The outline of glowing signs is never kept.
- **Fonts loaded again** (resource pack, Force Unicode, Japanese variants): both ways close the old textures and drop the font's
  plain white glyph on the client thread. The next line asks for that glyph, gets a new object and drops all letters
  first. A closed texture is never drawn.
- **Scrambled text, sprites and player heads** are never kept.
- **Language and writing direction:** the game makes a new line object for a new language.
- **Changed after keeping:** the placed letters are only read by `visit`. The line's own object is made once per component.
- **Threads:** placing, drawing, ticking and font loading are all on the client thread. Entity Culling's own thread only checks boxes; its
  method that would prepare a mob (`shadowShouldShowName`) is not called by anything.
- **Memory:** 2048 lines, emptied each second, on a world change, and also while the feature is off.
- **Menus** draw text elsewhere. Mobs shown in menus use the same path with the same result.
- **Hooks:** none is required (`defaultRequire` 0). Without `TextLettersMixin` the status says "partly applied" and the game places
  letters itself. Without Entity Culling `CulledNameMixin` changes nothing. A version that no longer goes through `extractEntity`
  only loses the change to names behind walls.
- **Feature off:** the game's own call runs. Names behind walls still get player tags, damage numbers and text replacements, as names in view do.
- **Settings:** a changed text replacement or player tag makes a new name object, so it shows in the next frame. Streamer mode does not touch name tags.

## Needs a live check or a decision

- **SBO's moving name colours:** SBO recolours names while the letters are placed. On signs and text displays a supporter's moving
  colours would now step about once a second instead of flowing (its code skips plain name tags). Read in SBO's source, not
  seen. Keeping no letters when SBO is installed would fix it, but costs SBO users the gain. Not changed. In the same way a changed word
  replacement in SkyHanni or SkyOcean shows up to a second late.
- A name with a text replacement in it is rebuilt every frame, so its letters are never kept. Right, only not faster.
- The game was not started, so the three mixins were checked by reading only, not run.
