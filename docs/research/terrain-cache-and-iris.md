# Scoping: Hub terrain caching and Iris shader support (2026-12-23)

Scoping only; nothing is built. Read from our code, SBO, Skysoft and Skyblocker, and the versions on Modrinth.
Nothing here was run in the game. Sizes are estimates from the rivals' code and ours.

**Reversed on 2026-12-24:** Marc asked for Bobby's feature in our own mod. It is built as `performance.far_terrain`, with
the risks below designed out: [performance.md](../performance.md#far-terrain-performancefar_terrain). Bobby's licence is
LGPL-3.0-or-later in its repository and jar; its Modrinth page says "only".

## Hub terrain caching (`perf-chunks`): do not build our own

**What it is.** The server stops sending far chunks and the game forgets them. A cache keeps them, so the Hub stays
visible past the server's view distance and Diana guesses can check ground that is far away.

**Gain.** Two things: a fuller view, and fewer wrong Diana guesses. SBO says its arrow guesses are "false less often"
with the whole Hub cached. Ours leave an unloaded column possible, so a cache would rule some out earlier. It
helps Diana players mostly, and only after they have seen the ground once. It costs memory and can cost FPS, because
more of the world is drawn.

**Risks.**
- It reaches into the chunk store, chunk packets and light engine. SBO needs seven mixins there. Our architecture
  (section 18) says we do not touch chunk rendering, and Sodium changes the same place.
- Old chunks can be wrong after a Hub change, so a guess could be ruled out by ground that is no longer there.
- It breaks easily with each Minecraft version, and a fault shows as holes, wrong light or a crash.

**Size: large.** SBO's cache is about 1,500 lines, Skysoft's about 460 plus a separate 200-line Diana surface cache.

**Instead.** [Bobby](https://modrinth.com/mod/bobby) does this already: LGPL-3.0-only, 26.4 release 5.2.18, and SBO pauses
its own cache when Bobby is there. Our block reads ask the game's own chunk store, so they should see Bobby's chunks
without any change; that is not tested. Small follow-up: test Diana guesses with Bobby, then mention it in the docs.
Offering it in the launcher as an optional mod, off by default, is Marc's choice.

## Iris shader support (`perf-shaders`): test it, build only what fails

**What it is.** Skyblocker and SBO tell Iris which shader program each of their own render pipelines uses. Without that,
their marks can look wrong or vanish with a shader pack.

**We need less than they do.** We have no render pipelines of our own: world marks use the game's gizmos, ghost blocks
a vanilla render type. There is nothing to register today.

**Gain.** Players with shaders get marks, labels and beams they can trust. The launcher already offers Iris as an option,
and we have never checked our mod with it: no test runs with Iris, and earlier audits list shader packs as not tried.

**Risks to check.**
- **Smart skip is on by default.** It leaves out faces and model parts the camera cannot see. Shader packs also draw the
  world from the sun for shadows, where those parts can be visible, so shadows could get holes. The docs only settle
  this for blocks. This is a suspicion, not a finding.
- Marks through walls, beams, label shadows, ghost blocks and the frosted glass of our panels under a pack.
- Our sky, fog, lava and Night Vision settings, which packs often replace.
- Packs differ. We can promise a tested pack or two, not all of them.

**Size: small to medium.** First a compatibility run of the client game test with Sodium 0.9.4, Iris 1.12.5 and one
common pack, comparing pictures with smart skip on and off. If nothing fails, it ends there. If smart skip
harms shadows, the simple fix is to pause those rules while a pack is active. It needs the test PC's graphics card.

## Decision (2026-12-23)

The Iris test goes ahead (`perf-shaders`). The terrain cache is dropped; one small test of Diana guesses with Bobby
follows (`diana-bobby`). Results are added here and in docs/performance.md.

## Result of the Iris test (2026-12-23)

The suspicion about Smart skip was wrong: shadows are the same with it on and off. Two other faults turned up and are
fixed: marks through walls were hidden while a pack was on, and our slot lock key K also switched Iris's shaders. Details and
what was not tested: [performance.md](../performance.md#shader-packs-iris-1272). Run with Iris 1.12.4, not 1.12.5.

## Result of the Bobby test (`diana-bobby`, 2026-12-24)

Our block reads did see Bobby's chunks, as guessed above, and that was the fault: the game answers "loaded" for ground from an
earlier visit, so outdated ground could rule out a right Diana guess. Features now ask `RealChunks`, which counts such chunks as not
loaded, and guesses behave as without Bobby. Tested with Bobby 5.2.18 in a local world (`-PsbuTerrain`).

## Recommendation

1. **Iris: yes, as a test first.** It protects something we already offer, and is cheap.
2. **Terrain cache: no.** Test with Bobby instead.
