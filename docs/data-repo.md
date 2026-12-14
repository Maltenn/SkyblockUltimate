# The data repository (SkyblockUltimate-Data)

Live game data that changes faster than the mod is released: text pattern overrides, island
info, the kill switch and notices. The mod reads it at startup and refreshes it while playing.
It is **data only**: nothing in it can deliver or run code, switch a feature on, change a
player's settings, add a network host or make the client do anything toward the server
(architecture §7.3, §9). This file is the design; the repository's own
[README](../data-repo/README.md) is the how-to for editing data.

## Where it lives

GitHub repository `Maltenn/SkyblockUltimate-Data` (private; created 2026-12-14, `v1dd7` invited).
Its `main` was split from `data-repo/` of this repository, and the first signed release
`data-1` is published (signature checked against the key in `data-keys.txt`). The signing key's
private half exists only in that repository's `SBU_DATA_SIGNING_KEY` secret; the local file was
deleted after use, so rotating means a new key pair (several keys may be listed). From now on
edit data there; `data-repo/` here is still the bundled snapshot until a sync script replaces it.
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

Later candidates, each only when a feature needs it: menu layouts, item constants, waypoint sets,
event calendar constants, packs (architecture §8.1).

## Versioning

- **Per data set.** Each data set has its own schema version, as the folder `v<N>`. Adding an
  optional field is allowed within a version (older mods ignore unknown fields). Anything that
  changes meaning or removes a field is a new version in a new folder.
- **Old mods keep working.** When `v2` arrives, `v1` stays in the repository and is maintained in
  parallel until the last mod release that reads only `v1` is out of support. The mod declares
  what it reads (`GameDataParser.SUPPORTED`) and takes the newest it understands.
- **Per entry**, `modVersions` (`since` inclusive, `until` exclusive) targets mod releases, for
  example a kill switch for one broken release.

## Publishing

On every push to `main` that touches data, the publish workflow validates, then builds:

- `bundle.json.gz`: all data files packed as `{format, sequence, files: {path: content}}`
- `index.json`: sequence, commit, SHA-256 and size of the bundle, data set versions
- `index.json.sig`: Ed25519 signature of the exact bytes of `index.json`

and creates the GitHub release `data-<sequence>`, marked latest. The sequence is the number of
commits on `main`, so it only grows (never force-push `main`).

## How the mod loads it (core/data)

1. **Startup** (`DataRepoClient.start`): the copy in the jar (`BundledData`, built from the data
   files by `:core:generateBundledData`), replaced by the cached download from
   `.minecraft/skyblockultimate/data/` if that is newer and still verifies.
2. **Refresh** (`DataRepoClient.refresh`, on a background worker; plan: at startup, then every
   10 minutes): fetch `releases/latest/download/index.json` with its ETag. Only if its sequence is
   higher than the data in use: fetch the signature and the bundle from that exact release, check
   the signature against the keys built into the mod, the bundle's SHA-256 and size against the
   index, unpack with a 4 MiB limit, parse. Then write the cache (index last) and hand out the
   new `GameData`.
3. **Per data set**, a file that fails parsing or a schema version the mod cannot read keeps that
   data set's previous copy; the others still update. Problems go to the debug report.
4. **Apply on the client thread**: `GameData.directivesFor(modVersion, today)` gives the kill
   switch entries, pattern overrides and notices for this version.
   - Kill switch: `KillSwitchApplier.apply(...)` overrides `<feature>.enabled` to off in memory
     (the kernel's settings overrides), then `FeatureManager.refresh()`. The user's own setting
     is never written.
   - Patterns: `ChatDispatcher.setRemote(overrides, directives::isPatternKilled)`. An override is
     used only if it matches its examples and keeps the declared named groups; otherwise the
     built-in pattern stays and the rejection is reported. A killed pattern is not matched at all.
   - The game-state readers (pull request 5) apply overrides through
     `GameSession.setPatternOverrides`; that takes regex only today and should take
     `PatternOverride` (regex + new examples) so a wording change can ship its new examples.
   - Notices: shown in the settings screen and once per session in chat (UI not built yet).

Not wired into the platform yet: creating the client at startup, the refresh timer, and the calls
above. That belongs with the platform wiring work (architecture §14 step 7).

## Integrity

- **HTTPS** to GitHub only. `HttpDataFetcher` allows `github.com`,
  `objects.githubusercontent.com` and `release-assets.githubusercontent.com`, checked on the final
  host after redirects, with timeouts and size limits.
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
  to players cannot contain colour codes or control characters.

## Signing key (Marc, once)

1. In the data repository, on your PC: `npm ci`, then `node tools/keygen.mjs`.
2. Copy the content of `sbu-data-signing.key` into the repository secret
   `SBU_DATA_SIGNING_KEY` (Settings, Secrets and variables, Actions). Then keep the file in a
   password manager or delete it. Never commit it (it is git-ignored).
3. Put the printed public key on its own line in
   `core/src/main/resources/skyblockultimate/data-keys.txt` of the mod and commit that.

## Splitting it out (Marc, once)

1. Create the empty private repository `Maltenn/SkyblockUltimate-Data` on GitHub and invite
   `v1dd7`.
2. From this repository: `git subtree split --prefix data-repo -b data-repo-split`, then
   `git push https://github.com/Maltenn/SkyblockUltimate-Data.git data-repo-split:main`.
3. Add the signing key (above), and protect `main` (pull requests only, validate check required).
4. Here, keep `data-repo/datasets` as the bundled snapshot or replace it with a sync script
   (follow-up), and remove `.github/workflows/data.yml`.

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
