$ErrorActionPreference = "Stop"
$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ParentDir = Split-Path -Parent $ProjectDir
Set-Location $ProjectDir

function Refresh-Path {
    $env:Path = [System.Environment]::GetEnvironmentVariable("Path","Machine") + ";" + [System.Environment]::GetEnvironmentVariable("Path","User")
}

Write-Host "[1/6] Node.js kontrol ediliyor..." -ForegroundColor Cyan
Refresh-Path
if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
    Write-Host "Node.js LTS kuruluyor..." -ForegroundColor Yellow
    winget install --id OpenJS.NodeJS.LTS -e --accept-package-agreements --accept-source-agreements
    Refresh-Path
    if (Test-Path "C:\Program Files\nodejs") { $env:Path = "C:\Program Files\nodejs;" + $env:Path }
}
Write-Host "Node.js hazir: $(node -v)" -ForegroundColor Green

Write-Host "[2/6] Java 17 JDK kontrol ediliyor..." -ForegroundColor Cyan
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Write-Host "Temurin Java 17 JDK kuruluyor..." -ForegroundColor Yellow
    winget install --id EclipseAdoptium.Temurin.17.JDK -e --accept-package-agreements --accept-source-agreements
    Refresh-Path
}
$jdkDir = Get-ChildItem "C:\Program Files\Eclipse Adoptium\jdk-17*" -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
if ($jdkDir) {
    $env:JAVA_HOME = $jdkDir.FullName
    $env:Path = "$($jdkDir.FullName)\bin;" + $env:Path
}
Write-Host "Java hazir." -ForegroundColor Green

Write-Host "[3/6] Android SDK kontrol ediliyor..." -ForegroundColor Cyan
$SdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$CmdToolsBin = Join-Path $SdkRoot "cmdline-tools\latest\bin"
if (-not (Test-Path (Join-Path $CmdToolsBin "sdkmanager.bat"))) {
    Write-Host "Android Command-Line Tools indiriliyor (~150 MB)..." -ForegroundColor Yellow
    New-Item -ItemType Directory -Force -Path (Join-Path $SdkRoot "cmdline-tools") | Out-Null
    $zipPath = Join-Path $env:TEMP "android-cmdline-tools.zip"
    Invoke-WebRequest -Uri "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" -OutFile $zipPath
    $extractTmp = Join-Path $env:TEMP "android-cmdline-extract"
    if (Test-Path $extractTmp) { Remove-Item -Recurse -Force $extractTmp }
    Expand-Archive -Path $zipPath -DestinationPath $extractTmp -Force
    $latestDir = Join-Path $SdkRoot "cmdline-tools\latest"
    if (Test-Path $latestDir) { Remove-Item -Recurse -Force $latestDir }
    Move-Item -Path (Join-Path $extractTmp "cmdline-tools") -Destination $latestDir
    Remove-Item -Force $zipPath -ErrorAction SilentlyContinue
}
$env:ANDROID_HOME = $SdkRoot
$env:ANDROID_SDK_ROOT = $SdkRoot
$env:Path = "$CmdToolsBin;$SdkRoot\platform-tools;" + $env:Path

Write-Host "[4/6] Android SDK platformu (API 34) kuruluyor..." -ForegroundColor Cyan
$yesInput = ("y`n" * 20)
$yesInput | & (Join-Path $CmdToolsBin "sdkmanager.bat") --sdk_root="$SdkRoot" --licenses | Out-Null
& (Join-Path $CmdToolsBin "sdkmanager.bat") --sdk_root="$SdkRoot" "platform-tools" "platforms;android-34" "build-tools;34.0.0"

Write-Host "[5/6] Capacitor Android projesi hazirlaniyor..." -ForegroundColor Cyan
npm install
if (-not (Test-Path (Join-Path $ProjectDir "android"))) {
    npx cap add android
}
npx cap sync android

# Kamera izinlerini AndroidManifest.xml icine ekle
$manifestPath = Join-Path $ProjectDir "android\app\src\main\AndroidManifest.xml"
$manifest = Get-Content $manifestPath -Raw -Encoding UTF8
if ($manifest -notmatch "android.permission.CAMERA") {
    $perms = @"
    <uses-permission android:name="android.permission.CAMERA" />
    <uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
    <uses-feature android:name="android.hardware.camera" android:required="false" />
"@
    $manifest = $manifest -replace '(<uses-permission android:name="android\.permission\.INTERNET"\s*/>)', "`$1`r`n$perms"
    Set-Content -Path $manifestPath -Value $manifest -Encoding UTF8
}

# local.properties dosyasina sdk.dir yaz
$sdkEscaped = $SdkRoot.Replace("\", "\\")
Set-Content -Path (Join-Path $ProjectDir "android\local.properties") -Value "sdk.dir=$sdkEscaped" -Encoding ASCII

Write-Host "[6/6] APK derleniyor (ilk seferde 2-4 dk surebilir)..." -ForegroundColor Cyan
Set-Location (Join-Path $ProjectDir "android")
& .\gradlew.bat assembleDebug

$apkSrc = Join-Path $ProjectDir "android\app\build\outputs\apk\debug\app-debug.apk"
$apkDst = Join-Path $ParentDir "MarketDenetim.apk"
if (Test-Path $apkSrc) {
    Copy-Item -Force $apkSrc $apkDst
    Write-Host ""
    Write-Host "BASARILI! APK olusturuldu:" -ForegroundColor Green
    Write-Host "  $apkDst" -ForegroundColor White
    Start-Process explorer.exe -ArgumentList "/select,`"$apkDst`""
} else {
    Write-Host "HATA: APK dosyasi bulunamadi." -ForegroundColor Red
}
