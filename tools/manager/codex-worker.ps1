<#
.SYNOPSIS
  Runs one Codex worker on one feature chunk, in its own git worktree, and records the result.

.DESCRIPTION
  Used by the manager runs (docs/guides/manager.md). Creates the worktree G:\sbu-manager\wt\<Id> on a new
  branch codex/<Id> from origin/main, runs `codex exec` there with write access and network (for
  Gradle), and writes everything to G:\sbu-manager\workers\<Id>\:
    prompt.md   the brief given to Codex
    status.json state: running | finished (with exit code and times)
    result.md   Codex's final message
    log.txt / err.txt  full output
  Start it detached so it outlives the manager session:
    Start-Process powershell -WindowStyle Hidden -ArgumentList '-NoProfile','-File',
      'G:\SkyblockUltimate\tools\manager\codex-worker.ps1','-Id','fish-bite-timer','-PromptFile','<brief.md>'
  Codex never pushes, opens PRs or merges: the next manager run reviews the branch and does that.

.PARAMETER Id         Parity id from docs/parity.md (kebab-case). Names the worktree and branch.
.PARAMETER PromptFile The brief for Codex (markdown).
.PARAMETER Model      Optional Codex model; default comes from ~\.codex\config.toml.
.PARAMETER PrepareOnly Make the worktree and full-prompt.md, mark the worker state "claude" and stop
                      without starting Codex: the manager hands the prompt to a Claude worker instead
                      (docs/guides/manager.md, step 5, when Codex usage runs out).
#>
param(
  [Parameter(Mandatory)][string]$Id,
  [Parameter(Mandatory)][string]$PromptFile,
  [string]$Model = "",
  [switch]$PrepareOnly,
  [string]$Repo = "G:\SkyblockUltimate",
  [string]$Home_ = "G:\sbu-manager"
)
$ErrorActionPreference = "Stop"
if ($Id -notmatch '^[a-z0-9][a-z0-9-]{1,60}$') { throw "bad id: $Id" }

$dir = Join-Path $Home_ "workers\$Id"
New-Item -ItemType Directory -Force $dir | Out-Null
$wt = Join-Path $Home_ "wt\$Id"  # deep path: top-level G:\ folders are protected from removal
$branch = "codex/$Id"
$statusFile = Join-Path $dir "status.json"

function Write-Status($obj) { $obj | ConvertTo-Json -Depth 4 | Set-Content -Encoding utf8 $statusFile }

$started = (Get-Date).ToString("o")
Write-Status @{ id = $Id; state = "starting"; pid = $PID; worktree = $wt; branch = $branch; started = $started }

try {
  # Fresh worktree from origin/main (reuse it if a previous attempt left one, to keep its work).
  git -C $Repo fetch origin main --quiet
  if (-not (Test-Path $wt)) {
    $exists = git -C $Repo branch --list $branch
    if ($exists) { git -C $Repo worktree add $wt $branch --quiet }
    else { git -C $Repo worktree add -b $branch $wt origin/main --quiet }
  }

  Copy-Item $PromptFile (Join-Path $dir "prompt.md") -Force
  $brief = Get-Content -Raw -Encoding UTF8 $PromptFile
  $preamble = @"
You are a worker on Skyblock Ultimate, a Hypixel SkyBlock client mod. Read AGENTS.md and
CLAUDE.md in this folder first, then docs/architecture.md before writing code.
You are in a git worktree on branch $branch. Rules for this run:
- Do the job below completely: code, unit tests, and the docs it touches (docs/<area>.md, and
  docs/better-than.md if the verdict changes). Do not edit docs/parity.md: the manager owns it.
- Commit to this branch in small commits with clear messages. Do NOT push, open PRs, merge,
  touch GitHub issues, or run tools/todo.mjs: the manager does that after review.
- Build and test: on Windows use ``.\gradlew.bat`` with
  -Dorg.gradle.java.home=G:\sbu-manager\jdk25 (JAVA_HOME is already set to it)
  Prefer ``:features:<area>:build`` or ``build -PskipPlatform``; warnings are errors. Fix what fails.
- Features use ``api`` only and never import Minecraft (net.minecraft) or Fabric. If you need
  something from the game that api does not offer, add it to api/platform following the
  existing patterns, or stop and say so in your final message.
- Other mods' code for study (read only, not in this worktree): G:\SkyblockUltimate\sources\ (SkyHanni-9.8.0, Skyblocker-main, SBO-dev, vanilla-26.4). Study only. Never copy their code into ours; SkyHanni is
  ideas only. Re-implement in our own design, and make it better than theirs.
- GAME TEXT COMES FROM A PROVEN SOURCE (Marc, 2026-12-17, after a live playtest found broken
  features). Before writing any pattern for chat, action bar, sidebar, tab list, menu titles,
  lore or name tags, find the same text in the reference mods (their patterns, the example
  strings next to them, their tests): those mods run on the live server every day. Use their
  example strings as our pattern examples and write the regex yourself so it matches all of
  them, including every variant they handle (number formats with commas, k/M, colour codes,
  plural forms, alternative quest lines such as XP-based progress). Register it in the pattern
  catalogue (domain PatternCatalog) with a key, Confidence.OBSERVED and source
  "<Mod> <file or pattern key>", never as a feature-local Pattern.compile for game text. Only
  if no reference mod reads that text: Confidence.UNVERIFIED with source "no reference", and
  say so in your final message. Also copy their edge cases into tests (what they special-case,
  you test).
- Input handling (key binds, text fields, signs, clicks in screens, chat input) must be covered
  by the client game test in platform (:platform:runClientGameTest); add or extend a test there
  and say so, but do not run it yourself: it opens a Minecraft window, only one may run on this
  PC at a time, and the manager runs it in the batch gate. Compile it (:platform:compileGametestJava
  or :platform:build). A panel drawn beside a menu must never cover the item tooltip.
- Read docs/settings-search.md before adding a feature or setting. Each needs, in
  platform/src/main/resources/assets/sbu_<area>/lang/en_us.json: a plain name (at most 26 characters),
  a one-line description (at most 95; for a setting only where the name is not enough) and search
  words (the .words key: what a player would type). Settings are public static final fields. Add a line
  to platform/src/test/resources/settings-queries/<area>.txt. Loud parts and statistic cards start off,
  and there is no hud switch. The build with -PskipPlatform does not check the words, so also run
  :platform:test --tests '*SettingsWordsTest' and :bench:test --tests '*FirstHoursTest'. When one fails,
  fix the words or the default; never loosen the test or its limits.
- Do not change UI styling/themes (another team owns the visual overhaul) or progression
  (quests, achievements, mod levels).
- Your final message: what you built, what is better than SkyHanni/Skyblocker/SBO, test results,
  and anything left undone or uncertain (e.g. text patterns that need an in-game recording).

## The job
"@
  $full = $preamble + "`n" + $brief
  if ($PrepareOnly) {
    $promptPath = Join-Path $dir "full-prompt.md"
    [System.IO.File]::WriteAllText($promptPath, $full, (New-Object System.Text.UTF8Encoding $false))
    Write-Status @{ id = $Id; state = "claude"; worktree = $wt; branch = $branch; started = $started; prompt = $promptPath }
    Write-Output $promptPath
    return
  }
  Write-Status @{ id = $Id; state = "running"; pid = $PID; worktree = $wt; branch = $branch; started = $started }

  $codex = Join-Path (Get-AppxPackage -Name OpenAI.Codex).InstallLocation "app\resources\codex.exe"
  $javaHome = "G:\sbu-manager\jdk25"  # copy of Prism's Java 25 runtime: the sandbox cannot read AppData
  $env:JAVA_HOME = $javaHome
  $env:GRADLE_USER_HOME = "F:\Android\gradle"
  $args_ = @("exec", "--skip-git-repo-check", "--sandbox", "workspace-write",
    "-c", 'approval_policy="never"',
    "-c", "sandbox_workspace_write.network_access=true",
    "--add-dir", "F:\Android\gradle", "--add-dir", $javaHome,
    # The worktree's git data lives in the main repo's .git: without this Codex cannot commit.
    "--add-dir", (Join-Path $Repo ".git"),
    "-C", $wt, "-o", (Join-Path $dir "result.md"))
  if ($Model) { $args_ += @("-m", $Model) }
  # The prompt goes in through stdin ("-"): PowerShell 5.1 mangles quotes in native arguments.
  $args_ += "-"
  $promptPath = Join-Path $dir "full-prompt.md"
  [System.IO.File]::WriteAllText($promptPath, $full, (New-Object System.Text.UTF8Encoding $false))
  $OutputEncoding = New-Object System.Text.UTF8Encoding $false
  # Native stderr under "Stop" would abort in PowerShell 5.1, so relax it for this call.
  $ErrorActionPreference = "Continue"
  Get-Content -Raw -Encoding UTF8 $promptPath | & $codex @args_ 1> (Join-Path $dir "log.txt") 2> (Join-Path $dir "err.txt")
  $code = $LASTEXITCODE
  $ErrorActionPreference = "Stop"
  $commits = (git -C $wt log --oneline "origin/main..HEAD" | Measure-Object).Count
  Write-Status @{ id = $Id; state = "finished"; exitCode = $code; commits = $commits; worktree = $wt; branch = $branch; started = $started; finished = (Get-Date).ToString("o") }
}
catch {
  Write-Status @{ id = $Id; state = "failed"; error = "$_"; worktree = $wt; branch = $branch; started = $started; finished = (Get-Date).ToString("o") }
  throw
}
