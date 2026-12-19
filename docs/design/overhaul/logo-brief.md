# Skyblock Ultimate logo brief

## 1. Product and audience

Skyblock Ultimate is a free, open-source client mod that brings Hypixel SkyBlock tools into one interface.
Our open-source launcher installs the same mod and will later offer a paid client with extra modules and services.

Most players are roughly 13–25, play on PC and spend time on Discord. They see the logo on the
title screen, in the launcher, as our Discord server icon, on skyblockultimate.com, in mod lists
such as Modrinth and on YouTube thumbnails.

## 2. The block that became an island

In SkyBlock you start with one block in open air and grow an island into an empire.
Draw the moment that first block becomes a place. The square top gives us “block”.
The taper underneath and the empty space around it give us “sky”.
Keep the top broad enough to build on. Let the eye travel up from the tip to that open surface.

“Ultimate” means one complete mod. Think of a keystone holding many pieces together.
Each facet should share an edge with the next so the whole island reads as one solid piece.

## 3. Direction: A “Island Block” (chosen)

Marc picked this direction on 2026-12-19, and the same day sent back the first version, three stacked
slabs: it looked like a hopper. **It has to read as a floating island at first glance.** What does that:

- A wide, uneven patch of ground, much wider than the rock is deep.
- A grass edge in its own colour, so ground and rock are clearly two things.
- Rock that breaks into uneven steps and ends in a point. Even steps look like a machine part.
- One sign of life on top. A single blocky tree does more than any other detail.

Start from the placeholder, [r9-logo](mocks/r9-logo.html) ([mark.svg](logo/mark.svg),
[mark-mono.svg](logo/mark-mono.svg), [mark-16.svg](logo/mark-16.svg)), drawn by
[build.mjs](logo/build.mjs). The sheet also shows it with a waterfall, with loose blocks, all in indigo
and without the tree; Marc and Lucas have not picked between those yet.

- Built from blocks on one 2:1 grid, lit from the top left.
- Two colour families, each in three flat steps: grass and leaves `#7ff0cf` `#3fc6a6` `#23907f`,
  rock `#7c74ff` `#6a62ee` `#3b3499`. No texture: flat colour keeps it away from the grass block.
- In one ink, an open grass edge lifts the ground off the rock and an open rim frees the tree.
- The 16 px version is placed by hand and drops the small steps.

It is a placeholder, not the answer. Keep the idea, the island read and the 16 px test. The
proportions, the tree and the details are yours to question. Bring variations of this one direction.

### Considered

Sketched in [r7-logo](mocks/r7-logo.html) (`?concepts`), not pursued. Kept for the record.

#### B “Monogram SU”

Interlock the S and U along one shared edge. Let their outer strokes form the hexagonal outline
of a block. The two initials become one object, much as the tools fit together in one mod.
It could work as a compact stamp on a launcher icon. Watch the bend of the S at 16 px.
If the gap closes, both letters disappear into a maze.

#### C “Keystone”

Draw an upright crystal with broad shoulders and a narrow foot. Cut a small floating island
out of its heart. The outer stone holds the world together. Its heraldic shape could feel
at home among MMO emblems on the title screen. If the island fills in at small sizes,
all that remains is a generic loot crystal.

#### D “Ascend”

Carve an upward chevron out of the block. Let the two edges of the opening climb towards
the centre of the top face. The eye follows the same path as a player gaining levels.
One bold cut could carry that idea at icon size. If the arrow dominates, it may read as
an upload button. Keep enough of the block around it to recognise the island.

## 4. Shape and placement

- Start in solid black at 16 px. Keep one connected silhouette. Leave essential cutouts open.
- Use the 2:1 isometric grid Minecraft players recognise. Run two pixels across for every pixel
  up or down on receding edges. Keep uprights vertical.
- Use at most three value steps per colour. Light the top, give one side a middle value and put the other in shade.
- Find the optical centre by eye. A long tip puts most of the weight high. Lower the mark slightly
  if it looks top-heavy beside the type or inside a circle.
- **Horizontal lockup** — Place the mark left of the two lines of type. Align its visual centre
  with the centre of both lines together. Use this on the title screen and website.
- **Stacked lockup** — Centre the mark above the name on the launcher splash. Leave enough air
  beneath the point that it never touches a letter.
- **Mark only** — Drop the lettering for favicons, server icons and mod lists.

## 5. Colour

Use the [indigo palette](design-language.md). The flat accent is `#7c74ff`. The ramp runs
from blue `#5b8cff` to violet `#a66bff`. Use `#edeeff` for type on the `#0a0b1e` background.
Treat these as a palette to choose from. Add one green-teal for the grass and leaves. Limit the logo itself to those two colour
families plus white.

Keep the small mark flat. At title size, reserve the ramp for a brief reflection across the top.
Supply a one-colour mark that works in any ink. Show white on indigo and indigo on white.
Check both Discord themes. On a bright, busy YouTube thumbnail, give the white mark a solid
indigo field so the point stays visible against the sky.

## 6. Wordmark

Hand-draw a geometric grotesk related to Space Grotesk, our UI font. Try echoing the angle
of the island in the arms of the K. Make **SKYBLOCK** dominant. Set **ULTIMATE** smaller
underneath with wide letter spacing. Check the gap between the words at actual title size.
Draw a compact lowercase alternative, “skyblock ultimate”, for small UI spaces.
Reserve pixel lettering for the Lite look and in-game easter eggs.

## 7. Size tests

Show each proof at its intended size. Include a still with all effects switched off.

| Use | Target | What to check |
| --- | --- | --- |
| Favicon and in-game icon | 16 × 16 px | Snap edges to the pixel grid by hand. Keep the tip and key openings clear in solid black. |
| Mod list | 32 and 48 px square | Place beside other mods. Can a player find it again without reading the name? |
| Discord and Modrinth | 128 and 512 px square | Keep the whole mark inside a centred circle 80% of the canvas width. Check the round crop and square original. |
| Title screen | About 96 px tall | Test the horizontal lockup over bright and dark parts of the panorama, before and during the sheen. |
| Launcher splash | Full window and smallest supported window | Check the stacked version stays centred and ULTIMATE remains legible. |
| Social banner | 1500 × 500 px | Keep the name and mark together near the centre. Let only the background run off the edges. |

## 8. Motion

Play once on the launcher splash and title screen. Aim for 1.1 seconds total, always under 1.2.
The block lands and settles by 0.3 seconds. Its underside draws down into the island shard
by 0.7 seconds. A narrow sheen crosses the top face and clears by 1.1 seconds.
Hold the finished mark. With reduced motion, show that still immediately.

## 9. Artist handoff

- `master.svg` with the mark, custom lettering as paths, both lockups and the lowercase alternative.
- `icon-16.png` and `icon-32.png`, each tuned by hand, plus `icon-48.png` and `favicon.ico`.
- `mono.svg`, `white-on-indigo.svg` and `indigo-on-white.svg`.
- `lite.png`, a pixel-art redraw of the same silhouette.
- `discord-128.png`, `discord-512.png` and matching square Modrinth exports.
- `social-banner.png` at 1500 × 500 px.
- `reveal.json` (Lottie) or a transparent PNG frame sheet with frame dimensions and timing.
  Include `still.svg` for reduced motion.
- `construction.pdf` showing the grid, optical centre, clear space, colour values, lockup spacing,
  crop circle and the edits made at 16 px.

## 10. Dos and don'ts

**Do** draw an original symbol we can own. Prove it works in one colour at 16 px first.

**Don't** use any of the following.

- Hypixel's name, logo or brand colours in the mark.
- Mojang or Minecraft logos, the grass block texture or the Minecraft pixel font for the main wordmark.
- Other mods' logos or close lookalikes, including SkyHanni, Skyblocker and SBO.
- Mascots, swords, crowns, hairline strokes or more than two colour families.
- Generic gradients and glow that give the work an AI-generated look.

## 11. Brand and rights

Follow the [Minecraft Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines).
This is an unofficial product, unaffiliated with and unapproved by Mojang or Microsoft.
Neither the name nor the artwork may imply Hypixel endorsement. We need full rights to the
finished work, including modification, redistribution and commercial use across both products.
Deliver the editable master directly to us. Only final exports go in the public LGPL repository.

## 12. Review

1. **Roughs, round one** — Show at least six variations of Island Block in black, enlarged and at 16 px.
2. **Roughs, round two** — Vary the strongest outlines. Show each in a Discord server list
   and beside the wordmark on the title mock. Marc picks one after this round.
3. **Refinement** — Finish the geometry, lettering, colour and motion for that version.
   Repeat the three tests before export. Can we recognise it at 16 px? Can we pick it out
   in a row of round Discord icons? Can we read both words over the moving title scene?
