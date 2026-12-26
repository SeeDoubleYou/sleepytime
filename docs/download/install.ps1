# Installs Sleepytime on a Google TV device and gives it the access it needs.
# Usage: .\install.ps1 -Device 192.168.1.50:40271 [-Apk path\to\app.apk]
param(
    [Parameter(Mandatory = $true)][string]$Device,
    [string]$Apk = "sleepytime.apk"
)
$ErrorActionPreference = "Stop"

$package = "dev.seedoubleyou.sleepytime"
$service = "$package/$package.SleepService"
$listener = "$package/$package.MediaAccessService"

function Invoke-Adb {
    $output = & adb @args
    if ($LASTEXITCODE -ne 0) { throw "adb $args failed: $output" }
    return $output
}

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw "adb was not found. Install it with: winget install Google.PlatformTools"
}

Invoke-Adb connect $Device | Out-Null
Invoke-Adb -s $Device install -r $Apk | Out-Null

# Android 13 and newer block these two kinds of access for apps from outside the Play Store. Older ones don't know it.
Invoke-Adb -s $Device shell "appops set $package ACCESS_RESTRICTED_SETTINGS allow >/dev/null 2>&1 || true" | Out-Null

# Keep the accessibility services that are already on.
$current = "$(Invoke-Adb -s $Device shell settings get secure enabled_accessibility_services)".Trim()
$services = @($current -split ":" | Where-Object { $_ -and $_ -ne "null" -and $_ -ne $service }) + $service
Invoke-Adb -s $Device shell settings put secure enabled_accessibility_services ($services -join ":") | Out-Null
Invoke-Adb -s $Device shell settings put secure accessibility_enabled 1 | Out-Null
Invoke-Adb -s $Device shell cmd notification allow_listener $listener | Out-Null

Write-Host "Done. Press the Netflix button to open the sleep timer. Open Sleepytime on the TV to choose another button."
