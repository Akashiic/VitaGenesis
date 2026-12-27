#!/usr/bin/env bash
# Measures the Nether of a set of mods: ms per chunk with percentiles, chunks made in cascade, and tick times.
#
#   tools/netherbench.sh <server dir> <scenarios dir> <output dir> <scenario> [scenario ...]
#
#   <server dir>     made by tools/netherbench/server.py; copied for each run, never changed
#   <scenarios dir>  one directory per scenario, with what is added to the server: mods/, config/ (both may be missing)
#   <output dir>     receives <scenario>/<seed>/ with the reports, then summary.md and summary.csv
#
# One JVM per scenario and seed, one at a time, alternating the scenarios so that a slow spell of the machine does not
# fall on one of them alone. Refuses to start on a busy machine (LOAD=<n> to change the limit).
# Variables: SEEDS (default "1 2 3"), HEAP (4G), JAVA (java), JFLAGS (e.g. -Dnetherbench.side=16), TIMEOUT (1800 s),
# WORK (where the copies go; default a new directory in /tmp, deleted at the end).
# What is measured: tools/netherbench/README.md
set -euo pipefail
[ $# -ge 4 ] || { sed -n '2,14p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
server=$(realpath "$1"); scenarios=$(realpath "$2"); mkdir -p "$3"; out=$(realpath "$3"); shift 3
jar=$here/../build/netherbench/netherbench.jar
[ -f "$jar" ] || { echo "run ./gradlew netherbenchJar first" >&2; exit 2; }
for s in "$@"; do [ -d "$scenarios/$s" ] || { echo "no scenario $scenarios/$s" >&2; exit 2; }; done
work=${WORK:-$(mktemp -d /tmp/netherbench.XXXXXX)}; mkdir -p "$work"; rm -f -- "$work/stdin"
mkfifo "$work/stdin"; exec 3<> "$work/stdin" # a console that never says anything, nor ends
trap '[ -n "${WORK:-}" ] || rm -rf -- "$work"' EXIT

wait_idle() { # up to five minutes for the load of the last run to fade
  local limit=${LOAD:-0.7} i
  for i in $(seq 60); do
    awk -v l="$limit" '{exit !($1 < l)}' /proc/loadavg && return
    sleep 5
  done
  echo "the machine is busy: load $(cut -d' ' -f1 /proc/loadavg), limit $limit" >&2
  exit 1
}

{
  date -u +"date %FT%TZ"
  echo "cpu $(sed -n 's/^model name.*: //p' /proc/cpuinfo | head -1), $(nproc) threads"
  echo "memory $(awk '/MemTotal/ {printf "%.0f GB", $2 / 1048576}' /proc/meminfo), heap ${HEAP:-4G}"
  echo "java $("${JAVA:-java}" -XshowSettings:properties -version 2>&1 | sed -n 's/ *java.runtime.version = //p')"
  echo "flags ${JFLAGS:-none}"
} > "$out/machine.txt"

failed=0
for seed in ${SEEDS:-1 2 3}; do
  for s in "$@"; do
    d=$work/$s-$seed; report=$out/$s/$seed
    rm -rf -- "$d" "$report"; mkdir -p "$d" "$report"
    cp -r "$server/." "$d/"
    cp -r "$scenarios/$s/." "$d/"
    mkdir -p "$d/mods"; cp "$jar" "$d/mods/"
    # the Overworld is flat and idle: the same small cost in every scenario
    printf '%s\n' online-mode=false "level-seed=$seed" level-type=FLAT generate-structures=true difficulty=2 \
      view-distance=8 max-tick-time=-1 server-port=0 max-players=100 > "$d/server.properties"
    wait_idle
    echo "== $s, seed $seed, load $(cut -d' ' -f1 /proc/loadavg)"
    # shellcheck disable=SC2086
    (cd "$d" && env -u _JAVA_OPTIONS -u JAVA_TOOL_OPTIONS timeout "${TIMEOUT:-1800}" "${JAVA:-java}" \
      -Xms"${HEAP:-4G}" -Xmx"${HEAP:-4G}" -XX:+UseG1GC @java9args.txt -Dfml.queryResult=confirm \
      -Dnetherbench.out="$report" ${JFLAGS:-} -jar server.jar nogui <&3 > "$report/server.log" 2>&1) || true
    if grep -q '^RESULT OK' "$report/summary.txt" 2>/dev/null; then grep '^GEN\|^CASC\|^TICK' "$report/summary.txt"
    else echo "FAILED, see $report/server.log"; failed=1; fi
    [ -n "${WORK:-}" ] || rm -rf -- "$d"
  done
done
python3 "$here/netherbench/summary.py" "$out" "$@"
exit $failed
