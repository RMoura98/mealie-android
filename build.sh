#!/usr/bin/env bash
# Builds out/mealie.apk with the Android SDK in ~/android/sdk, inside a
# throwaway JDK container (the host has no Java). Signing key: mealie.keystore
# (keep it: updates must be signed with the same key). Bump versionCode in
# AndroidManifest.xml for each update.
set -euo pipefail
cd "$(dirname "$0")"
if [ ! -f .keystore-pass ]; then (umask 077; head -c 24 /dev/urandom | base64 | tr -d '/+=' > .keystore-pass); fi
KSPASS=$(cat .keystore-pass)
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -e KSPASS="$KSPASS" \
  -v "$HOME/android/sdk:/sdk:ro" -v "$PWD:/w" -w /w eclipse-temurin:21-jdk bash -euc '
BT=/sdk/build-tools/35.0.0; JAR=/sdk/platforms/android-35/android.jar
rm -rf build out; mkdir -p build/classes build/dex build/gen out
if [ ! -f mealie.keystore ]; then
  keytool -genkeypair -keystore mealie.keystore -alias mealie -keyalg RSA -keysize 2048 \
    -validity 36500 -storepass "$KSPASS" -keypass "$KSPASS" -dname "CN=Mealie Ody" >/dev/null
  chmod 600 mealie.keystore
fi
$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -o build/base.apk --manifest AndroidManifest.xml -I $JAR --java build/gen build/res.zip
javac -source 8 -target 8 -Xlint:-options -cp $JAR -d build/classes $(find src build/gen -name "*.java")
$BT/d8 --release --min-api 29 --lib $JAR --output build/dex $(find build/classes -name "*.class")
cp build/base.apk build/unsigned.apk
(cd build/dex && jar uf ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 build/unsigned.apk build/aligned.apk
$BT/apksigner sign --ks mealie.keystore --ks-pass pass:"$KSPASS" --key-pass pass:"$KSPASS" \
  --out out/mealie.apk build/aligned.apk
$BT/apksigner verify --print-certs out/mealie.apk | head -2
$BT/aapt2 dump badging out/mealie.apk | head -3
'
