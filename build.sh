#!/usr/bin/env bash
# 构建脚本：需要 JDK 17、android.jar（API 30 即可）、Android build-tools 里的 d8.jar、
# 以及系统里的 aapt / zipalign / apksigner（Ubuntu: apt install aapt zipalign apksigner）。
#
# 用法：
#   AJ=/path/to/android-30/android.jar D8=/path/to/d8.jar bash build.sh
set -e

AJ=${AJ:-android.jar}
D8=${D8:-d8.jar}
JAVAC=${JAVAC:-javac}
JAVA=${JAVA:-java}
KEYSTORE=${KEYSTORE:-debug.keystore}

rm -rf out classes dex && mkdir -p out classes dex

$JAVAC -nowarn -source 8 -target 8 -bootclasspath "$AJ" -d out $(find stub -name '*.java')
$JAVAC -nowarn -source 8 -target 8 -bootclasspath "$AJ" -cp out -d classes $(find src -name '*.java')

$JAVA -cp "$D8" com.android.tools.r8.D8 --min-api 24 --lib "$AJ" --output dex $(find classes -name '*.class')

aapt package -f -M AndroidManifest.xml -S res -A assets -I "$AJ" -F base.apk
(cd dex && aapt add ../base.apk classes.dex)
zipalign -f 4 base.apk aligned.apk

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias dsh -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=DSH Digest"
fi
VER=$(grep -o 'android:versionName="[^"]*"' AndroidManifest.xml | head -1 | sed 's/.*="//;s/"$//')
OUT="dsh-digest-${VER}.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --out "$OUT" aligned.apk
echo "built: $OUT"
