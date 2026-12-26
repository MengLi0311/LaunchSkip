#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?}" "${BT:?}" "${ANDROID_JAR:?}"
export PATH="$JAVA_HOME/bin:$BT:$PATH"
umask 077
mkdir -p build
D="$(mktemp -d "$PWD/build/run.XXXXXX")"
mkdir -p "$D"/{class,dex,test}
javac -encoding UTF-8 -d "$D/test" src/local/launchskip/{Rules,AdRule,ScanPacer}.java test/local/launchskip/{Checks,PaceChecks}.java
java -cp "$D/test" local.launchskip.Checks
java -cp "$D/test" local.launchskip.PaceChecks
aapt2 compile --dir res -o "$D/res.zip"
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -o "$D/base.apk" "$D/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -d "$D/class" src/local/launchskip/*.java
d8 --lib "$ANDROID_JAR" --min-api 26 --output "$D/dex" "$D/class/local/launchskip/"*.class
(cd "$D/dex"; zip -q -0 "$D/base.apk" classes.dex)
zipalign -p -f 4 "$D/base.apk" "$D/aligned.apk"
if [[ ! -e build/signing.p12 ]]; then
  openssl rand -hex 36 > build/private-pass
  keytool -genkeypair -keystore build/signing.p12 -storetype PKCS12 -alias local -keyalg RSA -keysize 3072 -validity 9000 -dname "CN=LaunchSkip Local Build" -storepass:file build/private-pass
fi
apksigner sign --ks build/signing.p12 --ks-pass file:build/private-pass --ks-key-alias local --out "$D/signed.apk" "$D/aligned.apk"
apksigner verify --verbose "$D/signed.apk"
aapt2 dump permissions "$D/signed.apk"
cp "$D/signed.apk" build/LaunchSkip.apk
