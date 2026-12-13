# Installs the latest debug build on the phone, over USB or Wi-Fi.
#
#   .\install-phone.ps1           find the phone (cable, Wi-Fi, or the phone's hotspot) and install
#   .\install-phone.ps1 -Arm      with the cable plugged in: turn on install-over-Wi-Fi until the phone restarts
#   .\install-phone.ps1 -Build    build first, then install
#
# How it finds the phone, in order:
#   1. Already connected (cable, or still connected over Wi-Fi).
#   2. Wireless debugging (phone and PC on the same Wi-Fi, paired once with `adb pair`): found by mDNS.
#   3. The PC is on the phone's hotspot: the phone is the PC's gateway, port 5555 (needs -Arm once after a phone restart).
param([switch]$Arm, [switch]$Build)

$adb = "L:\Android\sdk\platform-tools\adb.exe"
$apk = "L:\AdAstra\app\build\outputs\apk\debug\app-debug.apk"
$pkg = "com.adastra.app"

function Get-Phones { (& $adb devices) -split "`n" | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice" } | ForEach-Object { ($_ -split "\t")[0] } }

if ($Build) {
    & powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\build-apk.ps1" | Select-String -Pattern "^e:|BUILD"
    if ($LASTEXITCODE -ne 0) { Write-Host "Build failed."; exit 1 }
}

if ($Arm) {
    $usb = Get-Phones | Where-Object { $_ -notmatch ":" } | Select-Object -First 1
    if (-not $usb) { Write-Host "Plug the phone in with the cable first."; exit 1 }
    & $adb -s $usb tcpip 5555 | Out-Null
    Write-Host "Install over Wi-Fi is on until the phone restarts. You can unplug the cable."
    exit 0
}

$phone = Get-Phones | Select-Object -First 1

if (-not $phone) {
    # Wireless debugging, found by mDNS.
    $svc = (& $adb mdns services) -split "`n" | Where-Object { $_ -match "_adb-tls-connect" } | Select-Object -First 1
    if ($svc -match "(\d+\.\d+\.\d+\.\d+:\d+)") { & $adb connect $Matches[1] | Out-Null; Start-Sleep 1; $phone = Get-Phones | Select-Object -First 1 }
}

if (-not $phone) {
    # The phone's hotspot: the phone is this PC's default gateway.
    $gw = (Get-NetRoute -DestinationPrefix "0.0.0.0/0" -ErrorAction SilentlyContinue | Sort-Object RouteMetric | Select-Object -First 1).NextHop
    if ($gw) { & $adb connect "${gw}:5555" | Out-Null; Start-Sleep 1; $phone = Get-Phones | Select-Object -First 1 }
}

if (-not $phone) {
    Write-Host "Can't reach the phone."
    Write-Host " - On the phone's hotspot: plug the cable in once and run .\install-phone.ps1 -Arm (needed after each phone restart)."
    Write-Host " - On the same Wi-Fi: turn on Wireless debugging on the phone (paired once)."
    exit 1
}

Write-Host "Installing on $phone ..."
& $adb -s $phone install -r $apk
if ($LASTEXITCODE -eq 0) { & $adb -s $phone shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 | Out-Null; Write-Host "Done." }
