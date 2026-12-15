#!/bin/bash
set -e
export JAVA_HOME=/downloads/android-build/tools/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"
SDK=/downloads/android-build/sdk
BT=$SDK/build-tools/34.0.0
PLATFORM=$SDK/platforms/android-34/android.jar
OUT=${1:-/downloads/HijriCalendar-1.0.apk}
VER=${2:-1.0}
VC=${3:-1}
MIN_SDK=${MIN_SDK:-21}
MANIFEST=${MANIFEST:-AndroidManifest.xml}

rm -rf build
mkdir -p build/gen build/classes build/dex keys

# The Google sign-in redirect scheme is derived from the OAuth client id, which only the Cloud
# console knows. When cloud.properties is present it supplies it; without it the placeholder
# stays and the app reports that the account backup is not set up yet.
if [ -f cloud.properties ]; then
  SCHEME=$(sed -n 's/^redirect_scheme=//p' cloud.properties | head -1)
  if [ -n "$SCHEME" ]; then
    echo "== redirect scheme: $SCHEME =="
    sed "s#com.googleusercontent.apps.REPLACE_WITH_CLIENT_PREFIX#$SCHEME#g" "$MANIFEST" > build/AndroidManifest.xml
    MANIFEST=build/AndroidManifest.xml
  fi
fi

echo "== component check =="
python3 tests/component_check.py "$MANIFEST"

echo "== aapt2 compile =="
$BT/aapt2 compile --dir res -o build/res.zip

echo "== aapt2 link =="
$BT/aapt2 link -o build/base.apk \
  -I "$PLATFORM" \
  --manifest "$MANIFEST" \
  -R build/res.zip \
  --java build/gen \
  --min-sdk-version "$MIN_SDK" --target-sdk-version 34 \
  --version-code "$VC" --version-name "$VER" \
  --auto-add-overlay

echo "== javac =="
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -bootclasspath "$PLATFORM" -classpath "$PLATFORM" \
  -d build/classes @build/sources.txt > build/javac.log 2>&1
STATUS=$?
grep -v "bootstrap class path" build/javac.log || true
if [ $STATUS -ne 0 ]; then echo "javac failed"; exit 1; fi

echo "== d8 =="
find build/classes -name '*.class' > build/classes.txt
$BT/d8 --lib "$PLATFORM" --min-api 21 --output build/dex @build/classes.txt

echo "== package =="
cd build && zip -q -j base.apk dex/classes.dex && cd ..

echo "== zipalign =="
$BT/zipalign -f -p 4 build/base.apk build/aligned.apk

if [ ! -f keys/hijri.jks ]; then
  echo "== keystore =="
  keytool -genkeypair -v -keystore keys/hijri.jks -alias hijri \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -storepass hijri-calendar-2026 -keypass hijri-calendar-2026 \
    -dname "CN=Hijri Calendar, OU=Mobile, O=Aly Muhammad, L=Cairo, C=EG" > /dev/null 2>&1
fi

echo "== sign =="
$BT/apksigner sign --ks keys/hijri.jks --ks-key-alias hijri \
  --ks-pass pass:hijri-calendar-2026 --key-pass pass:hijri-calendar-2026 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT" build/aligned.apk

echo "== verify =="
$BT/apksigner verify --print-certs "$OUT" | head -6
ls -la "$OUT"
$BT/aapt2 dump badging "$OUT" | head -12
