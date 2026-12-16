<#
.SYNOPSIS
  Lists the Codex workers started by manager runs and their state (docs/guides/manager.md).
  A worker whose status says running but whose process is gone is shown as "dead".
.EXAMPLE
  powershell -File tools\manager\workers.ps1
#>
param([string]$Home_ = "G:\sbu-manager")
$root = Join-Path $Home_ "workers"
if (-not (Test-Path $root)) { "no workers yet"; return }
Get-ChildItem $root -Directory | ForEach-Object {
  $f = Join-Path $_.FullName "status.json"
  if (-not (Test-Path $f)) { return }
  $s = Get-Content -Raw $f | ConvertFrom-Json
  $state = $s.state
  if ($state -in @("running", "starting") -and $s.pid -and -not (Get-Process -Id $s.pid -ErrorAction SilentlyContinue)) { $state = "dead" }
  [pscustomobject]@{
    Id = $s.id; State = $state; Exit = $s.exitCode; Commits = $s.commits
    Started = $s.started; Finished = $s.finished; Branch = $s.branch
  }
} | Sort-Object Started | Format-Table -AutoSize
