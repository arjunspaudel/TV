# Installs the app. Put this script and the APK in the platform-tools folder.
#   .\setup-tv.ps1 -Apk .\tv-release.apk              # install and open; your current home screen stays
#   .\setup-tv.ps1 -MakeHome                          # make it the home screen and screensaver
#   .\setup-tv.ps1 -Undo                              # restore the Google home screen and old screensaver
param(
    [string]$Tv = "192.168.0.130:5555",
    [string]$Apk,
    [switch]$MakeHome,
    [switch]$Undo
)
$app = "app.ashaarjun.tv"
$stock = "com.google.android.tvlauncher"
$adb = Join-Path $PSScriptRoot "adb.exe"
$saved = Join-Path $PSScriptRoot "old-screensaver.txt"
function Tv { & $adb -s $Tv @args }

& $adb connect $Tv | Out-Host
if ((Tv get-state | Out-String).Trim() -ne "device") { Write-Host "Cannot reach the TV at $Tv."; exit 1 }

if ($Undo) {
    Tv shell pm enable $stock | Out-Host
    if (Test-Path $saved) {
        $old = (Get-Content $saved | Out-String).Trim()
        if ($old -and $old -ne "null") { Tv shell settings put secure screensaver_components $old }
    }
    Tv shell input keyevent KEYCODE_HOME
    Write-Host "Restored."
    exit 0
}

if ($Apk) {
    $out = (Tv install -r $Apk | Out-String)
    Write-Host $out
    if ($out -notmatch "Success") { Write-Host "Install failed."; exit 1 }
}
if (-not (Tv shell pm path $app)) { Write-Host "The app is not installed. Pass -Apk."; exit 1 }

if ($MakeHome) {
    if (-not (Test-Path $saved)) { Tv shell settings get secure screensaver_components | Set-Content $saved }
    Tv shell pm disable-user --user 0 $stock | Out-Host
    Tv shell settings put secure screensaver_components "$app/app.himalayandawn.tv.DawnDreamService"
    Tv shell settings put secure screensaver_enabled 1
    Tv shell input keyevent KEYCODE_HOME
    Write-Host "Done. To restore: .\setup-tv.ps1 -Undo"
} else {
    Tv shell am start -n "$app/app.himalayandawn.tv.HomeActivity"
}
