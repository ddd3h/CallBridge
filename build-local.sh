#!/usr/bin/env bash
# Offline build once Android SDK platform 35 and build-tools 35.0.0 are installed.
# JDK 17+ is required. Uses a fresh local development signing certificate on first build.
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" ]]; then echo 'Set ANDROID_HOME to your Android SDK.' >&2; exit 1; fi
tools="${BUILD_TOOLS_DIR:-$sdk/build-tools/35.0.0}"
androidjar="$sdk/platforms/android-35/android.jar"
if [[ ! -f "$androidjar" || ! -x "$tools/aapt2" ]];then echo 'Install Android platform 35 and build-tools 35.0.0.' >&2;exit 1;fi
out="$PWD/local-build"
mkdir -p "$out"
rm -rf "$out/classes" "$out/generated" "$out/dex" "$out/testclasses"
mkdir -p "$out"/{classes,generated,dex,testclasses}
sed 's/<manifest /<manifest package="jp.callbridge.s24" android:versionCode="5" android:versionName="0.2.3" /' app/src/main/AndroidManifest.xml > "$out/AndroidManifest.xml"
"$tools/aapt2" compile --dir app/src/main/res -o "$out/res.zip"
"$tools/aapt2" link -I "$androidjar" --manifest "$out/AndroidManifest.xml" --java "$out/generated" --min-sdk-version 29 --target-sdk-version 35 -o "$out/unsigned.apk" "$out/res.zip"
sources=()
while IFS= read -r -d '' src; do sources+=("$src"); done < <(find app/src/main/java "$out/generated" -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -cp "$androidjar" -d "$out/classes" "${sources[@]}"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -cp "$androidjar" -d "$out/testclasses" app/src/main/java/jp/callbridge/s24/{CallClassifier,RingPolicy,CallerName,DisplayPolicy}.java tests/{ClassifierTest,RingTest,CallerNameTest,DisplayTest}.java
java -cp "$out/testclasses" jp.callbridge.s24.ClassifierTest
java -cp "$out/testclasses" jp.callbridge.s24.RingTest
java -cp "$out/testclasses" jp.callbridge.s24.CallerNameTest
java -cp "$out/testclasses" jp.callbridge.s24.DisplayTest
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
if [[ ! -f "$out/local-test.keystore" ]]; then
    keytool -genkeypair -keystore "$out/local-test.keystore" -storepass android -keypass android -alias localtest -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Call Bridge local test" -noprompt
fi
"$tools/apksigner" sign --ks "$out/local-test.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias localtest --out "$out/CallBridge-S24.apk" "$out/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs "$out/CallBridge-S24.apk"
"$tools/zipalign" -c -p 4 "$out/CallBridge-S24.apk"
echo "Created $out/CallBridge-S24.apk"
