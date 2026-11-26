$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$adb = "D:\Android\Sdk\platform-tools\adb.exe"
$emulator = "D:\Android\Sdk\emulator\emulator.exe"
$avd = "Medium_Phone_API_37.0"
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"

function Test-EmulatorOnline {
    $devices = & $adb devices 2>$null
    return $devices -match "emulator-5554\s+device"
}

Write-Host "Checking emulator..."
$qemu = Get-CimInstance Win32_Process |
    Where-Object { $_.Name -match "qemu-system" }

if (-not $qemu) {
    Write-Host "Starting emulator..."
    $command = "`"$emulator`" -avd $avd -no-snapshot -gpu swiftshader_indirect -feature -Vulkan -memory 1536 -cores 2"
    Invoke-CimMethod -ClassName Win32_Process -MethodName Create `
        -Arguments @{ CommandLine = $command } | Out-Null
}

& $adb kill-server 2>$null
& $adb start-server | Out-Null

for ($i = 0; $i -lt 60; $i++) {
    if (Test-EmulatorOnline) {
        break
    }
    & $adb reconnect offline 2>$null | Out-Null
    Start-Sleep -Seconds 2
}

if (-not (Test-EmulatorOnline)) {
    throw "Emulator did not come online. Check Device Manager or run emulator manually."
}

Write-Host "Waiting for Android boot..."
for ($i = 0; $i -lt 90; $i++) {
    $boot = (& $adb shell getprop sys.boot_completed 2>$null).Trim()
    if ($boot -eq "1") {
        break
    }
    Start-Sleep -Seconds 2
}

Write-Host "Building APK..."
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17.0.2"
$env:GRADLE_USER_HOME = "D:\Android\gradle"
$env:ANDROID_HOME = "D:\Android\Sdk"
$env:ANDROID_SDK_ROOT = "D:\Android\Sdk"

Push-Location $root
try {
    & "$root\gradlew.bat" :app:assembleDebug --console=plain
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle build failed."
    }

    Write-Host "Installing APK..."
    & $adb install -r $apk
    if ($LASTEXITCODE -ne 0) {
        throw "APK install failed."
    }

    Write-Host "Starting game..."
    & $adb shell am force-stop edu.hitsz
    & $adb shell am start -n edu.hitsz/.MainActivity
} finally {
    Pop-Location
}

Write-Host "Done. Emulator serial: emulator-5554"
