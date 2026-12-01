$adb = 'C:\Users\athif\AppData\Local\Android\Sdk\platform-tools\adb.exe'
$apk = 'C:\Users\athif\Dozzie\app\build\outputs\apk\debug\app-debug.apk'

Write-Host "Devices:"
& $adb devices

Write-Host "PM service:"
& $adb shell pm list packages 2>&1 | Select-Object -First 3

$timeout = 120
$elapsed = 0
while ($elapsed -lt $timeout) {
    $result = & $adb install -r $apk 2>&1
    if ($result -match 'Success') { Write-Host 'Installed successfully!'; exit 0 }
    if ($result -notmatch "Can't find service") { Write-Host $result; exit 0 }
    Write-Host "Package service not ready yet... $elapsed s"
    Start-Sleep 8
    $elapsed += 8
}
Write-Host "Timed out waiting for package manager"
