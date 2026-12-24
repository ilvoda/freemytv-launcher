# Build Free My TV launcher -> dist\FreeMyTv.apk (debug-signed)
# Requires: JDK 17, Android build-tools (aapt2/d8/zipalign/apksigner), an android.jar platform.
# Edit the four paths below to match your machine, then run:  ./build.ps1
$ErrorActionPreference = 'Stop'

$JDK = 'C:\path\to\jdk-17'                      # folder containing bin\javac.exe
$BT  = 'C:\path\to\android-build-tools'         # folder with aapt2.exe, d8.bat, zipalign.exe, apksigner.bat
$AJ  = 'C:\path\to\platforms\android-33\android.jar'
$KS  = 'C:\path\to\debug.keystore'             # debug keystore (pass: android, alias: fmt). Create one if missing (see below).

$ROOT = $PSScriptRoot
$APP  = Join-Path $ROOT 'app'
$OUT  = Join-Path $ROOT 'build'
$DIST = Join-Path $ROOT 'dist'

$VCODE = 18
$VNAME = '2.7'

$env:JAVA_HOME = $JDK; $env:PATH = "$JDK\bin;$env:PATH"
Remove-Item $OUT -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path "$OUT\classes","$OUT\dex",$DIST | Out-Null

& "$BT\aapt2.exe" link -o "$OUT\base.apk" -I "$AJ" `
    --manifest "$APP\AndroidManifest.xml" -A "$APP\assets" `
    --min-sdk-version 21 --target-sdk-version 29 `
    --version-code $VCODE --version-name $VNAME

& "$JDK\bin\javac.exe" --release 8 -classpath "$AJ" -d "$OUT\classes" `
    "$APP\src\com\freemytv\launcher\MainActivity.java"

$cls = Get-ChildItem "$OUT\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& "$BT\d8.bat" --lib "$AJ" --min-api 21 --output "$OUT\dex" $cls

Copy-Item "$OUT\base.apk" "$OUT\app.apk" -Force
& "$JDK\bin\jar.exe" uf "$OUT\app.apk" -C "$OUT\dex" classes.dex
& "$BT\zipalign.exe" -f -p 4 "$OUT\app.apk" "$OUT\aligned.apk"
& "$BT\apksigner.bat" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android `
    --out "$DIST\FreeMyTv.apk" "$OUT\aligned.apk"

Write-Host "Built $DIST\FreeMyTv.apk  (v$VNAME, code $VCODE)"

# To create a debug keystore the first time:
# keytool -genkeypair -v -keystore debug.keystore -storepass android -keypass android `
#   -alias fmt -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=FreeMyTv"
