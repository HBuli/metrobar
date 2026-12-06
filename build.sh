#!/bin/bash
set -e
export BT=$HOME/android-sdk/build-tools/35.0.0
export AJ=$HOME/android-sdk/platforms/android-36/android.jar
rm -rf build && mkdir -p build/classes build/res
$BT/aapt2 compile --dir res -o build/res 2>/dev/null || true
$BT/aapt2 link -o build/base.apk -I $AJ --manifest AndroidManifest.xml -R build/res/*.flat --auto-add-overlay -A assets 2>&1 | tail -2
javac -source 8 -target 8 -classpath "$AJ:lib/api-82.jar" -d build/classes src/com/hbuli/metrobar/*.java 2>&1 | grep -v "警告" | head -10
jar cf build/classes.jar -C build/classes .
$BT/d8 --lib $AJ --min-api 32 --output build/classes.zip build/classes.jar 2>&1 | tail -2
cd build && rm -f classes.dex && unzip -o -q classes.zip && cd ..
cp build/base.apk build/unsigned.apk
zip -q -j build/unsigned.apk build/classes.dex
$BT/zipalign -f 4 build/unsigned.apk build/aligned.apk
$BT/apksigner sign --ks ../module/build/metrovfix.jks --ks-pass pass:metrov123 --key-pass pass:metrov123 --out MetroBar.apk build/aligned.apk
ls -lh MetroBar.apk
