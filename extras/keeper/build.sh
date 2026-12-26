#!/usr/bin/env bash
# Builds and signs keeper.apk (the «حارس الأزرار» helper) with the official build-tools in C:/UrTV-sdk.
set -euo pipefail
: "${KS_PASS:?set KS_PASS to a password for your own signing key}"
cd "$(dirname "$0")"
BT=C:/UrTV-sdk/bt/android-11; JAR=C:/UrTV-sdk/pf/android-11/android.jar
[ -d "$BT" ] || BT=$(ls -d C:/UrTV-sdk/bt/*/ | head -1)
rm -rf out; mkdir -p out/classes out/dex
"$BT/aapt2.exe" compile --dir res -o out/res.zip
"$BT/aapt2.exe" link -o out/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml --java out/gen out/res.zip
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d out/classes src/sa/mylink/keeper/*.java out/gen/sa/mylink/keeper/R.java 2>/dev/null || javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d out/classes src/sa/mylink/keeper/*.java out/gen/sa/mylink/keeper/R.java
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --min-api 21 --lib "$JAR" --output out/dex out/classes/sa/mylink/keeper/*.class
(cd out/dex && jar uf ../unsigned.apk classes.dex)
"$BT/zipalign.exe" -f 4 out/unsigned.apk out/aligned.apk
[ -f keeper.keystore ] || keytool -genkeypair -keystore keeper.keystore -storepass "$KS_PASS" -keypass "$KS_PASS" -alias w -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Keeper >/dev/null 2>&1
java -jar "$BT/lib/apksigner.jar" sign --ks keeper.keystore --ks-pass "pass:$KS_PASS" --out keeper.apk out/aligned.apk
echo built: $(ls -la keeper.apk)
