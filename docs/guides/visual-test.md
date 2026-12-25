# Visual test: accent blue, card opacity, motion

For Marc's decisions 5.1 to 5.3 ([decisions-for-marc.md](../decisions-for-marc.md)). Everything
below changes live in the game; nothing needs a restart.

## 1. Start the mod

Either of these:

- **Prism** (to see it on Hypixel): start the instance **SkyblockUltimate-Dev**. Its `mods/`
  already has the latest build. After a new build, copy
  `platform\build\libs\platform-0.1.0-SNAPSHOT.jar` over
  `%APPDATA%\PrismLauncher\instances\SkyblockUltimate-Dev\minecraft\mods\skyblockultimate-0.1.0-SNAPSHOT.jar`.
- **Dev client** (singleplayer, no account needed): `./gradlew :platform:runClient`.

Most widgets only show on SkyBlock. Off Hypixel, open the HUD editor (`/sbu hud`): it shows every
widget with sample values, which is enough to judge colour and opacity.

## 2. Flip the three options

Type `/sbu settings appearance`. Under **Appearance → Custom look**:

| Setting | Choices | Default | Question |
| --- | --- | --- | --- |
| Accent blue | `bright` (#69ADFF), `soft` (#7AA2F7, the earlier one), `deep` (#4C8DFF) | bright | 5.1 |
| Card opacity % | 30 to 100 | 85 (old panels were 56) | 5.2 |
| Reduce motion | on / off | off (motion on) | 5.3 |
| Theme | `modern`, `vanilla` (game look) | modern | |

The HUD behind the settings screen changes as soon as you change a value. Close the screen
(Esc) to see it clean. Good places to compare: a bright sky in daylight, and a dark cave or the
Dungeon. For motion, watch a widget appear or disappear (open and close the HUD editor, or walk
onto the Garden and off it). Switching **Custom look** off returns to the built-in defaults.

## 3. The launcher (client)

`powershell -ExecutionPolicy Bypass -File launcher\dev-run.ps1` builds a debug launcher, makes a
dev manifest from the built mod jar, Fabric API and the Hypixel Mod API, and opens the launcher.
Needs Rust (installed on Marc's PC on 2026-12-15). Close Prism before installing into it from the
launcher. The rest of the launcher checks are in [launcher.md §9](../launcher.md).

## 4. Answer

Write the choice under 5.1 to 5.3 in decisions-for-marc.md (or tell an assistant). Changing a
default is one line in `core/ui/Themes.java` plus the default in `platform/ui/Appearance.java`.

## The client game test on a Linux machine without a graphics card

`tools/cloud/setup.sh` installs what it needs (Java 25, a software graphics driver, a virtual display) and
`tools/cloud/gametest.sh` runs it: [testing.md](../testing.md#the-game-test). By hand, the game needs
`LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1` and `xvfb-run -a -s "-screen 0 1920x1080x24 +extension GLX"`.
If the log says "Failed to create backend OpenGL" or "Couldn't find matching GLX visual", the client waits forever: stop it.

Short runs: `-PsbuSlots` (slot marks, menu panels, shops, Garden map, keys, crosshair, camera, hearts; 2.5 minutes),
`-PsbuNotes` (1 minute), `-PsbuEditor` (every activity in the HUD editor, no cards overlapping; 90 seconds).
