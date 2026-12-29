#!/usr/bin/env bash
# Measures release builds of Zpic on the emulator, one after another under the same conditions, and writes a
# Markdown table to perf.md: cold start to first frame, CPU spent in the first seconds after a cold start (drawing
# icons and widgets included), frame times while swiping home and scrolling the app pages, and memory.
#   .github/measure.sh "label=path/to.apk" ["label=path/to.apk" ...]
# An emulator with a software GPU is slower than a phone: compare the columns with each other, not with a phone.
set -u
pkg=com.zpic.launcher
out=perf.md
runs=5

size=$(adb shell wm size | tr -d '\r' | awk -F': ' '/Physical/{print $2}')
W=${size%x*}; H=${size#*x}
cx=$((W / 2))

median() { tr ' ' '\n' | grep -E '^[0-9]+$' | sort -n | awk '{a[NR]=$1} END {if (NR) print a[int((NR+1)/2)]; else print "?"}'; }

# CPU ticks (user + system) the app's process has used, or empty if it isn't running.
cpu() {
  local pid; pid=$(adb shell pidof $pkg | tr -d '\r')
  [ -n "$pid" ] && adb shell cat /proc/$pid/stat | tr -d '\r' | awk '{print $14 + $15}'
}

swipe() { adb shell input swipe "$1" "$2" "$3" "$4" "${5:-250}"; sleep 0.6; }

{
  echo "| Build | Cold start, ms (median of $runs) | CPU in first 6 s, ticks | Frames | Janky | p50 ms | p90 ms | p99 ms | Memory PSS, KB |"
  echo "|---|---|---|---|---|---|---|---|---|"
} > "$out"

{
  echo
  echo "| Build | Gesture | Frames | Janky | p50 ms | p90 ms | p99 ms |"
  echo "|---|---|---|---|---|---|---|"
} > phases.md

for spec in "$@"; do
  label=${spec%%=*}; apk=${spec#*=}
  [ -f "$apk" ] || { echo "| $label | no APK | | | | | | | |" >> "$out"; continue; }
  adb uninstall $pkg > /dev/null 2>&1
  adb install -r -g "$apk" > /dev/null || { echo "| $label | install failed | | | | | | | |" >> "$out"; continue; }
  adb shell am start -W -n $pkg/.MainActivity > /dev/null; sleep 8   # first run: settings, the app list and icons written
  # As a phone ends up after its background compile: the APK's own baseline profile installed (by AndroidX's profile
  # installer, the documented way) and compiled. Compiled before the first run, as this once was, there was no profile
  # yet and nearly everything ran uncompiled.
  adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE $pkg/androidx.profileinstaller.ProfileInstallReceiver > /dev/null 2>&1
  sleep 2
  adb shell am force-stop $pkg
  adb shell cmd package compile -m speed-profile -f $pkg > /dev/null 2>&1
  adb shell am start -W -n $pkg/.MainActivity > /dev/null; sleep 5
  starts=""; cpus=""
  for i in $(seq 1 $runs); do
    adb shell am force-stop $pkg; sleep 2
    t=$(adb shell am start -W -n $pkg/.MainActivity | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}')
    starts="$starts $t"
    sleep 6
    cpus="$cpus $(cpu)"
  done
  # Frames, gesture by gesture, so a slow one can be found: each phase starts from a fresh count.
  phases=""
  phase() {  # name, then the commands to run
    local name=$1; shift
    adb shell dumpsys gfxinfo $pkg reset > /dev/null
    "$@"
    local g; g=$(adb shell dumpsys gfxinfo $pkg | tr -d '\r')
    local f j p50 p90 p99 mx
    f=$(echo "$g" | awk -F': ' '/^Total frames rendered/{print $2; exit}')
    j=$(echo "$g" | awk -F': ' '/^Janky frames:/{print $2; exit}' | awk '{print $1}')
    p50=$(echo "$g" | awk '/^50th percentile/{print $3; exit}' | tr -d 'ms')
    p90=$(echo "$g" | awk '/^90th percentile/{print $3; exit}' | tr -d 'ms')
    p99=$(echo "$g" | awk '/^99th percentile/{print $3; exit}' | tr -d 'ms')
    echo "| $label | $name | ${f:-?} | ${j:-?} | ${p50:-?} | ${p90:-?} | ${p99:-?} |" >> phases.md
  }
  homeSwipes() { for i in 1 2; do swipe $((W * 8 / 10)) $((H / 2)) $((W * 2 / 10)) $((H / 2)); swipe $((W * 2 / 10)) $((H / 2)) $((W * 8 / 10)) $((H / 2)); done; }
  openPages() { swipe $cx $((H * 85 / 100)) $cx $((H * 25 / 100)) 300; sleep 1.5; }
  scrollPages() { for i in 1 2 3 4; do swipe $cx $((H * 75 / 100)) $cx $((H * 30 / 100)) 200; done; for i in 1 2 3 4; do swipe $cx $((H * 30 / 100)) $cx $((H * 75 / 100)) 200; done; }
  closePages() { adb shell input keyevent KEYCODE_BACK; sleep 1.5; }
  arrange() { adb shell input swipe $cx $((H * 45 / 100)) $cx $((H * 45 / 100)) 900; sleep 1.5; adb shell input keyevent KEYCODE_BACK; sleep 1.5; }
  phase "swipe home pages" homeSwipes
  if [ "$spec" = "${@: -1}" ]; then
    # The last build: the first opening of the app pages sampled with simpleperf, to see where those frames go.
    adb shell rm -f /data/local/tmp/open.data
    adb shell simpleperf record --app $pkg -g --duration 4 -f 2000 -o /data/local/tmp/open.data > /dev/null 2>&1 &
    rec=$!
    sleep 1
    phase "open app pages (first, sampled)" openPages
    wait $rec
    adb shell simpleperf report -i /data/local/tmp/open.data --sort comm,symbol --percent-limit 0.4 > open-self.txt 2>&1
    adb shell simpleperf report -i /data/local/tmp/open.data --children --sort comm,symbol --percent-limit 1.5 > open-children.txt 2>&1
  else
    phase "open app pages (first)" openPages
  fi
  phase "scroll app pages" scrollPages
  phase "close app pages" closePages
  phase "open app pages (again)" openPages
  phase "close again" closePages
  phase "hold to arrange, back" arrange
  adb shell dumpsys gfxinfo $pkg reset > /dev/null
  homeSwipes; openPages; scrollPages; closePages
  g=$(adb shell dumpsys gfxinfo $pkg | tr -d '\r')
  frames=$(echo "$g" | awk -F': ' '/^Total frames rendered/{print $2; exit}')
  janky=$(echo "$g" | awk -F': ' '/^Janky frames:/{print $2; exit}')
  p50=$(echo "$g" | awk '/^50th percentile/{print $3; exit}' | tr -d 'ms')
  p90=$(echo "$g" | awk '/^90th percentile/{print $3; exit}' | tr -d 'ms')
  p99=$(echo "$g" | awk '/^99th percentile/{print $3; exit}' | tr -d 'ms')
  pss=$(adb shell dumpsys meminfo $pkg | tr -d '\r' | awk '/TOTAL PSS:/{print $3; exit} /^ *TOTAL /{print $2; exit}')
  echo "| $label | $(echo $starts | median) ($starts ) | $(echo $cpus | median) | ${frames:-?} | ${janky:-?} | ${p50:-?} | ${p90:-?} | ${p99:-?} | ${pss:-?} |" >> "$out"
done
adb uninstall $pkg > /dev/null 2>&1
cat phases.md >> "$out"
# What each APK is made of: its size, and its ten biggest entries (compressed in the download).
for spec in "$@"; do
  label=${spec%%=*}; apk=${spec#*=}
  [ -f "$apk" ] || continue
  { echo; echo "**$label**: $(( $(stat -c%s "$apk") / 1024 )) KiB"; echo '```'
    unzip -lv "$apk" | awk 'NR>3 && $1 ~ /^[0-9]+$/ {printf "%8d KiB packed %8d KiB raw  %s\n", $3/1024, $1/1024, $8}' | sort -rn | head -10
    echo '```'; } >> "$out"
done
cat "$out"
