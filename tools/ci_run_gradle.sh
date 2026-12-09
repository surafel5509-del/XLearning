#!/usr/bin/env bash
# Run a Gradle task on CI, tee plain output, and surface compiler/test/lint failures as
# GitHub check-run annotations (escaped per workflow-command rules).
set -uo pipefail

LOG="${GRADLE_STEP_LOG:-/tmp/gradle-step.log}"
# Plugin-marker resolution ("could not resolve plugin artifact …" / "Plugin [id: …] was not found") is included
# because a flaky plugin-portal response surfaces as a top-level "plugin not found" rather than a transport error.
NETWORK_RE='Could not (download|GET|HEAD|resolve all files for configuration)|Read timed out|Connect timed out|Connection reset|Premature end of Content-Length|Received status code (429|50[0-9])|HTTP response code: (429|50[0-9])|Unable to resolve host|could not resolve plugin artifact|Plugin \[id: [^]]+\] was not found'
: > "$LOG"
HEARTBEAT_PID=""
if [ "${CI:-}" = "true" ]; then
    # GitHub check-runs surface up to ~10 notices per step: emit at most 9 minute-spaced heartbeats so a hung
    # Gradle/test step still reveals its active task, last started test & passed/failed counts before step kill.
    (
        for beat in 1 2 3 4 5 6 7 8 9; do
            sleep 60
            XL_STEP_TAG="$$" python3 - "$LOG" "$beat" "$@" <<'PY' || break
import os
import re
import signal
import subprocess
import sys
from pathlib import Path

log_file, beat, task_args = Path(sys.argv[1]), sys.argv[2], " ".join(sys.argv[3:])
text = log_file.read_text(encoding="utf-8", errors="replace") if log_file.exists() else ""
lines = [l.strip() for l in text.splitlines() if l.strip()]
starts = [l for l in lines if l.startswith("[XL-TEST] START ")]
ends = [l for l in lines if l.startswith("[XL-TEST] END ")]
tasks = [l for l in lines if l.startswith("> Task ")]
diags = [l for l in lines if l.startswith(("e: ", "FAILURE:", "BUILD FAILED", "BUILD SUCCESSFUL"))]
if diags and diags[-1].startswith(("FAILURE:", "BUILD FAILED", "BUILD SUCCESSFUL")):
    sys.exit(0)

def esc(v: str) -> str:
    return v.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")

ended_names = {l.split()[2] for l in ends}
active = [l.split()[2] for l in starts if l.split()[2] not in ended_names]
failed = sum(1 for l in ends if " FAILED" in l)
steps = [l for l in lines if l.startswith("[XL-STEP] ")]
msg = (
    f"[heartbeat {beat}m] {task_args} | task={tasks[-1][7:] if tasks else '(configuring)'}"
    f" | started={len(starts)} ended={len(ends)} failed={failed}"
    f" | active={', '.join(active[-3:]) or '(none)'}"
    f" | lastEnd={ends[-1][13:][:140] if ends else '(none)'}"
    f" | step={steps[-1][10:][:140] if steps else '-'}"
)
print("::notice::" + esc(msg))

# Single-test stall diagnostics: capture a real Test Worker jstack on consecutive stalled beats and stop
# the Gradle client at streak>=3 so annotations publish in ~4 minutes instead of hitting step timeout.
state = Path(f"/tmp/xl-hb-{os.environ.get('XL_STEP_TAG', '0')}.state")
active_key = active[-1] if len(active) == 1 else ""
prev_key, prev_streak = "", 0
if state.exists():
    parts = state.read_text().strip().split("|")
    if len(parts) == 2 and parts[1].isdigit():
        prev_key, prev_streak = parts[0], int(parts[1])
streak = prev_streak + 1 if active_key and active_key == prev_key else (1 if active_key else 0)
state.write_text(f"{active_key}|{streak}")
is_test_task = any("test" in a.lower() for a in sys.argv[3:])
if not (is_test_task and active_key and streak >= 2):
    sys.exit(0)

java_bin = Path(os.environ.get("JAVA_HOME", "")) / "bin"
jps = str(java_bin / "jps") if (java_bin / "jps").exists() else "jps"
jstack = str(java_bin / "jstack") if (java_bin / "jstack").exists() else "jstack"
try:
    procs = subprocess.run([jps, "-l"], capture_output=True, text=True, timeout=10).stdout.splitlines()
except Exception as exc:  # noqa: BLE001
    print(f"::warning::[jstack] jps failed: {esc(str(exc))}")
    sys.exit(0)
worker_pids = [l.split()[0] for l in procs if "GradleWorkerMain" in l]
wrapper_pids = [l.split()[0] for l in procs if "GradleWrapperMain" in l]
dump = ""
for pid in worker_pids[:1]:
    try:
        dump = subprocess.run([jstack, "-l", pid], capture_output=True, text=True, timeout=20).stdout
    except Exception as exc:  # noqa: BLE001
        dump = f"jstack failed: {exc}"
Path(f"/tmp/gradle-jstack-beat{beat}.log").write_text(dump or "(no GradleWorkerMain found: " + " ; ".join(procs) + ")")
summary: list[str] = []
# Robolectric parks "Test worker" on Sandbox.runOnMainThread while the real work/stall is on "main":
# prefer main-thread frames, then Test worker, then any app/Compose-test frames.
for thread_name in ('"main"', '"Test worker"'):
    for block in dump.split("\n\n"):
        if block.startswith(thread_name):
            frames = [l.strip() for l in block.splitlines() if l.strip()]
            code_frames = [f for f in frames[1:] if f.startswith("at ")][:9]
            summary = [f"{thread_name} {frames[1] if len(frames) > 1 else ''}".strip()] + code_frames
            break
    if summary:
        break
if not summary:
    interesting = [
        l.strip() for l in dump.splitlines()
        if any(k in l for k in ("englishmaster", "androidx.compose.ui.test", "Robolectric", "performScroll", "ModalBottomSheet"))
    ]
    summary = interesting[:12] or [l.strip() for l in dump.splitlines() if l.strip()][:6]
head = f"[jstack beat={beat} streak={streak}] {active_key.split('#')[-1]} :: " + " <- ".join(
    s.removeprefix("at ") for s in summary[:10]
)
print("::warning::" + esc(head[:900]))
if streak >= 3:
    print(f"::error::[test-watchdog] {esc(active_key)} made no progress for {streak} minutes; captured /tmp/gradle-jstack-beat{beat}.log and stopping stalled Gradle run.")
    for pid in wrapper_pids:
        try:
            os.kill(int(pid), signal.SIGTERM)
        except OSError:
            pass
    for pid in worker_pids:
        try:
            os.kill(int(pid), signal.SIGTERM)
        except OSError:
            pass
    sys.exit(0)
PY
        done
    ) &
    HEARTBEAT_PID=$!
fi
stop_heartbeat() {
    if [ -n "$HEARTBEAT_PID" ]; then
        kill "$HEARTBEAT_PID" 2>/dev/null || true
        pkill -P "$HEARTBEAT_PID" 2>/dev/null || true
        wait "$HEARTBEAT_PID" 2>/dev/null || true
        HEARTBEAT_PID=""
    fi
    rm -f "/tmp/xl-hb-$$.state"
}
trap stop_heartbeat EXIT

status=1
for attempt in 1 2 3 4; do
    ./gradlew --no-daemon --stacktrace --console=plain \
        -Dorg.gradle.internal.http.connectionTimeout=60000 \
        -Dorg.gradle.internal.http.socketTimeout=120000 \
        "$@" 2>&1 | tee "$LOG"
    status=${PIPESTATUS[0]}
    if [ "$status" -eq 0 ]; then
        stop_heartbeat
        exit 0
    fi
    # Retry ONLY transient repository/transport failures (incl. Maven Central HTTP 429 on large SDK jars),
    # never compiler errors or test/lint failures: up to 4 attempts with 20s / 40s / 60s backoff.
    if [ "$attempt" -lt 4 ] && grep -Eq "$NETWORK_RE" "$LOG" && ! grep -Eq '^e: ' "$LOG"; then
        backoff=$((attempt * 20))
        echo "::notice::Transient Gradle repository/network failure on attempt $attempt; retrying in ${backoff}s..."
        sleep "$backoff"
        continue
    fi
    break
done
stop_heartbeat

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


# GitHub displays at most ~10 error + ~10 warning workflow annotations per step:
# keep one primary diagnostic per (file, line) as ::error, spill distinct cascades to ::warning.
by_location: dict[tuple[str | None, object], tuple[str | None, int | None, str]] = {}
GENERIC_PREFIXES = ("Cannot infer type", "Unresolved reference. None of the following", "Argument type mismatch", "Overload resolution ambiguity")


def add(message: str, file: str | None = None, line: int | None = None, tag: str = "") -> None:
    message = message.strip()
    if not message:
        return
    # Distinct non-file messages (or distinct lint IDs on the same line) must never overwrite each other.
    key: tuple[str | None, object] = (file, (line, tag) if file else message[:220])
    prev = by_location.get(key)
    if prev is None or (prev[2].startswith(GENERIC_PREFIXES) and not message.startswith(GENERIC_PREFIXES)):
        by_location[key] = (file, line, message)


def flush() -> int:
    items = list(by_location.values())
    # File-pinned compiler/lint diagnostics get primary error slots; test failures & summaries use remaining slots.
    file_items = [it for it in items if it[0] is not None]
    other_items = [it for it in items if it[0] is None]
    ordered = file_items + other_items
    n_err = 0
    warn_budget = 10
    for file, line, msg in ordered:
        if n_err < 10:
            if file:
                emit(msg, file, line)
            else:
                emit(msg)
            n_err += 1
        elif warn_budget > 0:
            loc = f" file={prop(file)}" + (f",line={line}" if line else "") if file else ""
            print(f"::warning{loc}::(additional diagnostic) {esc(msg[:900])}")
            warn_budget -= 1
    return n_err


workspace = (Path.cwd() / "").as_posix()

# Kotlin 2.x / KSP / kapt diagnostics: "e: file:///.../File.kt:12:34 message" or "e: /.../File.kt:12:34 message"
diag = re.compile(r"^e:\s+(?:file://)?(/[^\s:]+?):(\d+)(?::\d+)?:?\s+(.*)$")
log_lines = text.splitlines()
for idx, raw in enumerate(log_lines):
    m = diag.match(raw.strip())
    if m:
        path, line, msg = m.group(1), int(m.group(2)), m.group(3)
        if path.startswith(workspace):
            path = path[len(workspace):].lstrip("/")
        # Kotlin 2.x prints candidate lists / expected-vs-actual details on following non-task lines;
        # keep them (joined) so GitHub annotations don't stop at "None of the following candidates...".
        extra: list[str] = []
        for nxt in log_lines[idx + 1 : idx + 9]:
            s = nxt.strip()
            if not s or s.startswith(("e: ", "w: ", "> Task", "> ", "FAILURE:", "* What")):
                if extra:
                    break
                if not s:
                    continue
                break
            extra.append(s)
            if sum(len(x) for x in extra) > 500:
                break
        if extra:
            msg = msg + " | " + " | ".join(extra)
        add(msg, path, line)

# JUnit XML failures (unit tests / Robolectric)
for xml in sorted(Path("app/build/test-results").rglob("TEST-*.xml")):
    try:
        root = ET.parse(xml).getroot()
    except ET.ParseError:
        continue
    sysout = root.findtext("system-out") or ""
    class_steps = [l.strip() for l in sysout.splitlines() if l.strip().startswith("[XL-STEP] ")]
    log_steps = [l.strip() for l in log_lines if l.strip().startswith("[XL-STEP] ")]
    for case in root.iter("testcase"):
        for fail in list(case.findall("failure")) + list(case.findall("error")):
            body_lines = [l.strip() for l in (fail.text or "").splitlines() if l.strip()]
            attr_lines = [l.strip() for l in (fail.get("message") or "").splitlines() if l.strip()]
            exc_prefix = re.compile(r"^(?:Caused by:\s*)?(?:[a-zA-Z_$][\w$]*\.)*(?:AssertionError|AssertionFailedError|ComparisonFailure|IllegalStateException|IllegalArgumentException|RuntimeException|TimeoutException|ComposeTimeoutException|NullPointerException|Exception|Error):\s*")

            def is_noise(line: str) -> bool:
                return line.startswith((
                    "at ", "java.", "org.", "com.google.common.truth", "kotlin.",
                    "Semantics tree:", "Printing with ", "Node #", "|-", "`-",
                )) or set(line) <= set("|-`'# .()")
            # Prefer the headline exception/timeout message over multi-line semantics dumps and stack frames;
            # strip "java.lang.AssertionError: " / "Caused by: ..." prefixes so real timeout messages survive.
            candidates: list[str] = []
            for l in attr_lines + body_lines:
                if is_noise(l):
                    continue
                cleaned = exc_prefix.sub("", l).strip()
                if cleaned and not is_noise(cleaned) and cleaned not in candidates:
                    candidates.append(cleaned)
            dump_hint = next((l for l in attr_lines + body_lines if l.startswith(("Node #", "|-Node"))), "")
            if not candidates and dump_hint:
                candidates = [attr_lines[0] if attr_lines else "test failed", dump_hint]
            if not candidates:
                # Never mask an infrastructure/bootstrap failure (e.g. Robolectric SDK jar resolution) as
                # "test failed": keep the raw JUnit message + Caused-by / non-frame body lines verbatim.
                raw_pool = attr_lines + [
                    l for l in body_lines
                    if not l.startswith("at ") and not set(l) <= set("|-`'# .()")
                ]
                candidates = list(dict.fromkeys(raw_pool))[:4] or ["test failed (empty JUnit failure element)"]
            head = " | ".join(dict.fromkeys(candidates))[:520] or "test failed"
            where = next((l for l in body_lines if l.startswith("at com.englishmaster.academy")), "")
            steps_hint = " // ".join(s[10:][:110] for s in (class_steps or log_steps)[-2:])
            add(
                f"{case.get('classname')} > {case.get('name')}: {head}"
                + (f" [{where}]" if where else "")
                + (f" | steps: {steps_hint}" if steps_hint else "")
            )

# Android Lint XML (if lint wrote a report before failing)
for lint_xml in [
    Path("app/build/reports/lint-results-debug.xml"),
    Path("app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.xml"),
]:
    if not lint_xml.exists():
        continue
    try:
        from collections import Counter
        root = ET.parse(lint_xml).getroot()
        issues = list(root.iter("issue"))
        for issue in issues:
            if issue.get("severity") not in ("Error", "Fatal"):
                continue
            loc = issue.find("location")
            fpath = loc.get("file") if loc is not None else None
            if fpath and fpath.startswith(workspace):
                fpath = fpath[len(workspace):].lstrip("/")
            add(f"Lint {issue.get('id')}: {issue.get('message')}",
                fpath,
                int(loc.get("line", "1")) if loc is not None else None,
                tag=issue.get("id") or "")
        warn_counts = Counter(i.get("id") for i in issues if i.get("severity") not in ("Error", "Fatal"))
        if warn_counts:
            summary = ", ".join(f"{k}:{v}" for k, v in warn_counts.most_common(18))
            print(f"::notice::Lint non-fatal findings ({sum(warn_counts.values())}): {esc(summary)}")
        break
    except ET.ParseError:
        pass

# Gradle "What went wrong" block (may contain blank lines, e.g. Kotlin DSL script compilation errors)
what = re.search(
    r"\* What went wrong:\n(.*?)(?=^\* (?:Try:|Get more help)|^BUILD FAILED|\Z)",
    text, flags=re.S | re.M
)
if what:
    lines = [l.rstrip() for l in what.group(1).splitlines() if l.strip()][:28]
    causes = [l.strip() for l in text.splitlines() if re.search(r"Caused by:|timed out|Connection reset|status code \d+|PKIX|SSL", l)]
    if causes:
        lines += ["root causes: " + " ; ".join(dict.fromkeys(causes))[:400]]
    if lines:
        add("Gradle: " + " | ".join(lines[:12])[:850])
        if len(lines) > 12:
            add("Gradle (cont.): " + " | ".join(lines[12:])[:850])
if not any(v[0] is not None for v in by_location.values()):
    tasks = re.findall(r"^> Task (\S+) FAILED$", text, flags=re.M)
    if tasks:
        add("Task failed: " + ", ".join(dict.fromkeys(tasks)))

ci_notes = [l.strip() for l in text.splitlines() if l.strip().startswith("[XL-CI]")]
for note in ci_notes[-2:]:
    print("::notice::" + esc(note))
if not by_location:
    tail = [l for l in text.splitlines() if l.strip()][-12:]
    add("Gradle step failed (no parsed diagnostic): " + " | ".join(tail)[:850])

emitted = flush()
print(f"[ci_run_gradle] parsed {len(by_location)} unique location(s); emitted {emitted} primary error annotation(s).")
PY

exit "$status"
