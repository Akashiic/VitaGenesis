#!/usr/bin/env bash
# Reference values of the Nether, the End, the Overworld with its caves and plants, and the structures, computed by the classes of the official 26.4.1 server (nothing is started: no
# world, no EULA). The unit tests compare the backport with the hashes in src/test/resources/parity, bit by bit.
# Usage: tools/parity/parity.sh            compares the committed hashes with the game
#        tools/parity/parity.sh --update   writes them
#        tools/parity/parity.sh --values   also writes every value to build/parity/values: with them there, a failing
#                                          unit test tells the first position that differs
# Needs Java 25 (JAVA25_HOME, or a JDK in /usr/lib/jvm). Downloads the server once (64 MB) to build/parity.
set -euo pipefail
cd "$(dirname "$0")/../.."
SHA1=20079a472e74225dc17f924ae69eb7710b372f58
WORK=$PWD/build/parity
COMMITTED=src/test/resources/parity
JAVA="${JAVA25_HOME:-$(ls -d /usr/lib/jvm/*25* 2>/dev/null | head -1)}/bin/java"
[ -x "$JAVA" ] || { echo "Java 25 not found: set JAVA25_HOME"; exit 1; }

mkdir -p "$WORK"
if [ ! -f "$WORK/server.jar" ]; then
  curl -fsS -o "$WORK/server.jar.part" "https://piston-data.mojang.com/v1/objects/$SHA1/server.jar"
  echo "$SHA1  $WORK/server.jar.part" | sha1sum -c --quiet
  mv "$WORK/server.jar.part" "$WORK/server.jar"
fi
[ -d "$WORK/server" ] || { unzip -q "$WORK/server.jar" 'META-INF/*' -d "$WORK/server.part"; mv "$WORK/server.part" "$WORK/server"; }
CP=$(find "$WORK/server/META-INF/versions" "$WORK/server/META-INF/libraries" -name '*.jar' | paste -sd:)

OUT=$WORK/reference
ARGS=("$OUT")
[ "${1:-}" = --values ] && ARGS+=("$WORK/values")
TOOLS=$PWD/tools/parity
for SOURCE in Reference DecorationReference StructureReference EndCityReference EndDecorationReference BlendReference GroundReference CaveReference SpawnReference; do # the game writes its logs/ where it runs
  (cd "$WORK" && "$JAVA" -cp "$CP" "$TOOLS/$SOURCE.java" "${ARGS[@]}")
done
if [ "${1:-}" = --update ]; then
  mkdir -p "$COMMITTED"
  cp "$OUT"/*.txt "$COMMITTED/"
  echo "written to $COMMITTED"
else
  diff -r "$OUT" "$COMMITTED" && echo "the committed hashes match the game"
fi
