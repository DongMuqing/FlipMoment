#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ $(uname -m) != aarch64 ]]; then
  echo 'Build host must be Linux ARM64. See docs/BUILD.md.' >&2
  exit 1
fi
U="$PWD/tools/usr"
if [[ ! -x "$U/bin/aapt" || ! -x "${FLIPMOMENT_RUSTC:-$PWD/sdk/local/bin/rustc}" ]]; then
  echo 'Run python3 scripts/prepare.py and python3 scripts/rust_setup.py first.' >&2
  exit 1
fi
export LD_LIBRARY_PATH="$U/lib/aarch64-linux-gnu/android:$U/lib/aarch64-linux-gnu:$U/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
export PATH="$U/bin:$PATH"
J="$U/share/java"
A="$J/com.android.android-23.jar"
mkdir -p build
folder=$(mktemp -d "$PWD/build/run.XXXXXX")
mkdir -p "$folder/classes" "$folder/test"
bash scripts/native.sh "$folder"
json="$J/com.android.json.jar"
javac -encoding UTF-8 -cp "$json" -d "$folder/test" bridge/{Engine,Quote}.java tests/{NativeCheck,QuoteCheck}.java
java -Xcheck:jni -Djava.library.path="$folder/lib/arm64-v8a" -cp "$folder/test" cn.shike.flipmoment.NativeCheck
java -cp "$folder/test:$json" cn.shike.flipmoment.QuoteCheck
if [[ ${LIVE_QUOTE_TEST:-0} == 1 ]]; then
  java -cp "$folder/test:$json" cn.shike.flipmoment.QuoteCheck live
fi
javac -encoding UTF-8 -source 7 -target 7 -Xlint:-options -bootclasspath "$A" -d "$folder/classes" bridge/*.java
# Both UI paths must use the same tested flag, not Android's inherited View.VISIBLE.
for view in Glass MainActivity; do
  javap -p -c -classpath "$folder/classes" "cn.shike.flipmoment.$view" | awk '/Engine.dockVisible:\(\)Z/{ok=1} END{exit !ok}'
done
java -cp "$J/com.android.dx.jar" com.android.dx.command.Main --dex --output="$folder/classes.dex" "$folder/classes"
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$A" -F "$folder/plain.apk"
(cd "$folder" && zip -q plain.apk classes.dex lib/*/libmoment.so)
zipalign -f 4 "$folder/plain.apk" "$folder/ready.apk"
umask 077
# Never generate replacement credentials for an explicitly configured release key.
keys="${FLIPMOMENT_SIGN_DIR:-$PWD/.sign}"
if [[ -z ${FLIPMOMENT_SIGN_DIR:-} && ! -e "$keys" ]]; then
  mkdir "$keys"
  python3 -c 'import secrets;print(secrets.token_hex(24))' > "$keys/pass"
  keytool -genkeypair -storetype PKCS12 -keystore "$keys/signing.p12" -storepass:file "$keys/pass" -alias moment -keyalg RSA -keysize 3072 -validity 12000 -dname 'CN=Flip Moment'
fi
if [[ ! -s "$keys/signing.p12" || ! -s "$keys/pass" ]]; then
  echo 'Incomplete signing directory. Restore the original key and pass file.' >&2
  exit 1
fi
signer(){ java -cp "$J/apksigner.jar:$J/apksig.jar" com.android.apksigner.ApkSignerTool "$@"; }
signer sign --ks "$keys/signing.p12" --ks-pass "file:$keys/pass" --v4-signing-enabled false --out "$folder/FlipMoment.apk" "$folder/ready.apk"
signer verify --verbose "$folder/FlipMoment.apk"
zipalign -c 4 "$folder/FlipMoment.apk"
aapt dump badging "$folder/FlipMoment.apk"
ls -l "$folder/FlipMoment.apk"
