# The data repository (SkyblockUltimate-Data)

Live game data that changes faster than the mod is released: text pattern overrides, island
info, the kill switch and notices. The mod reads it at startup and refreshes it while playing.
It is **data only**: nothing in it can deliver or run code, switch a feature on, change a
player's settings, add a network host or make the client do anything toward the server
(architecture §7.3, §9). This file is the design; the repository's own
[README](https://github.com/Maltenn/SkyblockUltimate-Data#readme) is the how-to for editing data.

## Where it lives

GitHub repository `Maltenn/SkyblockUltimate-Data` (private; created 2026-12-14, `v1dd7` invited).
Its `main` was split from `data-repo/` of this repository, and the first signed release
`data-1` is published (signature checked against the key in `data-keys.txt`). The signing key's
private half exists only in that repository's `SBU_DATA_SIGNING_KEY` secret; the local file was
deleted after use, so rotating means a new key pair (several keys may be listed). From now on
edit data there. This repository keeps only `data/`, a copy of the latest release that is built
into the jar; refresh it with `node tools/sync-data.mjs` (checks the signature) before a mod
release and commit it.
Still to do: branch protection on `main` (needs the repository to be public, or a paid plan,
while it is private) and making it public before the first release.

## Layout

```
datasets/<name>/v<schema>/*.json   the data; several files per data set are merged
schemas/<name>.v<schema>.schema.json   JSON Schema for each data set version
schemas/index.v1.schema.json       the published index
tools/validate.mjs                 schema + cross-file checks (unique ids, version ranges)
tools/CheckPatterns.java           compiles and tests every pattern with Java's regex engine
tools/build.mjs                    packs and signs a release
tools/keygen.mjs                   creates the signing key pair (once)
.github/workflows/validate.yml     every pull request
.github/workflows/publish.yml      every push to main: build, sign, release
```

## Data sets (schema version 1)

| Data set | What | Seed content |
| --- | --- | --- |
| `islands` | Island id, name, Mod API mode strings, sidebar area names, `/warp` target, whether confirmed in a recording | 24 islands; modes from Skyblocker's public list, Hub areas from the wiki (docs/game). All `confirmed: false` until a live `/sbu record` |
| `patterns` | Replacement regex for a pattern key the mod declares in code, with the named groups it keeps and new examples it must match, per mod-version range | empty |
| `killswitch` | Switch off a feature or a pattern (an id, or a prefix like `dungeons.*`) for a mod-version range, with a reason shown to players | empty |
| `notices` | Short plain-text notice (info, warning, critical) per version range, with an optional expiry date. No links, no formatting | empty |
| `releases` *(optional)* | [Published mod versions](#mod-updates), channel, compatible Minecraft versions, date, summary and important fixes | empty until the first release is listed |

| `menus` *(optional, read by the mod since the menu look, not in the repository yet)* | Confirmed SkyBlock menu layouts for design-language.md 9.5: `{"type": "skyblock_menu", "layout": "buttons" \| "storage", "filler": [0, 1, ...]}` (type as `Menu.type()`, slots 0 to 53). Only listed menus hide their filler panes (and only when the slot really holds a blank-named pane) or drop their button wells. A release without the data set is not a problem: no menu is confirmed and every slot is drawn as sent | none yet; to add: the 20 most-opened menus from recordings |
| `ways` *(optional, read by the mod, not in the repository yet)* | [Corrections to the ways](#ways) that come with the mod | none yet |
| `packs` *(optional, read by the mod, not in the repository yet)* | [Setups for the Featured page](#packs) of `/sbu pack` | none yet; the mod shows its samples |

Later candidates, each only when a feature needs it: menu layouts, item constants, waypoint sets,
event calendar constants.

### Packs

A featured setup is what `/sbu pack` makes, as readable JSON, so that a change shows in review:

```json
{"schema": 1, "packs": [{"id": "farming_day", "name": "Farming day", "by": "Skyblock Ultimate", "activity": "Farming",
  "updated": "2026-12-25", "partner": false, "modVersions": {"since": "0.1.0"},
  "pack": {"settings": {"garden.quiet.enabled": true}, "look": "SBU1-...", "hud": {"base": {}},
           "widgets": [], "rules": [], "places": {}}}]}
```

- `id` is the word after `/sbu pack` (small letters, digits, `_`; not `import` or `featured`). `name` up to 32 characters, `by` and `activity` up to 24, no links.
- `pack` is the content of a code from **Copy code** (gunzip what follows `SBU-PACK1:`, base64url). Leave parts out that it does not need. 64 KB each, 40 packs.
- `updated` moves when the pack changes: whoever took it then sees "Updated". Nothing changes by itself.
- `partner` is true when its maker gets something from us for it. Never use somebody's name or setup before they sent it.
- One pack that cannot be read keeps the whole data set at its last good copy. A setting that a version does not know is only left out.
- The samples of the mod have the same form: `core/src/main/resources/skyblockultimate/packs/samples.json`. They show only while no pack here fits.
- Still to do in the data repository: a schema for it.

### Ways

When Hypixel moves a bridge or opens a new path, the ways in the jar (`tools/world/build_ways.py`) are wrong until the next
mod release. An entry in `ways` corrects them at the next data release, also for players who are on that island:

```json
{"schema": 1, "ways": [{"id": "hub.old_bridge", "island": "hub", "modVersions": {"until": "0.3.0"},
  "close": [{"from": [-40, 68, 12], "to": [-36, 74, 30]}],
  "add": [{"points": [[-44, 70, 9], [-44, 70, 34], [-31, 71, 34]]},
          {"kind": "leap", "points": [[-31, 71, 34], [80, 90, 12]]}]}]}
```

- `close`: boxes of blocks, low corner first. Every step of the jar's file that passes through one is gone. Heights are where
  the feet are.
- `add`: new ways as blocks at foot height, at most 64 blocks from one point to the next. A point within 1.5 blocks of a place
  that the file knows becomes that place, so start and end a new way on the old ones. `kind` is `walk` (default),
  `one_way` (only in this order, such as a drop) or `leap` (a launch pad).
- Set `modVersions.until` to the release whose jar has the corrected file. At most 200 entries.

What a player walked on their own is kept apart and is never changed by this. The data repository needs a schema
(`schemas/ways.v1.schema.json`) before the first entry.

## Versioning

- **Per data set.** Each data set has its own schema version, as the folder `v<N>`. Adding an
  optional field is allowed within a version (older mods ignore unknown fields). Anything that
  changes meaning or removes a field is a new version in a new folder.
- **Old mods keep working.** When `v2` arrives, `v1` stays in the repository and is maintained in
  parallel until the last mod release that reads only `v1` is out of support. The mod declares
  what it reads (`GameDataParser.SUPPORTED`) and takes the newest it understands.
- **Per entry**, `modVersions` (`since` inclusive, `until` exclusive) targets mod releases, for
  example a kill switch for one broken release.

### Which mods an entry is for

`modVersions` in the kill switch, the notices and the pattern overrides (`VersionRange`, `ModVersionTest`):

- **An end without suffix** stands before all pre-releases of its number, as it always did. `since 0.1.0` starts with the
  first `0.1.0-alpha`; `until 0.1.0` leaves every `0.1.0-alpha` out.
- **An end with suffix** is compared in SemVer order: `alpha.2`, `alpha.10`, `beta.1`, then `0.1.0` itself.
  Development builds (`0.1.0-SNAPSHOT`) come before `alpha`. A suffix that is not SemVer (`alpha.05`, `my_build`)
  or an empty range (`since 0.1.0-alpha.3 until 0.1.0`) makes the mod refuse the data set. What follows a `+` is ignored.

| To reach | Write |
| --- | --- |
| every mod below the fixed alpha 7 | `until 0.1.0-alpha.7` |
| alpha 7 and all later ones | `since 0.1.0-alpha.7` |
| all of 0.1.0, alphas included | `since 0.1.0`, `until 0.1.1` |

**Alphas from before this rule** ignore the suffix: each takes itself for `0.1.0`, and each end of a range too. So for them

- `until 0.1.0-alpha.7` alone reaches none of them; `since 0.1.0-alpha.7` alone reaches all of them.
- A range whose two ends have the same number (`since 0.1.0-alpha.3 until 0.1.0-alpha.5`, `since 0.1.0 until
  0.1.0-alpha.5`) counts as broken. They then refuse the **whole data set** and keep the copy they had; after a restart
  that is the one in their jar, so every other kill, notice or override in that file is gone for them too. The data
  repository must not publish such a range while those alphas are in use.
- `since 0.1.0-zzz`, `until 0.1.1` reaches all of them and no newer alpha, beta or rc (they sort below `zzz`).
  It also reaches the final 0.1.0, so remove it before that comes out. Together with `until 0.1.0-alpha.7`
  as a second entry, every broken alpha is covered.

Two overrides of one key must not overlap by either reading: with suffixes, and by the numbers alone.

## Publishing

On every push to `main` that touches data, the publish workflow validates, then builds:

- `bundle.json.gz`: all data files packed as `{format, sequence, files: {path: content}}`
- `index.json`: sequence, commit, SHA-256 and size of the bundle, data set versions
- `index.json.sig`: Ed25519 signature of the exact bytes of `index.json`

and creates the GitHub release `data-<sequence>`, marked latest. The sequence is the number of
commits on `main`, so it only grows (never force-push `main`).

## How the mod loads it (core/data)

1. **Startup** (`DataRepoClient.start`): the copy in the jar (`BundledData`, built from `data/`
   by `:core:generateBundledData`, with `data/sequence.txt` as its release number), replaced by the cached download from
   `.minecraft/skyblockultimate/data/` if that is newer and still verifies.
2. **Refresh** (`DataRepoClient.refresh`, on the IO worker; at startup, then every 10 minutes): fetch `releases/latest/download/index.json` with its ETag. Only if its sequence is
   higher than the data in use: fetch the signature and the bundle from that exact release, check
   the signature against the keys built into the mod, the bundle's SHA-256 and size against the
   index, unpack with a 4 MiB limit, parse. Then write the cache (index last) and hand out the
   new `GameData`.
3. **Per data set**, a file that fails parsing or a schema version the mod cannot read keeps that
   data set's previous copy; the others still update. Problems go to the debug report. The release before the
   bad one is then kept beside the new one (`whole-*`), so the previous copy is still there after a restart.
4. **Apply on the client thread**: `GameData.directivesFor(modVersion, today)` gives the kill
   switch entries, pattern overrides and notices for this version.
   - Kill switch: `KillSwitchApplier.apply(...)` overrides `<feature>.enabled` to off in memory
     (the kernel's settings overrides), then `FeatureManager.refresh()`. The user's own setting
     is never written.
   - Patterns: `GameSession.setPatternOverrides(overrides, directives::isPatternKilled)`, one call
     for chat (`ChatDispatcher.setRemote`) and the game-state readers (sidebar, tab list, menus,
     profile; docs/game-state.md). An override is used only if it matches its examples and keeps
     the declared named groups; otherwise the built-in pattern stays and the rejection is reported.
     A killed pattern is not matched at all.
   - Notices: chat once per session, warnings pinned on the HUD (see "Notices in the game").

**In the game** (`SkyblockUltimateClient.startData`): `DataService` runs steps 1-4. It starts at
mod init, refreshes on the IO thread every 10 minutes, and applies results on the client thread
in `tick()`. `/sbu status` shows the
data line (release, origin, kills, overrides, last check). The cache is
`.minecraft/skyblockultimate/data/`. Downloads fail with HTTP 404 while the data repository is
private (players have no credentials), so the bundled copy is used until it is public. For
development against a local unsigned build: `-Dsbu.data.allowUnsigned=true` (only when no key is
built in).

## Notices in the game

Each notice that applies to this mod version is announced once per session in chat (colour by
severity). Warning and critical notices also stay on screen as the HUD panel `sbu.data_notices`
(top centre, movable in the HUD editor) until the player runs `/sbu notices clear`.
`/sbu notices` lists every current notice. Dismissed ids are kept in
`config/skyblockultimate/dismissed_notices.json`, so a dismissed notice stays quiet in later
sessions: to say something new, publish it under a new id. Logic: `core/data/NoticeBoard`;
drawing and storage: `platform/NoticeHost`.

## Mod updates

The default-on `sbu.update_check` reads `datasets/releases/v1/*.json`. A missing data set
means no release info and no notification. An invalid file keeps the last good list and
reports a problem. Across all files, list at most 100 releases and use each version once.

| Field | Schema 1 |
| --- | --- |
| `version` | SemVer, e.g. `0.3.0-beta.11`, at most 64 characters. Optional leading `v`, up to 10 pre-release identifiers and 9 digits per numeric identifier. Build metadata does not affect precedence. |
| `channel` | `stable` or `beta`, case-insensitive. |
| `minecraft` | 1 to 20 version strings, each with two or three dot-separated numbers of 1 to 3 digits, e.g. `["26.4"]`. |
| `date` | ISO release date, e.g. `2026-12-20`. |
| `summary` | Optional plain text, 1 to 120 characters, e.g. `Garden and dungeon fixes`. No links, control characters or formatting codes. |
| `important` | Optional boolean, default false. Flag security, rules or crash fixes. |
| `changes` | Optional list of up to 40 plain lines, each 1 to 160 characters, e.g. `Garden: visitors show their profit`. No links, control characters or formatting codes. |

Stable sees stable releases only. Beta includes both channels. The default `auto` follows
the installed build, including beta for pre-releases and snapshots. The newest compatible
update wins. A skipped important fix still flags the update and adds a six-second alert.
If only incompatible updates exist, the message names the Minecraft version needed.

After 15 seconds on SkyBlock the mod offers a local link once per version per session.
In `/sbu settings`, disable `other_minecraft` to suppress incompatible notices or `chat` to
silence all automatic notices while keeping values and rules. Development clients suppress
both automatic notices and triggers. Check `/sbu status` or `/sbu update` anytime. The latter
also offers the release page when an update exists. No URLs in data: links are built into
the mod. The GitHub release page uses the game's link confirmation on click. The mod
never downloads or installs updates. The launcher owns installs.

**Publishing later.** The manager will add the schema below and the first entry to the
data repository. For each published mod release, add its entry and publish signed data.
One release step should also put the same version in the launcher's stable or beta manifest.
The launcher does not read this list yet. The Modrinth link awaits a project. Skipping a version
is outside this feature.

**What's new.** `/sbu update notes` opens every listed version with its summary and changes, on the one you
run. Betas are listed for players who follow them or run one. After an update one chat line names the new
version and its first line, once, about 15 seconds after joining SkyBlock. It waits for notes that are
published later than the build, says nothing without any, and nothing on a first install or after going back
to an older version (`whats_new`, on). `last_run` in the settings file is how the mod knows.

**Live check pending.** Once the data repository is public and lists a release, run an older
build and join SkyBlock. Confirm one delayed notice, the game's confirmation screen on
click, matching state in both commands and an immediate result change when switching
channels in `/sbu settings` with a newer beta listed.

Proposed `schemas/releases.v1.schema.json` for the data repository. Its validator must
also check normalized version uniqueness and the total entry limit across files.

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "object",
  "required": ["schema", "releases"],
  "properties": {
    "schema": { "const": 1 },
    "releases": {
      "type": "array",
      "maxItems": 100,
      "items": {
        "type": "object",
        "required": ["version", "channel", "minecraft", "date"],
        "properties": {
          "version": {
            "type": "string",
            "maxLength": 64,
            "pattern": "^v?(?:0|[1-9][0-9]{0,8})(?:\\.(?:0|[1-9][0-9]{0,8})){2}(?:-(?:(?:0|[1-9][0-9]{0,8})|[0-9]*[A-Za-z-][A-Za-z0-9-]*)(?:\\.(?:(?:0|[1-9][0-9]{0,8})|[0-9]*[A-Za-z-][A-Za-z0-9-]*)){0,9})?(?:\\+(?:[0-9]{1,9}|[0-9]*[A-Za-z-][A-Za-z0-9-]*)(?:\\.(?:[0-9]{1,9}|[0-9]*[A-Za-z-][A-Za-z0-9-]*))*)?$"
          },
          "channel": { "type": "string", "pattern": "^([Ss][Tt][Aa][Bb][Ll][Ee]|[Bb][Ee][Tt][Aa])$" },
          "minecraft": {
            "type": "array",
            "minItems": 1,
            "maxItems": 20,
            "items": { "type": "string", "pattern": "^[0-9]{1,3}(\\.[0-9]{1,3}){1,2}$" }
          },
          "date": { "type": "string", "format": "date" },
          "summary": {
            "type": "string",
            "minLength": 1,
            "maxLength": 120,
            "pattern": "^[^\\u0000-\\u001f\\u00a7]+$",
            "not": { "pattern": "://|\\b[Ww]{3}\\.|\\b[A-Za-z0-9-]+\\.[A-Za-z]{2,}\\b" }
          },
          "important": { "type": "boolean", "default": false },
          "changes": {
            "type": "array",
            "maxItems": 40,
            "items": {
              "type": "string",
              "minLength": 1,
              "maxLength": 160,
              "pattern": "^[^\\u0000-\\u001f\\u00a7]+$",
              "not": { "pattern": "://|\\b[Ww]{3}\\.|\\b[A-Za-z0-9-]+\\.[A-Za-z]{2,}\\b" }
            }
          }
        }
      }
    }
  }
}
```

## Integrity

- The update check reads the verified release and adds no request or network host.
- **HTTPS** to GitHub only. `HttpDataFetcher` allows `github.com`,
  `objects.githubusercontent.com` and `release-assets.githubusercontent.com`, checked before every
  request, redirects included, with timeouts and size limits.
- **Signature**: Ed25519 (in the JDK, no library). The public key is built into the mod
  (`core/src/main/resources/skyblockultimate/data-keys.txt`); several keys may be listed so a
  key can be rotated without breaking older releases. The private key lives only in the data
  repository's Actions secret. This protects against a swapped release asset or a compromised
  download path. It does not protect against someone who can change the publish workflow itself,
  which is why the data can do so little (§7.3) and why `main` should be branch-protected.
- **No key, no download.** A mod without a built-in key uses its bundled data only. A dev flag
  (`Config.allowUnsigned`) exists for testing against a local build.
- **Rollback protection**: an index with a lower sequence than the data in use is ignored.
- **Bounded input**: sizes, entry counts, string lengths and regex length are capped; text shown
  to players cannot contain colour codes or control characters. Entries per data set, all files
  together: 500 islands, 5000 pattern overrides, 2000 kill switch entries, 50 notices, 500 menus, 100 releases.
  One more and the data set keeps its previous copy.
- **Slow expressions**: an override that reads millions of characters on its own examples, with one character repeated 60 times,
  is refused (`SlowExpressions`): a match runs on the client thread and cannot be stopped. All the mod's own
  patterns pass (`SlowPatternsTest`), so a fix written from one of them does too.

## Signing key (done 2026-12-14; for a new key)

1. In the data repository, on your PC: `npm ci`, then `node tools/keygen.mjs`.
2. Copy the content of `sbu-data-signing.key` into the repository secret
   `SBU_DATA_SIGNING_KEY` (Settings, Secrets and variables, Actions). Then keep the file in a
   password manager or delete it. Never commit it (it is git-ignored).
3. Put the printed public key on its own line in
   `core/src/main/resources/skyblockultimate/data-keys.txt` of the mod and commit that.

## Splitting it out (done 2026-12-14)

The repository was created from `data-repo/` of this repository with `git subtree split`. The
folder and its CI workflow were then removed here and replaced by `data/` and
`tools/sync-data.mjs`.

## Decisions taken here

- GitHub Releases as the delivery channel: free, versioned, every release kept for rollback, no
  server of ours (architecture §10.7).
- One gzipped JSON bundle instead of a zip: deterministic, and both ends need only the standard
  library.
- Validation twice on purpose: JSON Schema in the data repository for authors (editors show errors
  while typing), and hand-written checks in the mod, which never trusts that CI ran. Regex is
  checked with Java in both places because JavaScript's engine differs.
- Pattern overrides carry their own examples, because a wording change makes the declared
  examples wrong; they must keep the declared named groups.
