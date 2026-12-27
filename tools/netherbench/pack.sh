#!/usr/bin/env bash
# pack.sh <extracted client pack> <scenarios dir>
# Makes two scenarios for tools/netherbench.sh out of the TEOF client pack (written for 7.9): "teof", as it is, and
# "teof-sem-nl", without Netherlicious. Leaves out the mods that only a client has and the ones that
# tools/netherbench/server.py already put in the base server.
set -euo pipefail
[ $# -eq 2 ] || { sed -n '2,5p' "$0"; exit 2; }
pack=$(realpath "$1"); mkdir -p "$2"; scenarios=$(realpath "$2")
for s in teof teof-sem-nl; do
  [ ! -e "$scenarios/$s" ] || { echo "$scenarios/$s already exists" >&2; exit 1; }
done
mkdir -p "$scenarios/teof/mods"
cp -r "$pack/config" "$scenarios/teof/"
[ ! -d "$pack/falsepattern" ] || cp -r "$pack/falsepattern" "$scenarios/teof/"
for f in "$pack"/mods/*; do
  case "$(basename "$f")" in
    # client only
    *angelica*|*Angelica*|*client*|*Client*|journeymap*|InventoryTweaks*|futura3d*|oceanwaves*|archaicfix*|\
    AkashicCinematic*|teof-inicio*|ReAuth*|*SplashThread*|akashicindex*|akashicfm*|sampler*|Mirai*) ;;
    # in the base server
    lwjgl3ify*|gtnhlib*|+unimixins*|endlessids*|chunkapi*|falsepatternlib*) ;;
    netherlicious*) ;;
    *) cp -r "$f" "$scenarios/teof/mods/" ;;
  esac
done
sed -i 's/forceUseCachedEDDBTrades=true/forceUseCachedEDDBTrades=false/' "$scenarios/teof/config/chromatifixes.cfg"
cp -r "$scenarios/teof" "$scenarios/teof-sem-nl"
cp "$pack"/mods/netherlicious*.jar "$scenarios/teof/mods/"
ls "$scenarios/teof/mods" | wc -l
