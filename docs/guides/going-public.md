# Going public: pre-public audit

Audit of the whole history of this repository before it becomes public (issue #17). Done
2026-12-17 on every branch, tag and pull request ref (551 commits, 3,470 file versions), plus every
issue, pull request description and comment (366 issues and PRs, 276 comments).

## Result

**Public since 2026-12-17** (Marc switched it). Actions on GitHub's runners are free from then on.

Safe to make public, after the one check in "Before you switch" below.

| Check | How | Result |
| --- | --- | --- |
| Secrets (tokens, keys, webhooks, `.env`) | gitleaks 8.21 over all refs, plus our own patterns for Discord, GitHub, AWS, Google keys, webhook URLs and private keys | None. Only `.env.example`, public keys (`data-keys.txt`) and scripts that read secrets |
| Decompiled or copied mod code | File names (`sources/`, `.class`, `.kt`, `.jar`), decompiler headers, other mods' package names | None. `docs/mods/` describes structure in our own words with two short illustrative snippets |
| Hypixel resource pack files | File names and paths in all history | No pack files. Mock pages point at `sources/hypixel-pack/` (git-ignored). Some mock PNGs (`docs/design/overhaul/mocks/r3-tooltip.png`, `r5-tooltips-*.png`, `hud.png`) show a few pack item icons as pictures, like a screenshot would |
| Fonts | Licence files | Every bundled font has its `ofl.txt` (SIL OFL) |
| Recordings | All versions of every `.jsonl` | Every player name is scrubbed (`PlayerN`), only one version of each file was ever committed |
| Private terms (time per week, money split, deal, contract) | Text search of all history, issues and comments | Not written anywhere. `meeting-agenda.md` has only the questions; `decisions.md` says these are handled privately |
| Personal details (emails, home paths, phone numbers) | Same | Commit authors use GitHub noreply addresses, with one exception that is handled privately before switching |
| Licence | COPYING, COPYING.LESSER, LICENSE-ADDONS.md, `fabric.mod.json` | Ready: LGPL-3.0-or-later with the add-on exception |
| README | | Rewritten for visitors (what it is, status, build, licence) |

## Before you switch

- Commit authors: `git log --all --format='%ae' | sort -u` must show only noreply addresses or
  ones the person agreed to show. Commits cannot be changed once the repository is public
  (GitHub keeps every pull request's commits), so settle this first.

## Things that become visible, by choice

- Plans and business thinking: `docs/client.md`, `docs/monetization.md`, `docs/meeting-agenda.md`,
  `docs/meeting-topics-2.md`, `docs/decisions-for-marc.md`, `docs/guides/marc-steps.md`. Nothing
  private in them, but competitors and players can read them.
- Discord user ids of Marc and Lucas in `tools/discord/wrangler.toml` (`USER_MAP`). They are public
  ids, not secrets.
- Old Actions logs and the test-build pre-releases. Secrets are masked in logs.

## How to switch (phone)

1. github.com/Maltenn/SkyblockUltimate > **Settings** (in the browser, "Desktop site" if the app
   hides it) > **General** > scroll to **Danger Zone** > **Change visibility** > **Make public**.
2. Confirm the warnings and type the repository name.
3. Then **Settings > Actions > General > Approval for running fork pull request workflows from
   contributors**: choose **Require approval for all external contributors**.

`SkyblockUltimate-Data` is already public; the mod downloads its releases.

## After the switch

- Actions minutes are free on GitHub's runners for public repositories, so the self-hosted runner
  ([self-hosted-runner.md](self-hosted-runner.md)) is not needed. If it is registered anyway, pull
  requests from forks still run on GitHub's runners (the `runs-on` lines check for a fork).
- Re-run the audit before each release: `gitleaks git --log-opts="--all"` and the checks above.
