#!/usr/bin/env bash
# Turns the failures in a Gradle log ($1) into annotations on the run: Kotlin compile errors, failed tests with the line
# after each, and Gradle's own "What went wrong". GitHub keeps at most ten error annotations a step, so lines are
# grouped, six to an annotation.
log="$1"
[ -f "$log" ] || exit 0
grep -E -A2 '^e: |FAILED$| FAILED|What went wrong|AssertionError|Exception:' "$log" | grep -v '^--$' | head -60 > failures.txt
[ -s failures.txt ] || tail -30 "$log" > failures.txt
split -l 6 failures.txt part.
n=0
for f in part.*; do
  n=$((n + 1)); [ "$n" -gt 10 ] && break
  msg=$(sed -e 's/%/%25/g' -e 's/\r//g' "$f" | awk 'BEGIN{ORS="%0A"} {print}')
  echo "::error title=Failure $n::${msg}"
done
exit 1
