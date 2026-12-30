#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/34.0.0:$PATH"
jarfile="$ANDROID_HOME/platforms/android-35/android.jar"
keys="${QUIETFEED_SETUP_KEYS:-$HOME/.quietfeed-setup}"
mkdir -p "$keys" ../downloads
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work"/{classes,dex,assets}
cp ../quietfeed.json "$work/assets/"
test "$(wc -c < ../quietfeed.json)" -le 4096
aapt2 compile --dir res -o "$work/res.zip"
aapt2 link -I "$jarfile" --manifest AndroidManifest.xml -A "$work/assets" "$work/res.zip" -o "$work/plain.apk"
javac --release 11 -classpath "$jarfile" -d "$work/classes" src/*.java
d8 --min-api 28 --lib "$jarfile" --output "$work/dex" "$work"/classes/io/github/sololearny/quietfeed/*.class
(cd "$work/dex"; jar uf ../plain.apk classes.dex)
zipalign -f 4 "$work/plain.apk" "$work/aligned.apk"
if [[ ! -e "$keys/key.p12" && ! -e "$keys/password" ]]; then
    openssl rand -hex 32 > "$keys/password"
    keytool -genkeypair -alias setup -keystore "$keys/key.p12" -storepass:file "$keys/password" -keyalg RSA -keysize 3072 -dname "CN=QuietFeed Setup" -validity 7300
fi
apk=../downloads/QuietFeed-1.0.0.apk
apksigner sign --ks "$keys/key.p12" --ks-pass "file:$keys/password" --v4-signing-enabled false --out "$apk" "$work/aligned.apk"
apksigner verify --verbose --print-certs "$apk"
zipalign -c 4 "$apk"
cmp ../quietfeed.json <(unzip -p "$apk" assets/quietfeed.json)
