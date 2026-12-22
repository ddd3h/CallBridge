#!/usr/bin/env bash
# Offline build once Android SDK platform 35 and build-tools 35.0.0 are installed.
# JDK 17+ is required. The version comes from app/build.gradle.
# Signs with a local development key, or with a release key when CALLBRIDGE_KEYSTORE and
# CALLBRIDGE_KEY_ALIAS are set (apksigner then asks for the passwords).
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" ]]; then echo 'Set ANDROID_HOME to your Android SDK.' >&2; exit 1; fi
tools="${BUILD_TOOLS_DIR:-$sdk/build-tools/35.0.0}"
androidjar="$sdk/platforms/android-35/android.jar"
if [[ ! -f "$androidjar" || ! -x "$tools/aapt2" ]];then echo 'Install Android platform 35 and build-tools 35.0.0.' >&2;exit 1;fi
version_code=$(sed -n 's/^ *versionCode \([0-9][0-9]*\) *$/\1/p' app/build.gradle)
version_name=$(sed -n "s/^ *versionName '\([0-9][0-9.]*\)' *$/\1/p" app/build.gradle)
if [[ -z "$version_code" || -z "$version_name" ]]; then echo 'Cannot read versionCode and versionName from app/build.gradle.' >&2; exit 1; fi
src=app/src/main/java/jp/callbridge/s24
# Pure-Java policies and the JVM tests that cover them.
policies=(CallClassifier RingPolicy CallerName DisplayPolicy Tones PhotoPolicy UpdatePolicy)
tests=(ClassifierTest RingTest CallerNameTest DisplayTest ToneTest PhotoTest UpdateTest)
out="$PWD/local-build"
mkdir -p "$out"
rm -rf "$out/classes" "$out/generated" "$out/dex" "$out/testclasses" "$out/override"
mkdir -p "$out"/{classes,generated,dex,testclasses,override}
sed "s/<manifest /<manifest package=\"jp.callbridge.s24\" android:versionCode=\"$version_code\" android:versionName=\"$version_name\" /" app/src/main/AndroidManifest.xml > "$out/AndroidManifest.xml"
if [[ -n "${CALLBRIDGE_UPDATE_URL:-}" ]]; then
    # Test builds only: read the release feed from a local server over plain HTTP.
    sed "s#https://api.github.com/repos/ddd3h/CallBridge/releases/latest#$CALLBRIDGE_UPDATE_URL#" "$src/UpdateConfig.java" > "$out/override/UpdateConfig.java"
    grep -qF "$CALLBRIDGE_UPDATE_URL" "$out/override/UpdateConfig.java"
    sed -i 's/<application /<application android:usesCleartextTraffic="true" /' "$out/AndroidManifest.xml"
    echo "Test build: update feed $CALLBRIDGE_UPDATE_URL"
fi
"$tools/aapt2" compile --dir app/src/main/res -o "$out/res.zip"
"$tools/aapt2" link -I "$androidjar" --manifest "$out/AndroidManifest.xml" --java "$out/generated" --min-sdk-version 29 --target-sdk-version 35 -o "$out/unsigned.apk" "$out/res.zip"
sources=()
while IFS= read -r -d '' file; do
    if [[ "$file" == app/* && -f "$out/override/$(basename "$file")" ]]; then continue; fi
    sources+=("$file")
done < <(find app/src/main/java "$out/generated" "$out/override" -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -cp "$androidjar" -d "$out/classes" "${sources[@]}"
unit=()
for name in "${policies[@]}"; do unit+=("$src/$name.java"); done
for name in "${tests[@]}"; do unit+=("tests/$name.java"); done
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -cp "$androidjar" -d "$out/testclasses" "${unit[@]}"
for name in "${tests[@]}"; do java -cp "$out/testclasses" "jp.callbridge.s24.$name"; done
java -m jdk.jartool/sun.tools.jar.Main cf "$out/classes.jar" -C "$out/classes" .
"$tools/d8" --lib "$androidjar" --min-api 29 --output "$out/dex" "$out/classes.jar"
python3 - "$out" <<'PY2'
import sys, zipfile
from pathlib import Path
out=Path(sys.argv[1])
with zipfile.ZipFile(out/'unsigned.apk','a',compression=zipfile.ZIP_DEFLATED) as z:
    for p in sorted((out/'dex').glob('classes*.dex')):z.write(p,p.name)
PY2
"$tools/zipalign" -f -p 4 "$out/unsigned.apk" "$out/aligned.apk"
if [[ -n "${CALLBRIDGE_KEYSTORE:-}" ]]; then
    : "${CALLBRIDGE_KEY_ALIAS:?Set CALLBRIDGE_KEY_ALIAS together with CALLBRIDGE_KEYSTORE.}"
    "$tools/apksigner" sign --ks "$CALLBRIDGE_KEYSTORE" --ks-key-alias "$CALLBRIDGE_KEY_ALIAS" --out "$out/CallBridge-S24.apk" "$out/aligned.apk"
else
    if [[ ! -f "$out/local-test.keystore" ]]; then
        keytool -genkeypair -keystore "$out/local-test.keystore" -storepass android -keypass android -alias localtest -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Call Bridge local test" -noprompt
    fi
    "$tools/apksigner" sign --ks "$out/local-test.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias localtest --out "$out/CallBridge-S24.apk" "$out/aligned.apk"
fi
"$tools/apksigner" verify --verbose --print-certs "$out/CallBridge-S24.apk"
"$tools/zipalign" -c -p 4 "$out/CallBridge-S24.apk"
echo "Created $out/CallBridge-S24.apk (v$version_name, versionCode $version_code)"
