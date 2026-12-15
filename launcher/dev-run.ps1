# Starts a debug build of the launcher with a local dev manifest made from the freshly built mod
# jar plus Fabric API and the Hypixel Mod API (docs/launcher.md §5 and §9; docs/guides/visual-test.md).
#
#   powershell -ExecutionPolicy Bypass -File launcher\dev-run.ps1
#
# Needs Rust (cargo) and a built mod jar (gradlew build). The two dependency jars are taken from
# the Prism instance named in -DepsFrom (default: the dev instance).
param(
    [string]$DepsFrom = "$env:APPDATA\PrismLauncher\instances\SkyblockUltimate-Dev\minecraft\mods"
)
$ErrorActionPreference = 'Stop'
$launcher = $PSScriptRoot
$repo = Split-Path $launcher -Parent
$env:PATH = "$env:USERPROFILE\.cargo\bin;$env:PATH"

$modJar = Get-ChildItem "$repo\platform\build\libs\platform-*.jar" | Where-Object Name -notmatch 'sources' |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $modJar) { throw "No mod jar in platform\build\libs: run gradlew build first." }
$deps = @(Get-ChildItem $DepsFrom -Filter 'fabric-api-*.jar') + @(Get-ChildItem $DepsFrom -Filter 'hypixel-mod-api-*.jar')
if ($deps.Count -lt 2) { throw "Fabric API and Hypixel Mod API jars not found in $DepsFrom" }

$jars = Join-Path $launcher 'target\dev-jars'
Remove-Item $jars -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $jars | Out-Null
# The manifest tool takes the mod id from the file name, so the mod jar needs ours.
Copy-Item $modJar.FullName (Join-Path $jars ($modJar.Name -replace '^platform-', 'skyblockultimate-'))
$deps | ForEach-Object { Copy-Item $_.FullName $jars }

Push-Location $launcher
try {
    cargo build -p skyblock-ultimate-launcher
    if ($LASTEXITCODE) { throw 'launcher build failed' }
    $manifest = Join-Path $launcher 'target\dev.json'
    cargo run -q -p sbu-launcher-core --example manifest_tool -- dev $manifest (Get-ChildItem $jars).FullName
    if ($LASTEXITCODE) { throw 'dev manifest failed' }
    $env:SBU_DEV_MANIFEST = $manifest
    Start-Process (Join-Path $launcher 'target\debug\skyblock-ultimate-launcher.exe')
    Write-Host "Launcher started with $manifest"
} finally {
    Pop-Location
}
