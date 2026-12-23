# Launcher core and app: bug hunt (2026-12-23)

Read whole, for the first time: `launcher/core/src/*.rs`, `launcher/app/src/*.rs`, the tests and `manifest_tool.rs`.
`launcher/ui/main.js` was read only to follow the calls. Core tests went from 44 to 70 (71 on Windows), app tests from 2 to 7.
They pass on Linux and as Windows programs under wine (real Windows rules for locked files and renames).

## Fixed

| Severity | Where | Was | Now |
| --- | --- | --- | --- |
| High | `mojang.rs` downloads | Temporary files dropped the extension: `bin/java.exe` and `bin/java.dll` both used `java.part` and are fetched at the same time. The first install on Windows could fail at random (reproduced) | Whole name plus `.part` |
| High | `fetch.rs` | 120 seconds for a whole download, shared by 12 at once: Java's and the game's large files never finished on a slow line | No total limit; 30 seconds of silence end it |
| High | `main.rs` play | The game token (about a day) was never renewed: a launcher left open started a game that Hypixel refuses | Renewed before Play when it would not last six hours |
| High | `main.rs` restore | Any 4xx (429 from a busy Mojang too), a strange answer or a full Xbox error deleted the saved sign-in | Only Microsoft's `invalid_grant` or `interaction_required` does; outages are retried for four minutes |
| High | `loopback.rs` | A connection the browser opens ahead and never uses, or any request with a wrong `state`, ended the sign-in | Ignored; each connection is read on its own |
| High | `targets.rs` | A damaged `launcher_profiles.json` was replaced by an empty one: all the player's profiles gone (profile mode, no button today) | Left alone, with a message |
| High | `main.rs`, `own.rs` | Launcher closed (or "Close" on Play) and opened again, or opened twice: Play changed the mods under the running game and started a second one | `game.lock`, held by the game itself |
| Medium | `own.rs`, `main.rs` | An installed game did not start while GitHub, Fabric or Mojang's lists were down | Saved copies, checked again |
| Medium | `main.rs` install | The mod list was fetched once per launcher start, not before every Play as designed | Every Play asks |
| Medium | `main.rs` sign-in | A second click after closing the tab: "address in use" for up to five minutes | Same page again, five more minutes |
| Medium | `fetch.rs` | One dropped connection among thousands of files ended the install | Two more tries for GET; sign-in steps are never sent twice |
| Medium | `instance.rs` | Damaged `managed.json`, or a launcher killed during the move: our old jars were taken for the player's and stayed beside the new ones | Copy of the list; written before the move |
| Medium | `instance.rs` | A failed move left a mix of old and new jars and `.part` files | New jars and `.part` files go, the old set stays |
| Medium | `instance.rs` | A jar that could not be removed (in use) lost the record of everything just installed | Recorded; the rest goes at the next try |
| Medium | `crash.rs` | Pressing **Stop** said "Crashed (exit code 1)" (Windows); a normal quit after a harmless mixin warning said "Crashed" | Neither is a crash |
| Medium | `main.rs`, `own.rs` | One character outside UTF-8 in `game.log` (Java writes the PC's code page) and the cause of a crash was lost | Read anyway |
| Medium | `main.rs` settings | One value an older launcher does not know, or a byte order mark from Notepad, reset all settings | Only that value; a damaged file is kept aside |
| Medium | `files.rs` `write_atomic` | Not flushed: a power cut can leave an empty file after the rename. A virus scanner holding the file made it fail | Flushed first; the rename is retried on Windows |
| Low | `secrets.rs` | A token over 1280 characters does not fit one Windows entry, and that error was dropped: sign in at every start | Split over entries |
| Low | `instance.rs` | A release that only changes the case of a file name removed the jar it had just adopted (Windows) | One file |
| Low | `instance.rs`, `mojang.rs`, `own.rs` | Names in a damaged `managed.json`, asset hashes and Java paths with `\` or `C:` could point outside their folder; a non-ASCII hash crashed | Refused |
| Low | `targets.rs` | Our own profile's name, icon, window size and Java were reset at each install; keys for Prism went into the wrong section when `[General]` is not the last one; components added in Prism were dropped; a non-UTF-8 `instance.cfg` was overwritten | Kept |
| Low | `main.rs` player head | An error page could be saved as the skin and hide the head for good | Only PNGs are kept |
| Low | `main.rs` play | With "Close" the launcher left after four seconds even when the game had already crashed | Stays and says why |
| Low | `launch.rs` | `--class-path=x` and `--module-path=x` slipped past the check of Java arguments | Refused like the other spelling |
| Low | messages | Raw URLs, HTTP codes, `os error 32`, Xbox JSON | Short sentences that say what to do; Java that does not start and too little memory are explained |

## Checked, nothing to fix

- Signature, key rotation, schema and serial checks of the manifest; `requires` sets; the module token goes only to
  entries that need it, and ureq drops it when redirected.
- Truncated and wrong files: size and SHA-512 or SHA-1 before anything moves; a half-installed Java is completed at the next start.
- Secrets: the token is replaced in `game.log`, `Account` hides it in debug output, only the refresh token is stored, and errors name only the server.
- PKCE and `state`, the callback page (shows nothing from the request), child account, no Xbox profile, no game, no Minecraft profile.
- Nothing is unpacked: there is no zip or jar extraction, so no path traversal through archives.
- `style.rs`; the offline UUID; Mojang's rules; merging Fabric into Minecraft.

## For the page (`launcher/ui`)

- `overview` now has `running` (true while the game this launcher started runs). After a reload of the page (F5) the
  button shows Play instead of Stop; it can start from this value.
- `loadContent` shows "Nothing published yet" for **every** error, also with no internet. The error text is now fit to show.
- Conflicts ("file in the way") are shown only after the first install, not after Play or Repair.

## Needs a live check or a decision

- **User names outside the PC's code page** (for example `Łukasz` on a German Windows): Java's own starter
  reads its command line and folder in that code page and may not start from `%APPDATA%`. Needs a test on a real Windows; the usual
  way out is a second place for the files without such characters. Names like `Jörg` on a German Windows are fine.
- **Stop** ends Java at once, so what the mod had not saved yet is lost. Asking the window to close first is kinder; it needs a test on Windows.
- The crash texts are still from memory of Fabric's and HotSpot's wording (docs/launcher.md §3).
- Not tested for real: Microsoft sign-in, the Windows Credential Manager, a full download from Mojang, `javaw.exe`
  holding `game.lock` (tested with another program).
- `channel` cannot be changed in the launcher today. When it can, `last_serial` must be kept per channel: a serial is a
  time, so going from `beta` back to `stable` would be refused as a rollback.
- Iris needs Sodium, but the published list has no `requires` for it (`tools/launcher/manifest.mjs`): Iris on and Sodium
  off stops the game with "Mods don't fit together".
