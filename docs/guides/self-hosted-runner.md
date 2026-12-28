# CI on Marc's PC (self-hosted GitHub Actions runner)

**Status: dropped (Marc, 2026-12-28).** The repository is public, so GitHub's runners are free. Kept for the record. Before: (2026-12-16: his account used 100 % of the free
Actions minutes for private repositories). Until then the manager runs build and test locally
before merging (docs/guides/manager.md, "Batch PR").

## Why

A private repository on a free account gets 2,000 Actions minutes a month. On 2026-12-16 the
manager runs used them up in one afternoon: about 70 builds of 5 to 10 minutes, plus about 160
Discord board runs (every issue label or assignment starts one and is billed as a full minute).
Jobs on a self-hosted runner cost no minutes. The other ways out: make the repository public
(Actions are free for public repositories; it goes public at the first beta anyway, issue #17),
or pay for more minutes.

## What already changed (cheaper in any case)

- `build` runs only on pull requests, not again after the merge, and not for changes to docs,
  `*.md`, `mocks/` or `data/` only. A new push to the same PR cancels the older build.
- The Discord board runs on pushes only when `docs/next.json` changes, and a burst of issue events
  collapses into one running and one waiting run.
- Every workflow's `runs-on` reads the repository variable `SBU_RUNNER` (empty = GitHub's
  `ubuntu-latest`), and steps run in bash, so the switch below is one setting.

## Steps to register (about 10 minutes, Marc)

1. GitHub: repository **Settings > Actions > Runners > New self-hosted runner**, choose Windows x64.
   It shows a download and a `config.cmd` command with a one-time token.
2. In PowerShell (not as administrator): make `C:\actions-runner`, download and unzip the runner
   there as the page shows, then run its `config.cmd --url https://github.com/Maltenn/SkyblockUltimate --token <token>`.
   Name it `marc-pc`, keep the default labels (`self-hosted`, `Windows`, `X64`), and answer **yes**
   to "run as service" so it starts with Windows.
3. The runner needs Git for Windows (bash comes with it) on its PATH; it is installed. Java and
   Node are installed per job by `setup-java` and `setup-node`.
4. GitHub: **Settings > Secrets and variables > Actions > Variables > New repository variable**:
   `SBU_RUNNER` = `self-hosted`. Every workflow now runs on the PC. To go back, delete the variable.
5. Check: open any PR (or run `build` from the Actions tab) and watch it pick up `marc-pc`.

## Care

- Jobs run on the PC with the runner service's account. Only Marc and Lucas can push to this
  private repository. Pull requests from forks never get the runner: the `runs-on` lines send them
  to GitHub's runners. Once the repository is public, Actions on GitHub's runners are free, so the
  runner is not needed at all ([going-public.md](going-public.md)).
- The PC must be on for CI to run; when it is off, jobs wait in the queue.
- `launcher.yml`, `launcher-content.yml` and `test-build.yml` stay on GitHub's runners: they run
  rarely (launcher changes, test builds by hand).
