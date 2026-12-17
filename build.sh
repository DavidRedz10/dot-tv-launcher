#!/bin/sh
# Compila out/tvhome.apk. Necesita JDK y Android SDK (ANDROID_HOME, plataforma 34, build-tools 34.0.0).
# En Ubuntu también sirve: apt install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -e
cd "$(dirname "$0")"
rm -rf out; mkdir -p out/classes out/dex
if [ -n "$ANDROID_HOME" ]; then
  BT=$ANDROID_HOME/build-tools/34.0.0; JAR=$ANDROID_HOME/platforms/android-34/android.jar
  AAPT=$BT/aapt; ALIGN=$BT/zipalign; SIGN=$BT/apksigner
else
  JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
  AAPT=aapt; ALIGN=zipalign; SIGN=apksigner
fi
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d out/classes src/com/davidredz/dotos/*.java
if [ -n "$ANDROID_HOME" ]; then "$BT/d8" --min-api 22 --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
else dalvik-exchange --dex --min-sdk-version=26 --output=out/dex/classes.dex out/classes; fi
"$AAPT" package -f -M AndroidManifest.xml -S res -A assets -I "$JAR" -F out/unsigned.apk
(cd out/dex && zip -q ../unsigned.apk classes.dex)
"$ALIGN" -f 4 out/unsigned.apk out/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass dotos123 -keypass dotos123 -alias dotos \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=dotos" >/dev/null 2>&1
"$SIGN" sign --ks key.jks --ks-pass pass:dotos123 --out out/tvhome.apk out/aligned.apk
echo "Listo: out/tvhome.apk"
