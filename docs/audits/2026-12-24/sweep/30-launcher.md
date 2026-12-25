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
- **A launcher started without internet cannot play**, not even in single player: Minecraft tokens are never saved (on purpose). A decision, not a slip.
- **An Iris made for an older Sodium.** `manifest.mjs` always takes the newest Sodium and does not compare it with the build Iris names. Fits today; look at it before each publish.

## Second pass: merged with PR 1414 and reviewed it

Both sides kept. Our fallback now uses the saved lists without asking, as theirs does offline, and tells the reason in their plain sentences with
Details. Our own sentence shortener went, theirs does that. Nothing else of the two overlapped.

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| High (PR 1414) | With under 64 MB free, Play refused an installed game although nothing had to be downloaded | Nothing to download always fits | `disk_space_is_known_and_a_download_too_large_is_refused` |
| High (open item) | A Java update cut off halfway left two halves of a Java and the new list: no start until the network is back. A new Minecraft also overwrote the asset index the old one uses | Files that replace others wait for all of them; the last whole Java and each version's index are kept | `files_are_replaced_only_when_all_are_there`, `an_update_cut_off_halfway_leaves_the_old_game_ready` |
| Medium (PR 1414) | Our list for a new Minecraft was saved, then our server went down: "Minecraft 26.5 is not in Mojang's version list", though Mojang was up. Repair failed too | A saved list that lacks the version or Java is asked for after all | `a_new_minecraft_is_looked_up_although_our_own_list_came_from_disk` |
| Medium (open item) | Offline for over four minutes at start: the saved sign-in was never tried again. One click on Sign in ended the tries as well | Every five minutes while open; Sign in tries the saved token first | `the_saved_sign_in_is_kept_until_microsoft_refuses_it`; the wiring in `main.rs` only read |
| Low (PR 1414) | Offline at start the page said "your installed version is ready" above a button that says "Sign in to play", and kept saying Offline once back | "Offline. Connect to sign in."; gone when the connection is back | `offline without the saved sign-in is not called ready` (page) |
| Low (PR 1414) | A taken sign-in port was "Something went wrong." | Says that another program blocks it | `a taken sign-in port is named` (page) |
| Low | A launcher left open while a list for a newer launcher came out used the old list and, since PR 1414, called that "Offline" | The list from memory is gone; the saved one covers outages, Play starts what is installed and says why | Only read: `install_blocking` needs a window |

Reviewed without a fault: the retry of damaged downloads, names and URLs from lists, signature and rollback checks, the loopback's state rule, tokens
kept out of answers and Debug output, skins, Java arguments, the page's rights (nothing used the removed opener permission).

## Only live Hypixel or a real PC can settle

- Turn the network off, start the launcher, wait six minutes, turn it on: signed in within five minutes, or at once with Sign in.
- Sign in with an account that has Minecraft only through Game Pass.
- Block `cdn.modrinth.com` before an update, press Play: the game starts, and the page says why it is not updated.
- Windows user name outside the PC's code page: does Java start from `%APPDATA%`?
