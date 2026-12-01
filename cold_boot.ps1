$adb = 'C:\Users\athif\AppData\Local\Android\Sdk\platform-tools\adb.exe'
$emulator = 'C:\Users\athif\AppData\Local\Android\Sdk\emulator\emulator.exe'
$apk = 'C:\Users\athif\Dozzie\app\build\outputs\apk\debug\app-debug.apk'

# Kill all running emulators
Write-Host "Killing existing emulators..."
& $adb emu kill 2>$null
Start-Sleep 3
Get-Process -Name "qemu-system-x86_64" -ErrorAction SilentlyContinue | Stop-Process -Force
Get-Process -Name "emulator" -ErrorAction SilentlyContinue | Stop-Process -Force
Start-Sleep 3

# Cold boot
Write-Host "Starting emulator (cold boot)..."
Start-Process -FilePath $emulator -ArgumentList "-avd Dozzie_Phone_API36 -no-snapshot-load" -WindowStyle Normal
Start-Sleep 10

# Wait for boot
Write-Host "Waiting for boot..."
$timeout = 180
$elapsed = 0
while ($elapsed -lt $timeout) {
    $boot = & $adb shell getprop sys.boot_completed 2>$null
    if ($boot -match "^1") {
        Write-Host "sys.boot_completed = 1, waiting for package manager..."
        Start-Sleep 15
        break
    }
    Start-Sleep 5
    $elapsed += 5
    Write-Host "  $elapsed s - boot: $boot"
}

# Wait for package manager
Write-Host "Waiting for package manager..."
$elapsed = 0
while ($elapsed -lt 120) {
    $result = & $adb install -r $apk 2>&1
    if ($result -match "Success") {
        Write-Host "APK installed!"
        # Launch app
        & $adb shell am start -n "com.athif.dozzie/.MainActivity"
        Write-Host "App launched!"
        exit 0
    }
    Write-Host "  $elapsed s - $result"
    Start-Sleep 8
    $elapsed += 8
}

Write-Host "Failed to install after boot"
