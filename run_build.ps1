$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:PATH = 'C:\Program Files\Android\Android Studio\jbr\bin;' + $env:PATH
Set-Location 'C:\Users\athif\Dozzie'
& '.\gradlew.bat' installDebug
