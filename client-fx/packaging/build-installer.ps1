<#
.SYNOPSIS
  Builds the JuryFlow Windows installer (jpackage) into client-fx\target\installer\.
.DESCRIPTION
  1. builds the server jar and the client (Maven)
  2. jlink: one runtime for the client and the server (modules.txt), WITHOUT --strip-native-commands because the app starts the
     server with runtime\bin\java.exe
  3. jpackage: msi with the client, the server jar (server\juryflow-server.jar) and juryflow.properties in the installation
     folder, launchers JuryFlow (window) and JuryFlowSmoke (console, --smoke)
  Needs JDK 21 (JAVA_HOME or PATH) and, for msi/exe, the WiX Toolset 3.x on PATH (candle.exe, light.exe).
.PARAMETER Type        msi (default), exe or app-image
.PARAMETER PerMachine  install for all users into Program Files (needs admin). Default: per user, into %LOCALAPPDATA%\JuryFlow,
                       which needs no elevation, and the user can edit juryflow.properties.
.PARAMETER SkipBuild   reuse server\target and client-fx\target from an earlier run
#>
param(
    [ValidateSet('msi', 'exe', 'app-image')][string]$Type = 'msi',
    [switch]$PerMachine,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$version = '1.2.1'
$packaging = $PSScriptRoot
$root = (Resolve-Path (Join-Path $packaging '..\..')).Path
$work = Join-Path $root 'client-fx\target\packaging'
$out = Join-Path $root 'client-fx\target\installer'

function Run([string]$what, [scriptblock]$block) {
    & $block
    if ($LASTEXITCODE -ne 0) { throw "$what failed (exit code $LASTEXITCODE)" }
}

if ($env:JAVA_HOME) { $env:PATH = "$env:JAVA_HOME\bin;$env:PATH" }
foreach ($tool in 'java', 'jlink', 'jpackage') {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { throw "$tool not found: install JDK 21 or set JAVA_HOME" }
}
if ($Type -ne 'app-image' -and -not (Get-Command candle.exe -ErrorAction SilentlyContinue)) {
    throw 'WiX Toolset 3.x (candle.exe) is not on PATH: choco install wixtoolset, then add its bin folder to PATH'
}

if (-not $SkipBuild) {
    Push-Location (Join-Path $root 'server');    try { Run 'server build' { .\mvnw.cmd -B -q package -DskipTests } } finally { Pop-Location }
    Push-Location (Join-Path $root 'client-fx'); try { Run 'client build' { .\mvnw.cmd -B -q package -DskipTests } } finally { Pop-Location }
}
$serverJar = Join-Path $root 'server\target\juryflow-server.jar'
$clientJar = Join-Path $root 'client-fx\target\juryflow-client.jar'
if (-not (Test-Path $serverJar) -or -not (Test-Path $clientJar)) { throw 'Build output missing (server\target\juryflow-server.jar, client-fx\target\juryflow-client.jar)' }

if (Test-Path $work) { Remove-Item -Recurse -Force $work }
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$work\input", "$work\content\server", $out | Out-Null
Copy-Item $clientJar "$work\input\"
Copy-Item -Recurse (Join-Path $root 'client-fx\target\lib') "$work\input\lib"
# Not in --input (jpackage would put the server jar on the client class path); --app-content copies them to the installation folder.
Copy-Item $serverJar "$work\content\server\juryflow-server.jar"
Copy-Item "$packaging\juryflow.properties" "$work\content\juryflow.properties"

$modules = (Get-Content "$packaging\modules.txt" -Raw).Trim()
Run 'jlink' { jlink --add-modules $modules --strip-debug --no-header-files --no-man-pages --compress=zip-6 --output "$work\runtime" }
if (-not (Test-Path "$work\runtime\bin\java.exe")) { throw 'runtime\bin\java.exe is missing: do not use --strip-native-commands' }

$jp = @(
    '--type', $Type, '--name', 'JuryFlow', '--app-version', $version, '--vendor', 'JuryFlow',
    '--description', 'JuryFlow - university group projects, proposal to jury grading',
    '--icon', "$packaging\icon.ico",
    '--runtime-image', "$work\runtime", '--input', "$work\input",
    '--main-jar', 'juryflow-client.jar', '--main-class', 'pt.ua.juryflow.client.Launcher',
    '--add-launcher', "JuryFlowSmoke=$packaging\smoke-launcher.properties",
    '--app-content', "$work\content\server", '--app-content', "$work\content\juryflow.properties",
    '--dest', $out
)
if ($Type -ne 'app-image') {
    $jp += @('--win-menu', '--win-menu-group', 'JuryFlow', '--win-shortcut', '--win-dir-chooser',
        '--win-upgrade-uuid', '8c1f3a52-6d4e-4b7a-9a21-5e0f7c3b9d14')
    if (-not $PerMachine) { $jp += '--win-per-user-install' }
}
Run 'jpackage' { jpackage @jp }
Get-ChildItem $out | Format-Table Name, Length
Write-Host "Done: $out"
