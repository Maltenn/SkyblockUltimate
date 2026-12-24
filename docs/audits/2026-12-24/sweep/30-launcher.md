# Launcher sweep (2026-12-24)

Read: all of `launcher/core/src` except the profile mode in `targets.rs` (it has no button), all of `launcher/app/src`,
`ui/main.js`, `ui/index.html`, `ui/style/look.js`, `ui/style/style.js`, `tools/launcher/*.mjs` and the content workflow (read only, not run).

## Fixed

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| High | The new mod list is saved as soon as it is read, before its jars are there. With one jar's host down, or the network gone halfway, every Play failed, also later and offline, although a whole older set lay in `mods/`. docs/launcher.md §4 promises that the old set keeps working. A mod switched on without a network did the same | Play starts the last set that was put in place completely, with its own Fabric, if every jar is still whole. The page says "Playing without the update" and why. Repair and the first install still fail with the reason | `a_failed_update_starts_what_is_installed` (`own.rs`), `an update that did not arrive is told, and the game runs` (page) |
| Medium | A list for a newer launcher that also holds a word this one does not know (the planned "owner" access) was "not valid JSON" and silently ignored: the player would never learn that the launcher is too old | The schema number is read first | `the_last_good_manifest_is_used_while_the_server_is_down` (extended) |
| Low | A launcher left open kept the old mods, versions and count on the Mods page after Play or Repair had updated them | Read again after each; a failed read keeps the list | `an update during Play or Repair reaches the Mods page` |

Each test was seen failing with the old behaviour first.

## Checked against Mojang's real 26.4 files

The version file (115 libraries, rules, every placeholder in the game and Java arguments) and the Java runtime index fit what the
launcher reads. Modrinth's Iris for 26.4 asks for exactly the Sodium build that is also its newest today.

## Read without a fault

Fetching and retries, locks with two launchers open, names and paths, PKCE and the sign-in page, token storage and renewal,
Settings that are damaged, uninstalling a mod others need (Iris without Sodium), crash texts, style codes, the Look page.

## Found, not fixed

- **Game Pass (possibly high, unproven).** `auth.rs` refuses an account whose entitlement list has no Minecraft in it. As far as
  I remember from the community notes on this sign-in, Game Pass players get an empty list but do have a profile, so they would be told they
  do not own the game. I could not open that page from here. If it is true: ask for the profile first and treat "no profile" (404) with an
  empty list as "no game". The test `microsoft_errors_are_explained` fixes today's behaviour, so this is a decision.
- **Java update cut off halfway.** Mojang replaces Java inside the same folder. If the network goes in the middle, the game does not start until
  it is back. It repairs itself then.
- **Offline for more than four minutes at start.** The saved sign-in is kept but not tried again until the next launcher start; **Sign in** opens the browser.
- **An Iris made for an older Sodium.** `manifest.mjs` always takes the newest Sodium and does not compare it with the build Iris names. Fits today; look at it before each publish.

## Only live Hypixel or a real PC can settle

- Sign in with an account that has Minecraft only through Game Pass.
- Block `cdn.modrinth.com` before an update, press Play: the game starts, and the page says why it is not updated.
- Windows user name outside the PC's code page: does Java start from `%APPDATA%`?
