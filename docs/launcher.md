# The launcher (client track)

Status: **foundation built** (2026-12-14, issue #89). Plan and reasons: [client.md](client.md) §4.
Code: [`launcher/`](../launcher). Decided at the Marc and Lucas call: Tauri 2, open-source
launcher, closed game modules, client named "Skyblock Ultimate" ([decisions.md](decisions.md)).

## 1. Where it lives

**A `launcher/` folder in this repository**, not a separate repo (decided 2026-12-14, recorded in
decisions.md). client.md §3 planned a private `SkyblockUltimate-Client` repo while the launcher was
meant to be closed; the call then made the launcher open source, so it now sits beside the mod:
same licence (LGPL-3.0-or-later), same issues and Discord board, same CI, one pull request when a
change touches both (for example a new mod version in the content manifest). It goes public with
the rest at the first beta (#17). If it ever needs its own repo, `git subtree split -P launcher`
keeps its history. **The closed modules do not live here**: they go in the private
`SkyblockUltimate-Plus` repo when the first one is built (client.md §3).

## 2. Layout and build

| Path | What |
| --- | --- |
| `launcher/core` | Crate `sbu-launcher-core`: all logic, no UI. Manifest, installs, targets, module boundary, sign-in, launch command. Tested without network or Minecraft |
| `launcher/app` | Tauri 2 shell: commands the UI calls, the sign-in loopback, settings in the app data folder |
| `launcher/ui` | Plain HTML, CSS and JS (no build step). The mod's blocky Overhaul look (§12), with the island logo (`ui/img/logo.svg`, from `docs/design/overhaul/logo/mark.svg`) and Space Grotesk (`ui/fonts`, OFL); the Look page also uses Oxanium and a modified Monocraft (OFL) |
| `launcher/app/keys/content-keys.txt` | Public keys that sign content manifests (empty until the first release) |
| `launcher/core/examples/manifest_tool.rs` | `keygen`, `sign`, and `dev` (unsigned manifest from local jars) |
| `.github/workflows/launcher.yml` | Linux: fmt, clippy, tests. Windows: tests, then the installer (`skyblock-ultimate-setup-windows`) and the bare `.exe` uploaded as build artifacts |

The page has its own tests, `tools/launcher/test/ui.test.mjs`: the real page in a browser against a stand-in
for the commands of `app/src/main.rs`. They need Playwright (`npm i -g playwright`, or `PLAYWRIGHT=<node_modules>`)
and are skipped without it; the launcher workflow runs them in the runner's own Chrome (`PLAYWRIGHT_CHANNEL=chrome`). A command that changes in `main.rs` changes there too.

Build: Rust stable (1.89 or newer) in `launcher/`: `cargo test --workspace`, run the app with
`cargo run -p skyblock-ultimate-launcher`. Linux needs the WebKitGTK 4.1 packages (see the
workflow); Windows needs nothing beyond Rust and the WebView2 runtime Windows 11 ships with.

**Windows checks from Linux:** `apt install gcc-mingw-w64-x86-64 wine64`, `rustup target add
x86_64-pc-windows-gnu`, then `cargo test --target x86_64-pc-windows-gnu -p sbu-launcher-core` with
`CARGO_TARGET_X86_64_PC_WINDOWS_GNU_RUNNER` set to a script that runs `/usr/lib/wine/wine64 "$@"` under `env -i` with
`HOME`, `WINEPREFIX` and `LC_ALL=C.UTF-8`. That tests Windows' file locks and renames. The app crate also needs
`WebView2Loader.dll` (in the target folder of `webview2-com-sys`) beside its test program.

## 3. Two modes

- **Profile mode.** The launcher installs into a launcher the player already has, and that
  launcher signs in and starts the game. It was the only mode until Mojang approved our Microsoft
  app (#80, 2026-12-19) and stays as the fallback if sign-in ever fails or is revoked:
  - **Official Minecraft Launcher**: writes Fabric's version file (`versions/<id>/<id>.json` from
    `meta.fabricmc.net`, plus the empty jar Fabric's installer also writes) and a "Skyblock
    Ultimate" profile in `launcher_profiles.json` (and the Microsoft Store copy if present), with
    its **own game folder** in our app data, so our mods never mix with the player's other
    profiles. Every other profile and setting is kept; a changed memory setting survives updates.
    Default memory 4 GB.
  - **Prism Launcher**: an instance `instances/SkyblockUltimate` with `instance.cfg` (player's
    own changes kept) and `mmc-pack.json` (Minecraft 26.4, Intermediary 26.4, Fabric Loader 0.20.1;
    Prism adds LWJGL and Java itself). Prism should be closed while installing.
- **Own mode.** The launcher prepares the instance and starts the game itself: Mojang's version
  list, the 26.4 version file and Fabric's profile (merged), client jar, libraries and assets from
  Mojang, and Mojang's own Java 25 runtime (`java-runtime-epsilon`), all checked by SHA-1 and
  fetched by 12 parallel workers that skip what is already there (`core/src/mojang.rs`). Then it
  builds the command (OS rules, classpath, placeholders) and starts Java with the game's output in
  `logs/game.log` (token redacted). Shared files live once in `shared/`, the instance in
  `instances/skyblock/minecraft`. Usable with Microsoft sign-in (on since 2026-12-19), or **in
  development builds with an offline account** (singleplayer only; offline accounts cannot join
  Hypixel), which lets Marc's PC test the whole path before approval.
  While the game runs the button becomes **Stop**, and **Log** opens `game.log`. When the game
  stops with an error, the launcher says in one line what went wrong and which mod to blame
  (`core/src/crash.rs`: out of memory, incompatible mods, failed mixins, the crash report's
  suspected mods). The log and crash-report wording it reads was written from memory of Fabric's
  format; check it against a real crash on Marc's PC. A normal quit and the **Stop** button never count as a crash.
  Every Play asks for the newest content and for Mojang's and Fabric's lists; **when a server is down the
  saved lists are used**, so an installed game still starts. An update that fails (one new jar's host is down, the
  network goes away halfway) does not stop Play either: the set that was last put in place completely starts, if every jar
  is still whole (`.sbu-launcher/complete.json`), and the page says "Playing without the update" and why. Repair still fails with the reason. A game token older than about 18 hours is
  renewed first (Hypixel would answer "Invalid session").

## 4. Instance rules

- The launcher changes **only files it wrote**, listed in `<game dir>/.sbu-launcher/managed.json`.
  The player's own jars are never touched.
- A jar with our file name that we did not write: adopted if its hash matches, otherwise reported as
  a conflict and left alone.
- Every download is checked (size and SHA-512) before it is moved into `mods/`; old files go only
  after every new one is in place. A failed update leaves the previous set working.
- Updates run before the game starts, never while it runs. `instances/skyblock/game.lock` enforces that
  (`core/src/files.rs`): install, repair and Play take it, and the game keeps it as its standard input until it
  ends. So a second launcher, or one opened again after the first was closed, cannot start a second game or
  change files under a running one.
- What becomes ours is written to `managed.json` before the jars move, with a copy beside it
  (`managed.json.bak`): a launcher that dies halfway, or a damaged list, never leaves two versions of a mod. When a move
  fails the new jars go again and the old set stays.
- Every file is written beside its place under its **whole** name plus `.part` or `.tmp` and then renamed (`java.exe` and
  `java.dll` are fetched at the same time). On Windows a rename is tried for a second, since virus scanners hold files.
- Another launcher's files (`launcher_profiles.json`, `instance.cfg`) that cannot be read are left alone with a
  message, never replaced.
- Downloads (mods, client, libraries, assets, Java; `instance.rs`, `mojang.rs`): the network layer retries a broken
  connection, timeout, 408, 429 or 5xx twice (after 1 s and 3 s; a connection silent for 30 s counts as broken). A
  file that arrives with the wrong size or hash is asked for once more, then the error names the file and what was
  wrong. Bytes are synced to disk before the rename; `.part` files left by a crashed run are removed first.
- A game file that takes another's place (a new Java in the same folder) waits as `.part` until all of them are there,
  so an update that breaks off leaves the old Java whole. Its file list stays as `<component>.whole.json` and each
  version keeps its own asset index: when the update did not arrive, Play starts the old set with those.
- Before a download starts, its total size plus 64 MB must fit on the disk (`files::room_for`; statvfs or
  GetDiskFreeSpaceExW). When the system does not say, or nothing has to be downloaded, nothing is refused.
- **Repair is a second install:** every file in every store (client jar, libraries, assets, Java runtime, our mods) is
  checked by size and hash, and a cut, changed or missing one is fetched again. A path from any list (Mojang's,
  the Java runtime's, our manifest's file names) that is absolute, has `..`, a drive, a backslash or a UNC prefix is refused
  before anything is fetched.

## 5. Content manifest

One signed JSON per channel (`stable`, `beta`): Minecraft and Loader versions, Java major, and
every jar with id, kind (`mod`, `dependency`, `module`, `performance`), version, file name, https
URL, size, SHA-512, SPDX licence, optional or not, `requires` ranges, and `needs` (an optional mod that does not run without another one: Iris without Sodium stays out, and the Mods page switches the two together). Same trust model as the
data repository: Ed25519 over the exact bytes, several keys allowed for rotation, **a serial that
never goes down** (no rollback), schema version check, safe file names only. The last good manifest and its signature are
kept in `<app data>/content/` and used, after the same checks, while the server is down or a publish is halfway.
Downloads have no time limit as a whole, only 30 seconds of silence; a dropped connection, 429 or 5xx is
asked again twice.

- Performance mods are **downloaded unmodified from their own host** (Modrinth CDN), never
  re-hosted (client.md §4.4); Modrinth publishes SHA-512, which is why the manifest uses it.
- **Key** (decided by Marc, 2026-12-15, decision 4.1): its own key pair, separate from the data
  repository's key. Private half only as the CI secret `SBU_CONTENT_SIGNING_KEY` plus a written
  backup that Marc and Lucas each keep (client.md §4.7). Marc creates it:
  [guides/marc-steps.md](guides/marc-steps.md) §3.
- **How it is built and published**: `launcher/content/<channel>.json` lists the dependencies and
  the performance set by Modrinth slug. The **Launcher content** workflow (run by hand: channel and
  an optional mod version, default `0.1.0-alpha.<run>`) builds the mod, resolves each Modrinth
  project to its newest release for the Minecraft version (a beta only with a warning; a missing
  performance mod is left out with a warning, a missing dependency fails), writes the manifest with
  `tools/launcher/manifest.mjs`, signs it with `SBU_CONTENT_SIGNING_KEY` and uploads the mod jar,
  `launcher-<channel>.json` and its `.sig` to this repository's release `content-<channel>`. It
  refuses to publish without the key.
- Default performance set (working default until the per-mod licence check, client.md §4.4):
  Sodium, Lithium, ImmediatelyFast, Entity Culling, More Culling, ModernFix on; Iris off.
- **Where it is published (2026-12-19, changes decision 4.2)**: the release `content-<channel>` of
  this repository, `https://github.com/Maltenn/SkyblockUltimate/releases/download/content-<channel>/launcher-<channel>.json`
  (and `.sig`). This repository is public, so the launcher downloads anonymously, and the key and
  the workflow live in one place. The release is never marked latest, so it does not pose as a mod
  release. The website (#81) on Cloudflare can front it later. Without a published manifest the
  launcher installs only from a local dev manifest (`launcher\dev-run.ps1`, debug builds).

## 6. Closed-module boundary

- This open-source launcher **never contains module code**. It downloads module jars listed in the
  signed manifest, checks them and writes them to `mods/` before the game starts. The mod itself
  still never downloads or runs code (architecture §9).
- A module is `access: signed-in` (free client modules: progression, party finder, leaderboards)
  or `access: supporter` (Ultimate+: ghost-guide route library, cloud sync, premium track, extra
  cosmetic slots; working default from 2026-12-14). *Meeting topics 2 (2026-12-19) changed this: the
  client itself is a one-time purchase bound to one Minecraft account, Ultimate+ carries a battle
  pass; the access levels need a third, "owner" tier (see decisions.md, issue #700).*
  The backend checks the entitlement again on every download. Each module is installed **only as a matching set**: each
  `requires` range (usually on `skyblockultimate`) must hold against the versions in the same
  manifest, or the module is left out with a reason. In game, the kernel refuses an add-on with a
  wrong API range as well.
- Module downloads carry a bearer token from our backend (`ModuleAccess`). Until backend phase 1
  and sign-in exist there is no token, so the free mod and performance set install and modules show
  as "needs sign-in". The value of a module stays on our servers (client.md §4.5).
- Where the token comes from: the backend (`tools/backend`, backend.md) signs players in through
  the Mojang join check and returns a 12-hour session token. In own mode the launcher holds the
  Minecraft token and can run that same check itself before installing; in profile mode it has no
  Minecraft token, so modules there need another route (for example the mod handing its session to
  the launcher on the next start). To decide with the first closed module.

## 7. Sign-in

`AccountProvider` with two implementations:
- **Microsoft**: authorization code with PKCE in the system browser, redirect to
  `http://localhost:28562/callback`, then Xbox Live, XSTS (with plain-language errors for no Xbox
  profile, region and child accounts), Minecraft login, entitlement and profile; refresh supported.
  The licence check asks `entitlements/license?requestId=…` (Prism Launcher's endpoint), not
  `entitlements/mcstore`: it lists a running Xbox Game Pass as `game_minecraft` and drops it when the
  subscription ends. `game_minecraft` or `product_minecraft` lets the player in; a profile alone never does,
  because it stays after Game Pass ends (2026-12-25). Not yet tried with a real Game Pass account.
  Complete and tested against recorded answers. **Switched on since 2026-12-19**: our client id is
  built in by default (`SBU_MSA_CLIENT_ID` at build time overrides it; an empty value switches
  Microsoft sign-in off again).
- **The app (registered 2026-12-17):** "Skyblock Ultimate", Application (client) ID
  `ede2a781-4681-4647-a818-7da3eba148eb`, Directory (tenant) ID `8824e5af-20bc-45cd-86ed-62e46e88fec7`,
  personal Microsoft accounts only, public client flows on, redirect `http://localhost:28562/callback`.
  Owned by the project Microsoft account (alias `dev@skyblockultimate.com`). Not a secret: build
  into every build. Sent for Mojang's review on 2026-12-17 and **approved for the allow list on
  2026-12-19** (email from Minecraft enforcement to the project account). Own mode with a real
  account is now possible in every build; profile mode stays as the fallback (client.md §4.6).
- **Offline**: development builds only, for starting the game locally in own mode. Offline
  accounts cannot join Hypixel.
- Only the Microsoft refresh token is kept, in the OS keychain (Windows Credential Manager, macOS
  Keychain, Secret Service on Linux; `app/src/secrets.rs`). At start the launcher signs back in
  from it in the background, tries again at once, over four minutes and then every five minutes while it is open. **Sign in**
  tries the saved token before it opens the browser, and says "No internet" instead when nothing answers. The token is deleted only when Microsoft
  itself says it no longer counts (`invalid_grant`); outages, rate limits (429) and strange answers keep it. Long
  tokens are split over several entries, since Windows takes 1280 characters per entry.
- The loopback ignores connections without a request, other paths and answers with another `state`. Clicking
  **Sign in** again (a closed tab) opens the same page again and gives five more minutes.
  Tokens never reach our backend, a file or a log.

### Security review 2026-12-24

Checked: the content manifest (signature, keys, rollback, URLs, hashes, names), Microsoft sign-in
(state, PKCE, loopback, token handling), Tauri capabilities and CSP, the skin URL rule, and which
commands take input from the page.

Fixed (each with a test):
- Signatures are checked strictly, and a weak (small-order) public key is refused: with one, a lax
  check accepts a forged signature for any list.
- The saved signed list is a rollback floor too: an older signed list can no longer replace a newer
  one that was loaded but not yet installed (`last_serial` moves only on install).
- Manifest entries: ids are plain names (never a path), Windows device names (`nul.jar`, `com1.jar`)
  are refused as file names, and download URLs are plain `https://host/path` (no user info, port,
  backslash or spaces).
- Loopback: an error redirect without our `state` no longer ends the sign-in (any web page could call
  the port), error text from the URL is shown only as a plain OAuth code, and at most 16 connections are
  read at once.
- Tokens: the access and refresh tokens are never serialized, and `Debug` leaves out the PKCE verifier,
  the state and module download tokens.
- Skins: only `https://textures.minecraft.net/texture/<hex id>`.
- The page lost `opener:default` (links open from Rust); the CSP adds
  `script-src 'self'`, `object-src 'none'`, `base-uri 'none'` and `frame-src 'none'`.

Remaining:
- Fixed after the review: `launch::parse_jvm_args` refuses options that run other programs
  (`-javaagent:`, `-agentpath:`, `-agentlib:`, `-XX:OnOutOfMemoryError`, `-XX:OnError`, `-Xrun`), and
  `fetch_manifest` refuses a signed list whose `channel` is not the one asked for. The page keeps
  `core:default` (Tauri's standard set) until the narrower list has been tried in the real app.
- Fixed in the later pass: each channel keeps its own rollback floor (`serials` in settings.json; the
  old `lastSerial` still counts for `stable`), `fetch::Request` hides bearer tokens, form values and JSON
  bodies from `Debug`, and a list entry that needs the player's token (`access` not `public`) must
  download from `skyblockultimate.com` or a subdomain, so the token never reaches another host.
- Remaining: none known in these files. Public downloads may still use any plain https host the signed
  list names (today `github.com` and `cdn.modrinth.com`).

## 8. Updater design

Two separate updates, both signed, both applied only while the game is not running:

1. **Launcher self-update**: Tauri's updater plugin. It checks a `latest.json` at start, downloads
   in the background and installs on the next restart. The plugin verifies its **own** key
   (minisign, generated with `tauri signer generate`, private half in CI only); the plugin is not
   switched on yet because it refuses to run without that public key. Endpoint: our website on
   Cloudflare (#81), with GitHub release assets as the origin once the repo is public. Windows
   installer: NSIS, signed with Azure Artifact Signing (client.md §4.7) before the first public
   build, since unsigned installers trigger SmartScreen. Decided by Marc on 2026-12-15: the updater
   key is created now (4.3, secrets `TAURI_SIGNING_PRIVATE_KEY` and `..._PASSWORD`, written backup
   like the content key), signing is Azure Artifact Signing with **individual** validation (2.3),
   and the client ships for **Windows first** (2.4). Steps: [guides/marc-steps.md](guides/marc-steps.md)
   §2 and §3. Module download tokens in profile mode are decided with the first closed module (4.4).
2. **Content update**: the manifest (§5), checked at start and before every Play. Changes apply
   with the rules in §4. Rollback protection is per install. `settings.json` is read value by value, so going
   back to an older launcher only loses the values it does not know; a damaged file is kept as `settings.json.damaged`.

Channels: `stable` and `beta` for both. A bad release is fixed forward with a higher serial (the
launcher never accepts an older one); a broken mod feature is switched off faster through the
data repository's kill switch.

## 9. What only Marc's PC can test

Cloud sessions cannot reach Mojang's, Fabric's or Modrinth's servers.

- [ ] Install it: artifact `skyblock-ultimate-setup-windows` from the latest launcher workflow run
      on main, unzip, run `Skyblock Ultimate_<version>_x64-setup.exe` (unsigned until #144, so
      SmartScreen asks: More info, Run anyway). It installs for the current user only, adds a Start
      menu entry and, ticked by default on the last page, a desktop shortcut, both with the island
      logo; the taskbar shows it too. It should find `%APPDATA%\.minecraft` and `%APPDATA%\PrismLauncher`.
      Uninstall from Windows Settings, Apps.
- [ ] Make a dev manifest from the built mod jar, Fabric API and the Hypixel Mod API jar
      and start a debug build with it: `powershell -ExecutionPolicy Bypass -File launcher\dev-run.ps1`
      (does `manifest_tool dev` and `SBU_DEV_MANIFEST` for you). Install into Prism, and
      start the instance there: the mod should load (`/sbu status`).
- [ ] Same into the official launcher: the "Skyblock Ultimate" profile appears and starts with
      Fabric (this fetches the Fabric profile from `meta.fabricmc.net`).
- [ ] Own mode in a debug build: pick "Skyblock Ultimate", make an offline account, press Play.
      It downloads Minecraft 26.4, Fabric and Java 25 (a few hundred MB the first time) and
      starts the game in singleplayer with the mod. Logs: `%APPDATA%\io.github.maltenn.skyblockultimate.launcher\logs\game.log`.
- [ ] **Microsoft sign-in (approved 2026-12-19):** start any build, click **Sign in**, finish in
      the browser (the page `localhost:28562/callback` shows our logo and "Signed in"). The account
      button shows your Minecraft name and your skin's face. Close and reopen the launcher: you stay signed in (keychain).
- [ ] Own mode on Hypixel: pick **Skyblock Ultimate**, press **Play**, join `mc.hypixel.net`.
      If sign-in fails, the launcher shows Microsoft's reason in one line; note it for the thread.

### Before a launcher release (Windows check, about 15 minutes)

Run on the PC with the new installer before a launcher build goes out. Nothing here has been tried
on real Windows since PR 1414 (2026-12-24).

- [ ] Window: drag by the top strip, minimize, maximize and restore, close (the page lost Tauri's
      opener permission and has a tighter CSP: any button that does nothing points there).
- [ ] Links: GitHub/Modrinth links in Mods and "Game log" still open in the browser.
- [ ] Sign in, close, reopen: still signed in; the head shows. Sign out works.
- [ ] Play with a working internet connection: install shows speed and time left, then the game
      starts and the window follows the "On Play" setting.
- [ ] Sign in once, quit the launcher, unplug the network (or turn Wi-Fi off), start the launcher and
      press Play: you are still shown signed in, "Offline: playing your installed version", and the game
      starts (singleplayer).
- [ ] If anyone has Xbox Game Pass for PC: sign in with that account; it should be let in.
- [ ] Damage a file (delete one jar in `mods/` or a library) and press Settings, **Repair files**:
      "Fixed 1 file".
- [ ] Settings, Java arguments: type `-javaagent:x.jar`: refused with one line; `-XX:+UseZGC` is accepted.
- [ ] Look page: open it, pick each look, hover to try, Esc back; Tab and arrow keys move through choices.
- [ ] Errors: with the network off and nothing installed (fresh user), Play says "Offline. Connect to
      install." and **Details** shows the raw error with Copy.
- [ ] Keyboard only: Tab reaches Play first, every button shows a focus ring, Esc closes dialogs.

## 10. Next steps

- Content pipeline: built (#143); still to do: the publish step and the per-mod licence check.
- Own mode: natives check on macOS; a live log view inside the launcher.
- Updater plugin with its key, NSIS installer signing (#144, keys from Marc). The installer itself is built (§12).
- Detect a second copy of a mod the player installed by hand (read `fabric.mod.json` ids).

## 11. Better than Lunar and Feather, not equal

Marc's bar (2026-12-14): we aim to own this market, so the launcher must beat the commercial
clients where players actually complain ([research/commercial-clients.md](research/commercial-clients.md)).

| Their weak spot | What we do instead | Status |
| --- | --- | --- |
| Slow launcher, heavy installer (Electron or Java) | Tauri: a few MB, native webview; downloads in parallel, nothing re-downloaded that is already right | Built (start time not measured yet) |
| Login loops and sign-in problems | Profile mode needs no sign-in of ours at all; own mode uses the official Microsoft flow in the system browser with plain-language errors (no Xbox profile, child account, no game) | Built, waiting on #80 |
| Ads, store banners, upsells in menus | One screen: where to play, what is installed, one button. No store on the play screen (client.md §7) | Built |
| Patched or re-hosted mods (Lunar's Sodium) | Performance mods unmodified from their own host, each one a switch, hashes in a signed list | Built |
| Closed, account-handling code players must trust | Launcher open source; tokens never leave the PC and never reach a log | Built (keychain next) |
| Clutter, "endless menus" | Minimal wording, short labels, the in-game blocky look, works from small to large windows | Built |
| Mods break after updates | Matching sets only (mod, modules, performance set tested together); failed update keeps the old set; never update while the game runs | Built |
| Generic for every server | SkyBlock-only: tuned memory default, SkyBlock performance set, the mod's own SkyBlock features | Built |
| "The game crashed" and nothing else | One line naming the cause and the mod to blame, the log one click away | Built (#145) |

Still to beat them: a start-to-menu time measured on Marc's PC, and per-instance screenshots in
the launcher.

## 12. Look and install (2026-12-19)

Marc asked for the launcher to take the mod's blocky Overhaul look, his chosen island logo (option 1,
"Tree"), the player's head next to their name, a real installer with shortcuts, and a better page
after sign-in.

- **Screens:** [launcher.png](design/launcher/launcher.png), [signed out](design/launcher/launcher-signed-out.png), [mods](design/launcher/mods.png), [settings](design/launcher/settings.png), [sign-in-page.png](design/launcher/sign-in-page.png) (mock data).
- **Look:** the round 8 kit (`docs/design/overhaul/mocks/r8-kit.css`): 1 rem is one game pixel and
  the page picks a whole-pixel GUI scale for the window; square corners, 1 gp outline and bevel,
  seeded pixel-stone texture. Review round 3 (Marc, 2026-12-19):
  - **One window:** no Windows title bar (`decorations: false`). Our own strip at the top drags the
    window (double-click maximizes) and has minimize, maximize/restore and close (`capabilities/default.json`
    grants exactly those window calls).
  - **Backdrop:** the pixel-art hub from the title-screen mocks (`r5-title.html`), exported as its five
    parallax planes to `ui/img/world/*.png` (our own art), panning end to end every 2.5 minutes with
    a lighter blur. It pauses while the game runs and can be turned off (Settings, "Moving
    background"; reduced-motion also stops it).
  - **Title:** a blocky, extruded word mark with a light sweep, centred over the panel. No logo on
    the page (Marc, 2026-12-19); the island stays the app icon in the taskbar and shortcuts.
  - **Menu (Marc picked layout D of four, 2026-12-19):** one panel, centred and low: the player on
    top (head, name, today's play time with the total on hover, a small sign-out button), then
    Play, then Mods (how many are on) and Settings side by side. Signed out, the top row says "Not
    signed in" and the big button reads "Sign in to play". The other three options (a strip under the
    menu, a corner chip, a bottom-left panel) are in the thread's mocks only.
  - **Settings:** memory (2 to 16 GB, `-Xmx`), game window (Auto, 720p, 1080p, Full: `--width`/`--height`
    or `--fullscreen`), what the launcher does when the game starts (stay, minimize and come back
    when it closes, or close), moving background, Java arguments (checked by `launch::parse_jvm_args`:
    options only, no class path, jar or `-Xmx`), game folder, and "Repair files" (runs the install
    again, which re-checks every file's hash and re-downloads what is wrong). A launcher auto-update
    switch waits for the updater key (#144).
    In own mode, Mojang's `default-user-jvm` options come before the player's Java arguments.
    Choosing a collector skips Mojang's collector and its tuning. The Memory slider sets the
    heap limit (`-Xmx`) in place of Mojang's automatic sizing.
  No Fabric version, game log or source link on the page (Marc: players need none of them); the
  "not affiliated" line is small, bottom right. `--fullscreen` is an old Minecraft option not yet
  checked on 26.4; an unknown option is ignored by the game.
- **Client only (Marc, 2026-12-19):** with Microsoft sign-in approved, the page offers only our own
  client: no choice of launcher. The big button reads "Sign in to play", then "Install" (with a
  "First run" tag) until the instance is installed once, then "Play". Profile mode stays in the core
  crate (`targets.rs`) but has no button.
- **Look page (2026-12-21, #691):** the **Look** button between Play and Mods opens the mod's setup as
  a page: three looks, saved styles, a code box and the tour with a live sample
  ([look.png](design/launcher/look.png), [look-tour.png](design/launcher/look-tour.png)). Commands `styles` (reads) and `wear_style` (writes the
  request the mod takes at its next start) in `app/src/main.rs`, file rules in `core/src/style.rs`,
  page in `ui/style/`. `ui/style/style-builder.json` must equal the mod's file; a test in
  `tools/launcher/test/` checks it. How it all fits: [style-builder.md](style-builder.md), section 9.
- **Play time:** counted by the page from Play to the game's exit, kept in the webview's local
  storage by local day (30 days) plus a total; it never leaves the PC.
- **Player head:** sign-in keeps the profile's active skin URL (`Account.skin_url`, only
  `textures.minecraft.net`, upgraded to https). `player_skin` fetches it once and caches it by
  texture id in `<app data>/skins/`; the page draws the 8 x 8 face plus the hat layer. Offline
  accounts and failures show our own pixel face.
- **Sign-in page:** `app/src/callback.html`, served by `loopback.rs`: word mark, result, next step.
  The island logo is used only as an icon (app, taskbar, shortcuts, installer, tab icon), never on a
  page (Marc, 2026-12-21). It never echoes anything from the request. Other paths get a 404.
- **Icons:** `app/icons/` are rendered from the mark (`mark-16.svg` for 16 and 24 px); `icon.ico`
  holds 16 to 256 px. Window, taskbar, Start menu, desktop shortcut and installer use them.
- **Installer:** Tauri's NSIS bundle, per-user install (no admin prompt), WebView2 bootstrapper if
  missing, Start menu entry, desktop shortcut on the finish page. Built by the Windows CI job with
  `npx @tauri-apps/cli@2 build`. Unsigned until #144.
- **When things go wrong (2026-12-24):** the line under the panel says a failure in one plain sentence
  (no internet, timed out, server busy, file missing on the server, damaged download, failed safety check,
  disk full, file locked, Java didn't start, sign-in cancelled or expired) with the button that fits:
  Try again (repeats what failed), Repair, Settings, Sign in or Game log. The raw error stays one click
  away under **Details** (a small dialog with Copy). A crash shows the diagnosis with Game log (or Settings
  for memory) and the suspects and report path under Details. Mapping: `FAILURES` in `ui/main.js`.
- **Offline:** the last signed mod list is kept with its signature and checked again on every use
  (`ContentManifest::fetch_or_saved`); nothing unsigned is trusted. When it could not be fetched the
  launcher notes it (`Watched` in `app/src/main.rs`), prepares the game from the saved Mojang and Fabric
  lists without asking again (`own::prepare(.., offline, ..)`; a saved list too old to know the version is asked for
  after all), and the page says "Offline: playing your
  installed version". Not installed and offline: "Offline. Connect to install."
  A player who signed in before stays signed in without internet: the last sign-in's name, id and skin
  (`account.json` in the app data folder, never a token; written only after a successful Microsoft sign-in
  on this PC, and used only while the keychain still holds its refresh token) start the installed game for singleplayer, and a
  real sign-in replaces it once Microsoft answers. When it answers that the account has no
  licence any more (Game Pass ended), the saved name goes too, so it does not start the game offline either. Servers such as Hypixel need that real sign-in; nothing
  plays online without internet. Never signed in on this PC: "Offline. Connect to sign in." (fixed after
  the 2026-12-25 bug review: before, a launcher started without internet had no account and could not play.)
- **Installs:** speed and time left follow the step ("Downloading game · 4.2 MB/s · 2 min left"): the
  app counts the bytes every answer brings (`Progress.bytes`), the page averages the last 5 seconds.
  The big button says what it does (Sign in to play, Install with "First run", Play) and "Installing…"
  or "Starting…" while it works, disabled, so a second click starts nothing.
- **Accessibility:** Tab reaches Play first (the title bar comes last in the page, CSS puts it on top),
  every field shows its focus, icon-only buttons have labels, dialogs close with Esc and give focus back
  to what opened them, the status line is a live region (only new steps are announced), the progress
  blocks are a progressbar, muted text is at least 4.5:1, reduced motion stops the backdrop and animations.
