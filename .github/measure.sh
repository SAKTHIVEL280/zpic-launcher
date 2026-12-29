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

for spec in "$@"; do
  label=${spec%%=*}; apk=${spec#*=}
  [ -f "$apk" ] || { echo "| $label | no APK | | | | | | | |" >> "$out"; continue; }
  adb uninstall $pkg > /dev/null 2>&1
  adb install -r -g "$apk" > /dev/null || { echo "| $label | install failed | | | | | | | |" >> "$out"; continue; }
  # As Google Play does: compiled with the APK's own baseline profile.
  adb shell cmd package compile -m speed-profile -f $pkg > /dev/null 2>&1
  adb shell am start -W -n $pkg/.MainActivity > /dev/null; sleep 8   # first run: settings, the app list and icons written
  starts=""; cpus=""
  for i in $(seq 1 $runs); do
    adb shell am force-stop $pkg; sleep 2
    t=$(adb shell am start -W -n $pkg/.MainActivity | tr -d '\r' | awk -F': ' '/TotalTime/{print $2}')
    starts="$starts $t"
    sleep 6
    cpus="$cpus $(cpu)"
  done
  # Frames: swipe the home pages, open the app pages, scroll them up and down, put them away.
  adb shell dumpsys gfxinfo $pkg reset > /dev/null
  for i in 1 2; do swipe $((W * 8 / 10)) $((H / 2)) $((W * 2 / 10)) $((H / 2)); swipe $((W * 2 / 10)) $((H / 2)) $((W * 8 / 10)) $((H / 2)); done
  swipe $cx $((H * 85 / 100)) $cx $((H * 25 / 100)) 300; sleep 1
  for i in 1 2 3 4; do swipe $cx $((H * 75 / 100)) $cx $((H * 30 / 100)) 200; done
  for i in 1 2 3 4; do swipe $cx $((H * 30 / 100)) $cx $((H * 75 / 100)) 200; done
  adb shell input keyevent KEYCODE_BACK; sleep 1.5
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
cat "$out"
