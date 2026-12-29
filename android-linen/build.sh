#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
test -n "$SDK"
PLATFORM="$(find "$SDK/platforms" -maxdepth 1 -type d -name 'android-*' | grep -E '/android-[0-9]+$' | sort -V | tail -1)"
BT="$(find "$SDK/build-tools" -maxdepth 1 -type d | grep -E '/[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -1)"
test -f "$PLATFORM/android.jar"
for f in aapt2 d8 zipalign apksigner; do test -x "$BT/$f"; done
mkdir -p build/{test,classes,dex,lib} dist
mvn -q dependency:copy -Dartifact=com.google.zxing:core:3.5.3 -DoutputDirectory="$PWD/build/lib"
ZX="$PWD/build/lib/core-3.5.3.jar"
test -s "$ZX"
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ZX" -d build/test src/com/linencheck/app/Audit.java src/com/linencheck/app/AuditTest.java src/com/linencheck/app/Finance.java src/com/linencheck/app/FinanceTest.java src/com/linencheck/app/Receipt.java src/com/linencheck/app/TariffCheck.java src/com/linencheck/app/ReceiptTest.java src/com/linencheck/app/MeterLogic.java src/com/linencheck/app/MeterTest.java src/com/linencheck/app/ChartMath.java src/com/linencheck/app/ChartTest.java src/com/linencheck/app/CategoryData.java src/com/linencheck/app/CategoryTest.java src/com/linencheck/app/CategoryRowLayout.java src/com/linencheck/app/LocaleText.java src/com/linencheck/app/PlanData.java src/com/linencheck/app/FlowMath.java src/com/linencheck/app/BackupCrypto.java src/com/linencheck/app/FinanceBoardTest.java src/com/linencheck/app/PaymentMath.java src/com/linencheck/app/PaymentTest.java src/com/linencheck/app/AddressData.java src/com/linencheck/app/AddressTest.java src/com/linencheck/app/ScanCodec.java src/com/linencheck/app/ScanCodecTest.java src/com/linencheck/app/HeaderLayout.java src/com/linencheck/app/HeaderLayoutTest.java
java -cp build/test com.linencheck.app.AuditTest | tee dist/test-result.txt
java -cp build/test com.linencheck.app.FinanceTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.ReceiptTest | tee -a dist/test-result.txt
java -cp "build/test:$ZX" com.linencheck.app.ScanCodecTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.MeterTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.ChartTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.CategoryTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.FinanceBoardTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.PaymentTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.AddressTest | tee -a dist/test-result.txt
java -cp build/test com.linencheck.app.HeaderLayoutTest | tee -a dist/test-result.txt
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$PLATFORM/android.jar" --manifest AndroidManifest.xml -o build/unsigned.apk build/res.zip
javac -encoding UTF-8 -source 8 -target 8 -classpath "$PLATFORM/android.jar:$ZX" -d build/classes $(find src -name "*.java" ! -name "*Test.java")
jar cf build/classes.jar -C build/classes .
"$BT/d8" --min-api 26 --lib "$PLATFORM/android.jar" --output build/dex build/classes.jar "$ZX"
zip -j build/unsigned.apk build/dex/classes.dex
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [[ -n "${FINCONTROL_KEYSTORE_B64:-}" || -n "${FINCONTROL_KEYSTORE_PASS:-}" || -n "${FINCONTROL_KEY_PASS:-}" ]]; then
  test -n "${FINCONTROL_KEYSTORE_B64:-}" && test -n "${FINCONTROL_KEYSTORE_PASS:-}" && test -n "${FINCONTROL_KEY_PASS:-}"
  umask 077
  printf '%s' "$FINCONTROL_KEYSTORE_B64" | base64 -d > build/pilot.jks
  trap 'rm -f build/pilot.jks' EXIT
  "$BT/apksigner" sign --ks build/pilot.jks --ks-key-alias pilot --ks-pass env:FINCONTROL_KEYSTORE_PASS --key-pass env:FINCONTROL_KEY_PASS --out dist/FinControl-0.9.10-pilot.apk build/aligned.apk
  echo "Project signing key configured" > dist/signing-mode.txt
else
  keytool -genkeypair -keystore build/pilot.jks -storepass android -keypass android -alias pilot -keyalg RSA -keysize 2048 -validity 365 -dname "CN=LinenCheck Test Build" -noprompt
  "$BT/apksigner" sign --ks build/pilot.jks --ks-pass pass:android --key-pass pass:android --out dist/FinControl-0.9.10-pilot.apk build/aligned.apk
  echo "Temporary pilot signing key; no in-place update from prior pilot" > dist/signing-mode.txt
fi
"$BT/apksigner" verify --verbose --print-certs dist/FinControl-0.9.10-pilot.apk | tee dist/signature.txt
"$BT/aapt2" dump badging dist/FinControl-0.9.10-pilot.apk | tee dist/manifest.txt
sha256sum dist/FinControl-0.9.10-pilot.apk | tee dist/SHA256.txt
