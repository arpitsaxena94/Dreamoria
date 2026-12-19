$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $Root

Write-Host "=== DREAMORIA ANDROID APK BUILDER ===" -ForegroundColor Cyan
if (-not (Get-Command node -ErrorAction SilentlyContinue)) { throw "Node.js is required. Install Node.js 20 LTS or newer, then reopen PowerShell." }
if (-not (Get-Command npm -ErrorAction SilentlyContinue)) { throw "npm was not found. Reinstall Node.js with npm and reopen PowerShell." }
if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT) {
  $DefaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
  if (Test-Path (Join-Path $DefaultSdk "platform-tools")) {
    $env:ANDROID_HOME = $DefaultSdk
    $env:ANDROID_SDK_ROOT = $DefaultSdk
    Write-Host "Android SDK detected: $DefaultSdk" -ForegroundColor Green
  } else {
    throw "Android SDK not found. Install Android Studio + Android SDK, then set ANDROID_HOME (or ANDROID_SDK_ROOT)."
  }
}

npm install
if (-not (Test-Path ".\android\settings.gradle") -and -not (Test-Path ".\android\settings.gradle.kts")) {
  npx cap add android
}
npx cap sync android

$Manifest = Join-Path $Root "android\app\src\main\AndroidManifest.xml"
if (-not (Test-Path $Manifest)) { throw "Android manifest was not generated: $Manifest" }
$Xml = Get-Content $Manifest -Raw
if ($Xml -notmatch 'android.permission.INTERNET') {
  $Permission = '    <uses-permission android:name="android.permission.INTERNET" />'
  $Xml = [regex]::Replace($Xml, '(<manifest\b[^>]*>)', ('$1' + [Environment]::NewLine + $Permission), 1)
}
if ($Xml -notmatch 'usesCleartextTraffic=') {
  $Xml = $Xml -replace '<application', '<application android:usesCleartextTraffic="true"'
}
Set-Content -Path $Manifest -Value $Xml -Encoding UTF8

$Gradle = Join-Path $Root "android\gradlew.bat"
if (-not (Test-Path $Gradle)) { throw "Gradle wrapper not found. Open the android folder in Android Studio once and allow Gradle sync." }
Push-Location (Join-Path $Root "android")
try { & .\gradlew.bat assembleDebug; if ($LASTEXITCODE -ne 0) { throw "Gradle APK build failed with exit code $LASTEXITCODE" } }
finally { Pop-Location }

$Apk = Join-Path $Root "android\app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path $Apk)) { throw "Build finished but APK was not found at $Apk" }
$Out = Join-Path $Root "Dreamoria.apk"
Copy-Item $Apk $Out -Force
Write-Host "APK READY: $Out" -ForegroundColor Green
