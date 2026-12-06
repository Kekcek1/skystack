# Checks that release-critical placeholders were replaced before uploading.
$ErrorActionPreference = 'Stop'
$proj = Split-Path -Parent $PSScriptRoot
$adsPath = Join-Path $proj 'app\res\values\ads.xml'
$leaderboardPath = Join-Path $proj 'app\res\values\leaderboard.xml'
$problems = New-Object System.Collections.Generic.List[string]
$warnings = New-Object System.Collections.Generic.List[string]

function Get-StringValues([string]$path) {
    [xml]$xml = Get-Content -LiteralPath $path -Raw
    $map = @{}
    foreach ($node in $xml.resources.string) {
        $map[$node.name] = [string]$node.'#text'
    }
    return $map
}

$ads = Get-StringValues $adsPath
$testAdIds = @()
foreach ($key in @('admob_app_id', 'admob_rewarded_id', 'admob_interstitial_id', 'admob_banner_id')) {
    $value = [string]$ads[$key]
    if ($value -match '3940256099942544') { $testAdIds += $key }
    if ($value -match 'YOUR_|REPLACE|XXXX|^$') {
        $problems.Add("AdMob: $key is empty or a placeholder.")
    }
}
if ($testAdIds.Count -gt 0) {
    $problems.Add('AdMob: Google TEST ids are still in ads.xml (' + ($testAdIds -join ', ') + '). Replace all four ids.')
}

$lb = Get-StringValues $leaderboardPath
$lbUrl = [string]$lb['global_leaderboard_url']
$lbSecret = [string]$lb['global_leaderboard_secret']
$globalReady = $lbUrl.StartsWith('https://') -and $lbUrl -notmatch 'REPLACE' -and
               $lbSecret.Length -ge 8 -and $lbSecret -notmatch 'REPLACE'
if (-not $globalReady) {
    $warnings.Add('Global leaderboard: URL/secret are placeholders. The app will show only the offline top-10.')
} elseif ($lbUrl -notmatch '/exec') {
    $warnings.Add('Global leaderboard: the URL does not look like an Apps Script /exec URL.')
}

if (-not (Test-Path (Join-Path $proj 'keystore\skystack-release.keystore'))) {
    $problems.Add('Signing: keystore/skystack-release.keystore is missing.')
}
if (-not (Test-Path (Join-Path $proj 'keystore.properties'))) {
    $problems.Add('Signing: keystore.properties is missing.')
}
if (-not (Test-Path (Join-Path $proj 'store\icon-512.png'))) {
    $problems.Add('Store: store/icon-512.png is missing.')
}
if (-not (Test-Path (Join-Path $proj 'store\feature-graphic-1024x500.png'))) {
    $problems.Add('Store: store/feature-graphic-1024x500.png is missing.')
}

$privacy = Join-Path $proj 'store\privacy-policy-url.txt'
$privacyUrl = ''
if (Test-Path $privacy) { $privacyUrl = (Get-Content -LiteralPath $privacy -Raw).Trim() }

Write-Host ''
Write-Host 'Release configuration check'
Write-Host '==========================='
if ($warnings.Count -eq 0 -and $problems.Count -eq 0) {
    Write-Host 'OK: no placeholders found.'
} else {
    foreach ($w in $warnings) { Write-Warning $w }
    foreach ($p in $problems) { Write-Host "ERROR: $p" -ForegroundColor Red }
}
Write-Host ''
if ($privacyUrl) { Write-Host "Privacy policy URL: $privacyUrl" }
Write-Host ("Global leaderboard: " + $(if ($globalReady) { 'enabled' } else { 'local only' }))
Write-Host 'Remaining Play Console items (not checked here):'
Write-Host '  - store listing, screenshots, feature graphic'
Write-Host '  - content rating, ads declaration, data safety'
Write-Host '  - internal/closed testing on a real device'

if ($problems.Count -gt 0) { exit 1 }
exit 0
