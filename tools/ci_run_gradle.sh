#!/usr/bin/env bash
# Run a Gradle task on CI, tee plain output, and surface compiler/test/lint failures as
# GitHub check-run annotations (escaped per workflow-command rules).
set -uo pipefail

LOG="${GRADLE_STEP_LOG:-/tmp/gradle-step.log}"
./gradlew --no-daemon --stacktrace --console=plain "$@" 2>&1 | tee "$LOG"
status=${PIPESTATUS[0]}
if [ "$status" -eq 0 ]; then
    exit 0
fi

python3 - "$LOG" <<'PY'
import html
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

log_path = Path(sys.argv[1])
text = log_path.read_text(encoding="utf-8", errors="replace") if log_path.exists() else ""


def esc(value: str) -> str:
    return value.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def prop(value: str) -> str:
    return esc(value).replace(":", "%3A").replace(",", "%2C")


def emit(message: str, file: str | None = None, line: int | None = None) -> None:
    message = message.strip()
    if not message:
        return
    if file:
        loc = f" file={prop(file)}" + (f",line={line}" if line else "")
        print(f"::error{loc}::{esc(message[:900])}")
    else:
        print(f"::error::{esc(message[:900])}")


seen: set[str] = set()
count = 0
MAX_ANNOTATIONS = 35


def add(message: str, file: str | None = None, line: int | None = None) -> None:
    global count
    key = f"{file}:{line}:{message[:160]}"
    if count >= MAX_ANNOTATIONS or key in seen:
        return
    seen.add(key)
    emit(message, file, line)
    count += 1


workspace = (Path.cwd() / "").as_posix()

# Kotlin 2.x / KSP / kapt diagnostics: "e: file:///.../File.kt:12:34 message" or "e: /.../File.kt:12:34 message"
diag = re.compile(r"^e:\s+(?:file://)?(/[^\s:]+?):(\d+)(?::\d+)?:?\s+(.*)$")
for raw in text.splitlines():
    m = diag.match(raw.strip())
    if m:
        path, line, msg = m.group(1), int(m.group(2)), m.group(3)
        if path.startswith(workspace):
            path = path[len(workspace):].lstrip("/")
        add(msg, path, line)

# JUnit XML failures (unit tests / Robolectric)
for xml in sorted(Path("app/build/test-results").rglob("TEST-*.xml")):
    try:
        root = ET.parse(xml).getroot()
    except ET.ParseError:
        continue
    for case in root.iter("testcase"):
        for fail in list(case.findall("failure")) + list(case.findall("error")):
            head = (fail.get("message") or (fail.text or "").strip().splitlines() or ["test failed"])[0]
            first_line = (fail.text or "").strip().splitlines()
            where = next((l.strip() for l in first_line if "com.englishmaster.academy" in l), "")
            add(f"{case.get('classname')} > {case.get('name')}: {head}" + (f" [{where}]" if where else ""))

# Android Lint XML (if lint wrote a report before failing)
lint_xml = Path("app/build/reports/lint-results-debug.xml")
if lint_xml.exists():
    try:
        for issue in ET.parse(lint_xml).getroot().iter("issue"):
            if issue.get("severity") not in ("Error", "Fatal"):
                continue
            loc = issue.find("location")
            add(f"Lint {issue.get('id')}: {issue.get('message')}",
                loc.get("file") if loc is not None else None,
                int(loc.get("line", "1")) if loc is not None else None)
    except ET.ParseError:
        pass

# Gradle "What went wrong" block (may contain blank lines, e.g. Kotlin DSL script compilation errors)
what = re.search(
    r"\* What went wrong:\n(.*?)(?=^\* (?:Try:|Get more help)|^BUILD FAILED|\Z)",
    text, flags=re.S | re.M
)
if what:
    lines = [l.rstrip() for l in what.group(1).splitlines() if l.strip()][:28]
    if lines:
        add("Gradle: " + " | ".join(lines[:12])[:850])
        if len(lines) > 12:
            add("Gradle (cont.): " + " | ".join(lines[12:])[:850])
for task in re.findall(r"^> Task (\S+) FAILED$", text, flags=re.M):
    add(f"Task failed: {task}")

if count == 0:
    tail = [l for l in text.splitlines() if l.strip()][-12:]
    add("Gradle step failed (no parsed diagnostic): " + " | ".join(tail)[:850])

print(f"[ci_run_gradle] emitted {count} error annotation(s); see step log for full output.")
PY

exit "$status"
