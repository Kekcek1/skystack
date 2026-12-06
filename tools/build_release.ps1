# Builds the signed Google Play APK and AAB.
# Usage:
#   powershell -ExecutionPolicy Bypass -File tools\build_release.ps1
#   powershell -ExecutionPolicy Bypass -File tools\build_release.ps1 -AllowTestAds
param(
    [switch]$AllowTestAds
)

$ErrorActionPreference = 'Stop'
$OutputEncoding = [Console]::OutputEncoding = [Text.Encoding]::UTF8

$proj = Split-Path -Parent $PSScriptRoot
$work = $proj
if ($proj -match '[^\x00-\x7F]') {
    $work = 'G:\_skystack_pm'
    if (-not (Test-Path $work)) {
        New-Item -ItemType Junction -Path $work -Target $proj | Out-Null
    }
    $item = Get-Item $work -Force
    if ($item.LinkType -ne 'Junction') {
        throw "$work exists and is not a junction."
    }
    $target = $item.Target
    if ($target -is [array]) { $target = $target[0] }
    $t1 = [IO.Path]::GetFullPath($target).TrimEnd('\')
    $t2 = [IO.Path]::GetFullPath($proj).TrimEnd('\')
    if ($t1 -ne $t2) {
        throw "$work points to $t1, expected $t2. Move the junction away or edit the script."
    }
}

if (-not $AllowTestAds) {
    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $work 'tools\check_release_config.ps1')
    if ($LASTEXITCODE -ne 0) {
        throw 'Release configuration check failed. Fix the items above or use -AllowTestAds for a demo build.'
    }
} else {
    Write-Warning 'Demo build: test AdMob ids / placeholder leaderboard ids may be present. Do not upload this build.'
}

$gradlew = Join-Path $work 'gradlew.bat'
if (-not (Test-Path $gradlew)) {
    throw "Gradle wrapper not found: $gradlew. See docs/05_Play_Market_Release.md (section 'Сборка')."
}

$gradleHome = 'G:\_Cache\gradle-home'
New-Item -ItemType Directory -Force -Path $gradleHome | Out-Null
$env:GRADLE_USER_HOME = $gradleHome
$env:ANDROID_HOME = 'G:\programs\renpy-8.5.0-sdk\rapt\Sdk'
Set-Location $work

& $gradlew --no-daemon clean assembleRelease bundleRelease
if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed.' }

$apk = Join-Path $work 'app\build\outputs\apk\release\app-release.apk'
$aab = Join-Path $work 'app\build\outputs\bundle\release\app-release.aab'
$dist = Join-Path $work 'dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null

$ver = (Select-String -LiteralPath (Join-Path $work 'app\build.gradle') -Pattern "versionName\s+'([^']+)'").Matches[0].Groups[1].Value
$apkOut = Join-Path $dist ("SKYSTACK-{0}-play.apk" -f $ver)
$aabOut = Join-Path $dist ("SKYSTACK-{0}-play.aab" -f $ver)
Copy-Item -LiteralPath $apk -Destination $apkOut -Force
Copy-Item -LiteralPath $aab -Destination $aabOut -Force

Write-Host ''
Write-Host 'Build complete'
Write-Host '=============='
Get-Item $apkOut, $aabOut | ForEach-Object {
    $h = (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash
    Write-Host ("{0}`n  {1:N0} bytes  SHA-256 {2}" -f $_.FullName, $_.Length, $h)
}
