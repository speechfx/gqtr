# Publish a gqtr release that the two-line install and `gqtr update` pick up. Run from this folder:
#
#     .\release.ps1                  build, checksum and publish gqtr.version from gqtr\pom.xml
#     .\release.ps1 -DryRun          build only; show what would be published
#     .\release.ps1 -Changes f.md    put f.md (what changed in this release) at the top of the release notes
#
# The release carries gqtr.exe, gqtr.jar (fetched by the exe, which has its sha256 baked in), gqtr.update.json
# (read by -Xjr:update at releases/latest/download/), version.txt and SHA256SUMS. jr-maven-plugin writes them all.
# The asset names never change between releases. Requires a public repository and a clean, pushed working tree.
# $env:GH names the GitHub CLI to use (default: gh).

param([switch]$DryRun, [string]$Changes)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$gh = if ($env:GH) { $env:GH } else { 'gh' }
$version = ([xml](Get-Content gqtr\pom.xml)).project.properties.'gqtr.version'
if ($version -notmatch '^\d+\.\d+\.\d+$') { throw "gqtr.version '$version' is not a stable a.b.c version; this script publishes stable releases only" }
$tag = "v$version"
$repo = 'speechfx/gqtr'
$out = Join-Path $PSScriptRoot 'gqtr\target\jr\release'

# Only lines shaped like git's own output are trusted: a wrapper may print a banner on stdout.
function Sha([string]$ref) { @(git rev-parse $ref) | Where-Object { $_ -match '^[0-9a-f]{40}$' } | Select-Object -Last 1 }

if (-not $DryRun) {
    $dirty = @(git status --porcelain) | Where-Object { $_ -match '^[ MADRCU?!]{2} ' }
    if ($dirty) { throw "the working tree is not clean - commit first, so the release matches a public commit:`n$($dirty -join "`n")" }
    git fetch -q origin
    if ((Sha HEAD) -ne (Sha '@{u}')) { throw 'HEAD is not pushed - push first' }
    $ErrorActionPreference = 'Continue'   # gh prints its account notice on stderr; only its exit code counts
    $visibility = @(& $gh repo view $repo --json visibility --jq .visibility) | Select-Object -Last 1
    $ErrorActionPreference = 'Stop'
    if ($visibility -ne 'PUBLIC') { throw "$repo is '$visibility': installed copies cannot download from it until it is public" }
}

Write-Host "building $tag"
# quoted: PowerShell 5.1 splits an unquoted -Dname.with.dots=value into two arguments
& mvn -B -q '-Djrexe' '-Djr.source=url' clean package
if ($LASTEXITCODE -ne 0) { throw 'mvn package failed' }

$expected = @('gqtr.exe', 'gqtr.jar', 'gqtr.update.json', 'version.txt', 'SHA256SUMS')
foreach ($f in $expected) {
    if (-not (Test-Path (Join-Path $out $f))) { throw "the release folder has no $f - see the jr:exe output above" }
}
Get-ChildItem $out | ForEach-Object { Write-Host ('  {0,-20} {1,7:N1} MB' -f $_.Name, ($_.Length / 1MB)) }
if ($DryRun) { Write-Host "dry run - nothing published. Assets are in $out"; return }

$download = "https://github.com/$repo/releases/latest/download"
$notes = "Install on Windows, in cmd or PowerShell:`n`n    curl.exe -fLo gqtr.exe $download/gqtr.exe`n    .\gqtr.exe install`n`n" +
         "Needs ffmpeg and ffprobe on PATH, and Groq keys (see the README). Update later with ``gqtr update``.`n"
if ($Changes) { $notes = (Get-Content $Changes -Raw) + "`n`n" + $notes }
$notesFile = Join-Path $out '..\release-notes.md'
[IO.File]::WriteAllText($notesFile, $notes)

$assets = Get-ChildItem $out -File | ForEach-Object { $_.FullName }
$ErrorActionPreference = 'Continue'
& $gh release create $tag @assets --repo $repo --title "gqtr $version" --notes-file $notesFile --target (Sha HEAD) --latest
if ($LASTEXITCODE -ne 0) { throw 'gh release create failed' }

Write-Host 'verifying every asset URL'
$bad = 0
foreach ($file in Get-ChildItem $out -File) {
    $tmp = Join-Path $env:TEMP "gqtr-verify-$($file.Name)"
    & curl.exe -fsSL --retry 5 --retry-all-errors -o $tmp "https://github.com/$repo/releases/download/$tag/$($file.Name)"
    $ok = $LASTEXITCODE -eq 0 -and (Get-FileHash $tmp).Hash -eq (Get-FileHash $file.FullName).Hash
    Remove-Item $tmp -ErrorAction SilentlyContinue
    if ($ok) { Write-Host "  ok   $($file.Name)" } else { Write-Host "  BAD  $($file.Name)"; $bad++ }
}
if ($bad) { throw "$bad asset(s) did not verify - re-upload with: $gh release upload $tag <file> --clobber --repo $repo" }

# releases/latest/download can serve the previous release for a minute or two.
Write-Host "waiting until latest/download serves $version"
$seen = ''
for ($i = 0; $i -lt 30 -and $seen -ne $version; $i++) {
    if ($i) { Start-Sleep -Seconds 10 }
    try { $seen = (Invoke-RestMethod -Uri "$download/gqtr.update.json?nocache=$(Get-Random)").channels.stable } catch { $seen = '' }
}
if ($seen -ne $version) { Write-Host "  latest/download still serves '$seen'; gqtr update will see $version once GitHub catches up" }
else { Write-Host "  ok   latest/download serves $version" }
Write-Host "published ${tag}: https://github.com/$repo/releases/tag/$tag"
