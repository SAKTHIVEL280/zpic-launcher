#!/usr/bin/env bash
# Turns the failures of a Gradle run into annotations on the run, readable without opening the log: each failed test
# (from the JUnit XML results, unit and on-device alike, with any crash its logcat caught) with the start of its error,
# then Kotlin compile errors and Gradle's own "What went wrong" from the log ($1). GitHub keeps at most ten error
# annotations a step.
log="$1"
python3 - "$log" <<'EOF'
import glob, os, re, sys
import xml.etree.ElementTree as ET

out = []
def say(title, lines):
    msg = '\n'.join(l.rstrip('\r') for l in lines).replace('%', '%25').replace('\n', '%0A')
    if msg.strip(): out.append(f'::error title={title}::{msg}')

# Failed tests, unit and on-device. File names may hold spaces ("TEST-test(AVD) - 14.xml").
files = glob.glob('app/build/test-results/**/*.xml', recursive=True) + glob.glob('app/build/outputs/androidTest-results/**/*.xml', recursive=True)
for f in files:
    try: root = ET.parse(f).getroot()
    except Exception: continue
    for case in root.iter('testcase'):
        for fail in case.findall('failure') + case.findall('error'):
            name = case.get('classname', '').split('.')[-1] + '.' + case.get('name', '')
            text = ((fail.get('message') or '') + '\n' + (fail.text or '')).strip()
            lines = [l for l in text.splitlines() if l.strip()][:12]
            # A crash in the app under test shows in the test's own logcat, not its failure.
            for lc in glob.glob(f'app/build/outputs/androidTest-results/**/logcat-*{case.get("name", "")}.txt', recursive=True):
                body = open(lc, encoding='utf-8', errors='replace').read().splitlines()
                for i, l in enumerate(body):
                    if 'FATAL EXCEPTION' in l or 'AndroidRuntime' in l and 'Caused by' in l:
                        lines += ['-- logcat --'] + [re.sub(r'^.*?AndroidRuntime:\s*', '', x) for x in body[i:i + 8]]
                        break
            # Temporary: what the app logged about touches during this test.
            for lc in glob.glob('app/build/outputs/androidTest-results/**/logcat-*.txt', recursive=True):
                body = open(lc, encoding='utf-8', errors='replace').read().splitlines()
                lines += ['-- ' + lc.rsplit('-', 1)[-1] + f' ({len(body)} lines) --'] + [l[-150:] for l in body if 'ZpicTouch' in l][:8]
            say(name, lines)

# Compile errors and Gradle's reason.
log = sys.argv[1] if len(sys.argv) > 1 else ''
if log and os.path.exists(log):
    body = open(log, encoding='utf-8', errors='replace').read().splitlines()
    picked = []
    for i, l in enumerate(body):
        if l.startswith('e: ') or 'What went wrong' in l:
            picked += body[i:i + 4]
    if not picked and not out: picked = body[-20:]
    for k in range(0, min(len(picked), 24), 8):
        say('Build', picked[k:k + 8])

print('\n'.join(out[:10]))
EOF
exit 1
