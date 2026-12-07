#!/usr/bin/env bash
# Builds PockétGuide without Gradle. ./build.sh [data|test|install|release|prerelease]
#   data:    rebuilds assets/data (gen1.*.json, frlg.*.json, gen2.*.json, types.json, world.json) from pret and PokeAPI
#   test:    assembles all music and sound effects (Red/Blue/Yellow and FireRed/LeafGreen) and renders a few to WAV (.build/wav)
#   install: builds and installs with adb
#   release: builds and publishes out/pocket-guide.apk as GitHub release v$(cat VERSION); Obtainium picks it up
#   prerelease: a dev build of the next version: v$(cat VERSION)-dev.N (N counts up), published as a GitHub
#            pre-release from the current commit (must be pushed). Obtainium offers it only with pre-releases on.
set -euo pipefail
cd "$(dirname "$(readlink -f "$0")")"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"; BT="$SDK/build-tools/36.0.0"; JAR="$SDK/platforms/android-36/android.jar"
export JAVA_HOME="${POCKET_JDK:-$HOME/Android/jdk21}"; export PATH="$JAVA_HOME/bin:$PATH"
KEYS=.signing; B=.build   # signing key, its password and the GitHub token: kept here, git-ignored
VERSION="$(cat VERSION)"; CODE="$(( $(date +%s) / 60 ))"   # minutes since 1970: rises with every build, fits Android's limit until 6053
REPO="$(cat "$KEYS/github-repo" 2>/dev/null || true)"
MODE="${1:-}"; PUBLISH=""
case "$MODE" in release|prerelease) PUBLISH=1 ;; esac
if [ -n "$PUBLISH" ] && { ! [[ "$REPO" =~ ^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$ ]] || [ ! -s "$KEYS/github-token" ]; }; then
  echo "Für ./build.sh $MODE fehlen $KEYS/github-repo (Inhalt: besitzer/pocket-guide) oder $KEYS/github-token (siehe README)."; exit 1
fi
if [ "$MODE" = prerelease ]; then
  # the commit must be on GitHub, the release points at it
  git fetch -q origin
  if [ -z "$(git branch -r --contains HEAD)" ]; then echo "Erst pushen: der aktuelle Commit ist noch nicht auf GitHub."; exit 1; fi
  N=1
  while git ls-remote --exit-code --tags origin "refs/tags/v$VERSION-dev.$N" >/dev/null 2>&1; do N=$((N + 1)); done
  VERSION="$VERSION-dev.$N"   # also the APK's version name, so Obtainium sees what is installed
fi
mkdir -p $B/cache
if [ "${1:-}" = data ] || [ ! -s assets/data/gen1.de.json ] || [ ! -s assets/data/frlg.de.json ] || [ ! -s assets/data/gen2.de.json ]; then
  python3 -I tools/gen1.py $B/cache . && python3 -I tools/types.py . && python3 -I tools/kanto.py $B/cache . && python3 -I tools/frlg.py $B/cache . \
    && python3 -I tools/gen2.py $B/cache .
  [ "${1:-}" = data ] && exit 0
fi

rm -rf $B/t && mkdir -p $B/t
javac -nowarn --release 8 -Xlint:-options -encoding UTF-8 -d $B/t $(find src/app/pocketguide/core -name '*.java') test/AudioCheck.java test/GbaCheck.java test/GbcCheck.java
PRET_RB="$(ls $B/cache/pokered-*.tar.gz 2>/dev/null | head -1 || true)"
PRET_FR="$(ls $B/cache/pokefirered-*.tar.gz 2>/dev/null | head -1 || true)"
PRET_C="$(ls $B/cache/pokecrystal-*.tar.gz 2>/dev/null | head -1 || true)"
if [ "${1:-}" = test ]; then
  [ -n "$PRET_RB" ] && [ -n "$PRET_FR" ] || { python3 -I tools/gen1.py $B/cache . && python3 -I tools/frlg.py $B/cache .; }
  PRET_RB="$(ls $B/cache/pokered-*.tar.gz | head -1)"; PRET_FR="$(ls $B/cache/pokefirered-*.tar.gz | head -1)"; mkdir -p $B/wav
  java -cp $B/t AudioCheck "$PRET_RB" $B/wav
  [ -n "$PRET_C" ] || python3 -I tools/gen2.py $B/cache .
  java -cp $B/t GbcCheck "$(ls $B/cache/pokecrystal-*.tar.gz | head -1)" $B/wav
  exec java -cp $B/t GbaCheck "$PRET_FR" $B/wav
fi
[ -n "$PRET_RB" ] && java -cp $B/t AudioCheck "$PRET_RB"
[ -n "$PRET_FR" ] && java -cp $B/t GbaCheck "$PRET_FR"
[ -n "$PRET_C" ] && java -cp $B/t GbcCheck "$PRET_C"

rm -rf $B/apk && mkdir -p $B/apk/{gen,classes,dex}
"$BT/aapt2" compile --dir res -o $B/apk/res.zip
"$BT/aapt2" link -o $B/apk/base.apk -I "$JAR" --manifest AndroidManifest.xml --java $B/apk/gen -A assets \
  --min-sdk-version 31 --target-sdk-version 36 --version-code "$CODE" --version-name "$VERSION" $B/apk/res.zip
javac -nowarn -source 8 -target 8 -Xlint:-options -encoding UTF-8 -bootclasspath "$JAR" -d $B/apk/classes $(find src $B/apk/gen -name '*.java')
"$BT/d8" --release --min-api 31 --lib "$JAR" --output $B/apk/dex $(find $B/apk/classes -name '*.class')
python3 -I -c 'import sys,zipfile; z=zipfile.ZipFile(sys.argv[1],"a",zipfile.ZIP_DEFLATED); z.write(sys.argv[2],"classes.dex"); z.close()' $B/apk/base.apk $B/apk/dex/classes.dex
"$BT/zipalign" -f 4 $B/apk/base.apk $B/apk/aligned.apk

# The signing key: without it later versions cannot update the installed app. Never in the project folder.
if [ ! -f "$KEYS/key.p12" ]; then
  mkdir -p "$KEYS"; chmod 700 "$KEYS"
  (umask 077; head -c 24 /dev/urandom | base64 | tr -d '/+=\n' > "$KEYS/pass")
  keytool -genkeypair -keystore "$KEYS/key.p12" -storetype PKCS12 -storepass:file "$KEYS/pass" -alias pocketguide -keyalg RSA -keysize 3072 -validity 12000 -dname "CN=PocketGuide" >/dev/null 2>&1
  chmod 600 "$KEYS/key.p12"
fi
mkdir -p out
"$BT/apksigner" sign --ks "$KEYS/key.p12" --ks-pass "file:$KEYS/pass" --ks-key-alias pocketguide --out out/pocket-guide.apk $B/apk/aligned.apk
rm -f out/pocket-guide.apk.idsig
"$BT/apksigner" verify --min-sdk-version 31 out/pocket-guide.apk
echo "Fertig: $PWD/out/pocket-guide.apk ($VERSION, $CODE)"
if [ "${1:-}" = install ]; then adb install -r out/pocket-guide.apk; fi
if [ -n "$PUBLISH" ]; then
  # The token goes to curl over stdin: it shows up neither in the process list nor in the project.
  ghapi() { printf 'Authorization: Bearer %s\n' "$(tr -d '\n' < "$KEYS/github-token")" | curl -fsS -H @- -H 'Accept: application/vnd.github+json' "$@"; }
  TAG="v$VERSION"
  if ghapi "https://api.github.com/repos/$REPO/releases/tags/$TAG" >/dev/null 2>&1; then echo "Release $TAG gibt es schon: erst VERSION erhöhen."; exit 1; fi
  NOTES="$(git log -1 --pretty=%B 2>/dev/null | python3 -I -c 'import json,sys; print(json.dumps(sys.stdin.read().strip()))')"
  # As a draft first: a release only becomes visible once it has its APK.
  PRE=false; LATEST=true; TARGET=""
  if [ "$MODE" = prerelease ]; then
    PRE=true; LATEST=false; TARGET=",\"target_commitish\":\"$(git rev-parse HEAD)\""
    NOTES="$(printf 'Dev-Build %s (Vorabversion, %s)\n\n%s' "$VERSION" "$(git rev-parse --short HEAD)" "$(git log -1 --pretty=%B)" | python3 -I -c 'import json,sys; print(json.dumps(sys.stdin.read().strip()))')"
  fi
  ID="$(ghapi -X POST "https://api.github.com/repos/$REPO/releases" -d "{\"tag_name\":\"$TAG\",\"name\":\"PockétGuide $VERSION\",\"body\":$NOTES,\"draft\":true,\"prerelease\":$PRE$TARGET}" | python3 -I -c 'import json,sys; print(json.load(sys.stdin)["id"])')"
  ghapi -H 'Content-Type: application/vnd.android.package-archive' --data-binary @out/pocket-guide.apk \
    "https://uploads.github.com/repos/$REPO/releases/$ID/assets?name=pocket-guide-$VERSION.apk" >/dev/null
  git archive --format=zip --prefix="pocket-guide-$VERSION/" -o "out/pocket-guide-$VERSION-source.zip" HEAD
  ghapi -H 'Content-Type: application/zip' --data-binary @"out/pocket-guide-$VERSION-source.zip" \
    "https://uploads.github.com/repos/$REPO/releases/$ID/assets?name=pocket-guide-$VERSION-source.zip" >/dev/null
  ghapi -X PATCH "https://api.github.com/repos/$REPO/releases/$ID" -d "{\"draft\":false,\"make_latest\":\"$LATEST\"}" >/dev/null
  echo "Veröffentlicht: https://github.com/$REPO/releases/tag/$TAG"
fi
