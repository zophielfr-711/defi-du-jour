#!/usr/bin/env bash
# Construit DefiDuJour.apk (Git Bash, Windows). Usage : ./build.sh <numéro de version>
# La clé de signature reste hors du dépôt : elle est créée une fois, à garder en copie.
set -euo pipefail
cd "$(dirname "$0")"
VERSION="${1:?numéro de version, ex. ./build.sh 3}"
SDK="${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-34/android.jar"
JDK="/c/Program Files/Java/jdk1.8.0_202/bin"
# d8 et apksigner demandent Java 11+ (celui d'Android Studio est incomplet sur ce PC).
for j in "${JAVA11_HOME:-}" "C:/Program Files/Autopsy-4.23.1/jre" "$LOCALAPPDATA/Programs/BurpSuite/jre"; do
  if [ -n "$j" ] && [ -x "$j/bin/java.exe" ]; then export JAVA_HOME="$j"; break; fi
done
KS="$HOME/.android/defi-du-jour.jks"
PASS="$HOME/.android/defi-du-jour.pass"

rm -rf build && mkdir -p build/classes build/test

echo "== tests des règles"
"$JDK/javac" -nowarn -encoding UTF-8 -d build/test src/com/fit/daily/Game.java test/GameTest.java
"$JDK/java" -cp build/test GameTest

echo "== compilation"
"$BT/aapt2.exe" compile --dir res -o build/res.zip
"$BT/aapt2.exe" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
  --min-sdk-version 23 --target-sdk-version 34 --version-code "$VERSION" --version-name "$VERSION" build/res.zip
"$JDK/javac" -nowarn -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$(cygpath -w "$JAR");$(cygpath -w "$BT/core-lambda-stubs.jar")" \
  -d build/classes src/com/fit/daily/*.java
"$BT/d8.bat" --min-api 23 --lib "$JAR" --output build build/classes/com/fit/daily/*.class
(cd build && "$JDK/jar" uf base.apk classes.dex)

if [ ! -f "$KS" ]; then
  echo "== création de la clé de signature"
  head -c 24 /dev/urandom | base64 | tr -d '/+=\n' > "$PASS"
  "$JDK/keytool" -genkeypair -keystore "$(cygpath -w "$KS")" -alias defi -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=DefiDuJour" -storepass:file "$(cygpath -w "$PASS")" -keypass:file "$(cygpath -w "$PASS")"
fi

echo "== signature"
"$BT/zipalign.exe" -f -p 4 build/base.apk build/aligned.apk
"$BT/apksigner.bat" sign --ks "$(cygpath -w "$KS")" --ks-key-alias defi \
  --ks-pass "file:$(cygpath -w "$PASS")" --out build/DefiDuJour.apk build/aligned.apk
"$BT/apksigner.bat" verify build/DefiDuJour.apk
echo "OK : build/DefiDuJour.apk (version $VERSION)"
