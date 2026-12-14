#!/usr/bin/env bash
# Turns the failures of a Gradle run into annotations on the run, readable without opening the log: each failed test
# (from the JUnit XML results, unit and on-device alike) with the start of its error, then Kotlin compile errors and
# Gradle's own "What went wrong" from the log ($1). GitHub keeps at most ten error annotations a step.
log="$1"
n=0
say() { n=$((n + 1)); [ "$n" -gt 10 ] && return; printf '::error title=%s::%s\n' "$1" "$(printf '%s' "$2" | sed -e 's/%/%25/g' -e 's/\r//g' | awk 'BEGIN{ORS="%0A"} {print}')"; }

# Failed tests, one annotation each.
for xml in $(find app/build -path '*test-results*' -name 'TEST-*.xml' 2>/dev/null; find app/build -path '*androidTest-results*' -name '*.xml' 2>/dev/null); do
  python3 - "$xml" <<'EOF' > failed.txt
import sys, xml.etree.ElementTree as ET
try: root = ET.parse(sys.argv[1]).getroot()
except Exception: sys.exit()
for case in root.iter('testcase'):
    for f in list(case.findall('failure')) + list(case.findall('error')):
        text = (f.get('message') or '') + '\n' + (f.text or '')
        lines = [l for l in text.strip().splitlines() if l.strip()][:14]
        print('@@' + case.get('classname', '').split('.')[-1] + '.' + case.get('name', ''))
        print('\n'.join(lines))
EOF
  title=""; body=""
  while IFS= read -r line; do
    if [[ "$line" == @@* ]]; then [ -n "$title" ] && say "$title" "$body"; title="${line#@@}"; body=""; else body+="$line"$'\n'; fi
  done < failed.txt
  [ -n "$title" ] && say "$title" "$body"
done

# No result files found: the failures from the HTML reports instead (each failed test's stack trace sits in a <pre>).
if [ "$n" -eq 0 ]; then
  for html in $(find app/build/reports -path '*classes*' -name '*.html' 2>/dev/null); do
    python3 - "$html" <<'EOF' > failed.txt
import sys, re, html
t = open(sys.argv[1], encoding='utf-8', errors='replace').read()
name = sys.argv[1].rsplit('/', 1)[-1].replace('.html', '').split('.')[-1]
for i, pre in enumerate(re.findall(r'<pre[^>]*>(.*?)</pre>', t, re.S)):
    lines = [l for l in html.unescape(re.sub(r'<[^>]+>', '', pre)).splitlines() if l.strip()][:14]
    if lines: print('@@' + name + ' ' + str(i + 1)); print('\n'.join(lines))
EOF
    title=""; body=""
    while IFS= read -r line; do
      if [[ "$line" == @@* ]]; then [ -n "$title" ] && say "$title" "$body"; title="${line#@@}"; body=""; else body+="$line"$'\n'; fi
    done < failed.txt
    [ -n "$title" ] && say "$title" "$body"
  done
  [ "$n" -eq 0 ] && say "Result files" "$(find app/build/outputs app/build/reports -path '*ndroidTest*' -type f 2>/dev/null | head -20; echo '(end of list)')"
fi

# Compile errors and Gradle's reason.
if [ -f "$log" ]; then
  grep -E -A3 '^e: |What went wrong' "$log" | grep -v '^--$' | head -24 > rest.txt
  [ -s rest.txt ] || tail -20 "$log" > rest.txt
  split -l 8 rest.txt part.
  for f in part.*; do say "Build" "$(cat "$f")"; done
fi
exit 1
