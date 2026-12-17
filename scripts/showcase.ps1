# Opens the showcase world (made on the first run, kept after that) with BEI, SMWTI and Barely Sorts installed.
# Starts a creative flat world with everything Arc Energy has built in it, and a stocked inventory.
# Run from the mod's folder: powershell -NoProfile -File scripts/showcase.ps1
$mod = Split-Path -Parent $PSScriptRoot
$module = Join-Path $mod 'neoforge-26.3'
python (Join-Path $env:USERPROFILE '.claude\tools\showcase-options.py') (Join-Path $module 'run')
$env:ARC_ENERGY_TOUR = 'play'
Set-Location $module
$bash = 'C:\Program Files\Git\usr\bin\bash.exe'
$slot = (Join-Path $env:USERPROFILE '.claude\tools\gradle-slot.sh') -replace '\\', '/'
$mods = 'H:/Minecraft Projects'
$bei = "$mods/BEI/versions/mc26.3/neoforge/build/libs/bei-neoforge-26.3-2026.12.1.jar"
$smwti = "$mods/SMWTI/versions/mc26.3/neoforge/build/libs/smwti-neoforge-26.3-2026.11.7.jar"
$sorts = "$mods/BarelySorts/neoforge-26.3/build/libs/barelysorts-neoforge-mc26.3-2026.12.4.jar"
& $bash $slot ./gradlew runClient --no-daemon -PdevTools "-PbeiJar=$bei" "-PsmwtiJar=$smwti" "-PsortsJar=$sorts"
