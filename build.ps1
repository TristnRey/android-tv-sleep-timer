param(
    [string]$SdkRoot = $(if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { $env:ANDROID_HOME }),
    [string]$BuildToolsVersion = "34.0.0",
    [string]$Platform = "android-28"
)

$ErrorActionPreference = "Stop"

if (-not $SdkRoot -or -not (Test-Path $SdkRoot)) {
    throw "ANDROID_SDK_ROOT o ANDROID_HOME no esta definido o no existe. Pasa -SdkRoot 'C:\ruta\al\android-sdk'."
}

$bt = Join-Path $SdkRoot "build-tools\$BuildToolsVersion"
$jar = Join-Path $SdkRoot "platforms\$Platform\android.jar"
$proj = $PSScriptRoot
$build = Join-Path $proj "build"

if (-not (Test-Path $jar)) { throw "No se encontro $jar" }
if (-not (Test-Path "$bt\aapt2.exe")) { throw "No se encontro aapt2.exe en $bt" }
if (-not (Test-Path "$bt\lib\d8.jar")) { throw "No se encontro d8.jar en $bt\lib" }

Remove-Item -Force -Recurse -ErrorAction SilentlyContinue "$build\res", "$build\gen", "$build\classes", "$build\dex"
Remove-Item -Force -ErrorAction SilentlyContinue "$build\unaligned.apk", "$build\aligned.apk", "$build\tv-sleep-timer.apk"
New-Item -ItemType Directory -Force -Path "$build\res", "$build\gen", "$build\classes", "$build\dex" | Out-Null

& "$bt\aapt2.exe" compile --dir "$proj\res" -o "$build\res\compiled.zip"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& "$bt\aapt2.exe" link -I "$jar" --manifest "$proj\AndroidManifest.xml" --java "$build\gen" -o "$build\unaligned.apk" "$build\res\compiled.zip"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$javaFiles = Get-ChildItem -Path "$build\gen", "$proj\src" -Recurse -Filter "*.java" | Select-Object -ExpandProperty FullName
javac --release 8 -cp "$jar" -d "$build\classes" $javaFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$classFiles = Get-ChildItem -Path "$build\classes" -Recurse -Filter "*.class" | Select-Object -ExpandProperty FullName
java -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --lib "$jar" --min-api 28 --output "$build\dex" $classFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Push-Location "$build\dex"
jar uf "$build\unaligned.apk" classes.dex
$jarExit = $LASTEXITCODE
Pop-Location
if ($jarExit -ne 0) { exit $jarExit }

& "$bt\zipalign.exe" -f 4 "$build\unaligned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$ks = Join-Path $build "debug.keystore"
if (-not (Test-Path $ks)) {
    keytool -genkeypair -v -keystore $ks -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android --out "$build\tv-sleep-timer.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "APK generado correctamente en: $build\tv-sleep-timer.apk"
Get-Item "$build\tv-sleep-timer.apk" | Select-Object FullName, Length
