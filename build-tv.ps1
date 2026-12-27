# Build the Android TV version (HDMI 1-3 + Live TV) -> dist\FreeMyTv-AndroidTV-v2.7.1-galatec.apk
# Separate from build.ps1 / v2.7: own sources (app-tv), own package name. Wallpapers are shared from app\assets.
# Exit button = Back is off until switched on, once per TV:
#   adb shell settings put secure enabled_accessibility_services com.freemytv.launcher.tv/.ExitKeyService
#   adb shell settings put secure accessibility_enabled 1
param(
    [Parameter(Mandatory)][string]$JDK,   # folder containing bin\javac.exe (JDK 17)
    [Parameter(Mandatory)][string]$BT,    # folder with aapt2.exe, lib\d8.jar, zipalign.exe, apksigner.bat
    [Parameter(Mandatory)][string]$AJ,    # platforms\android-33\android.jar
    [string]$KS                           # signing key; default ..\android-box\debug.keystore
)
$ErrorActionPreference = 'Stop'
if (-not $KS) { $KS = Join-Path $PSScriptRoot '..\android-box\debug.keystore' }
function Assert-Ok($what) { if ($LASTEXITCODE -ne 0) { throw "$what failed (exit $LASTEXITCODE)" } }

$APP = Join-Path $PSScriptRoot 'app-tv'
$OUT = Join-Path $PSScriptRoot 'build\tv'
$DIST = Join-Path $PSScriptRoot 'dist'
$VCODE = 22
$VNAME = '2.7.1-galatec'
$APK = "$DIST\FreeMyTv-AndroidTV-v$VNAME.apk"

$env:JAVA_HOME = $JDK; $env:PATH = "$JDK\bin;$env:PATH"
if (Test-Path $OUT) { Remove-Item $OUT -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$OUT\classes","$OUT\dex","$OUT\assets",$DIST | Out-Null
Copy-Item "$PSScriptRoot\app\assets\wp*.jpg","$APP\assets\*" "$OUT\assets"

& "$BT\aapt2.exe" compile --dir "$APP\res" -o "$OUT\res.zip"
Assert-Ok 'aapt2 compile'
& "$BT\aapt2.exe" link "$OUT\res.zip" -o "$OUT\app.apk" -I $AJ --manifest "$APP\AndroidManifest.xml" -A "$OUT\assets" `
    --min-sdk-version 21 --target-sdk-version 29 --version-code $VCODE --version-name $VNAME --replace-version
Assert-Ok 'aapt2'
& "$JDK\bin\javac.exe" --release 8 -Xlint:-options -classpath $AJ -d "$OUT\classes" (Get-ChildItem "$APP\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
Assert-Ok 'javac'
$cls = Get-ChildItem "$OUT\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& "$JDK\bin\java.exe" -cp "$BT\lib\d8.jar" com.android.tools.r8.D8 --lib $AJ --min-api 21 --output "$OUT\dex" $cls
Assert-Ok 'd8'
& "$JDK\bin\jar.exe" uf "$OUT\app.apk" -C "$OUT\dex" classes.dex
Assert-Ok 'jar'
& "$BT\zipalign.exe" -f -p 4 "$OUT\app.apk" "$OUT\aligned.apk"
Assert-Ok 'zipalign'
& "$BT\apksigner.bat" sign --ks $KS --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out $APK "$OUT\aligned.apk"
Assert-Ok 'apksigner'
Write-Host "Built $APK  (v$VNAME, code $VCODE)"
