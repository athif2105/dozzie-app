$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:PATH = 'C:\Program Files\Android\Android Studio\jbr\bin;' + $env:PATH
Set-Location 'C:\Users\athif\Dozzie'
& '.\gradlew.bat' compileDebugKotlin 2>&1 | Where-Object { $_ -match "error:|warning:|e:" }
