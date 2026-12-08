#!/usr/bin/env python3
"""Static cross-check for Kotlin sources when Android SDK / Gradle cannot run in the sandbox.

This is NOT a replacement for `./gradlew :app:compileDebugKotlin` / `lint` / unit tests. It checks:
  1. Internal `com.englishmaster.academy.*` imports resolve to declared top-level symbols.
  2. `EnumType.CONSTANT` references exist in the project's enum declarations.
  3. Named arguments in `Type(...)` constructor calls match primary-constructor / copy parameters.
  4. Common Compose symbols (`Alignment`, `dp`, `sp`, `FontWeight`, `Arrangement`, `PaddingValues`,
     `TextOverflow`, `KeyboardOptions`, `ClipboardManager`, `FontStyle`, `TextDecoration`) are imported
     when used without a matching wildcard import.
  5. `FlowRow` / `FlowColumn` usage has `@OptIn(ExperimentalLayoutApi::class)` or file-level opt-in.
  6. Known stale identifiers (regression guard for API renames).
  7. Composable-only reads (`rememberIllustration*`, `academyBrand`, `pastelColors`, `LocalAcademyUi.current`)
     are not evaluated directly in non-composable `Lazy*` DSL builders outside `item`/`items`/`itemsIndexed`.
  8. No concatenated `import ...import ...` lines from scripted edits.

Scopes app/src/main/java plus app/src/test and app/src/androidTest against main symbols.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app" / "src"
MAIN = SRC / "main" / "java"
PKG_PREFIX = "com.englishmaster.academy"

MODS = (
    r"(?:(?:public|internal|private|protected|sealed|abstract|open|final|inline|suspend|tailrec|"
    r"operator|infix|external|expect|actual|data|enum|annotation|value|const|lateinit|override|"
    r"crossinline|noinline|vararg|reified)\s+)*"
)
DECL_RE = re.compile(
    rf"^(?:@[^\n]+\n)*[ \t]*{MODS}(class|interface|object|fun|val|var|typealias)\s+"
    r"(?:<[^>\n]+>\s+)?(?:[\w.<>?]+\.)?(\w+)",
    re.M,
)
PARAM_NAME_RE = re.compile(rf"\b(?:vararg\s+|noinline\s+|crossinline\s+)*(?:val\s+|var\s+)?(\w+)\s*:")


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.S)
    text = re.sub(r"//[^\n]*", "", text)
    return text


def split_top_level(s: str, sep: str = ",") -> list[str]:
    out, cur, depth, in_str = [], [], 0, False
    i = 0
    while i < len(s):
        c = s[i]
        if in_str:
            cur.append(c)
            if c == "\\" and i + 1 < len(s):
                cur.append(s[i + 1])
                i += 1
            elif c == '"':
                in_str = False
        else:
            if s.startswith('"""', i):
                end = s.find('"""', i + 3)
                end = len(s) if end < 0 else end + 3
                cur.append(s[i:end])
                i = end
                continue
            if c == '"':
                in_str = True
                cur.append(c)
            elif c in "([{":
                depth += 1
                cur.append(c)
            elif c == "<" and not s[max(0, i - 1):i + 2] in ("<=",):
                depth += 1
                cur.append(c)
            elif c in ")]":
                depth -= 1
                cur.append(c)
            elif c == ">" and i > 0 and s[i - 1] != "-" and depth > 0:
                depth -= 1
                cur.append(c)
            elif c == sep and depth == 0:
                out.append("".join(cur))
                cur = []
            else:
                cur.append(c)
        i += 1
    if cur:
        out.append("".join(cur))
    return out


def matching_paren(text: str, open_idx: int) -> int:
    depth = 0
    i = open_idx
    in_str = False
    while i < len(text):
        c = text[i]
        if in_str:
            if c == "\\":
                i += 1
            elif c == '"':
                in_str = False
        else:
            if s3 := text.startswith('"""', i):
                end = text.find('"""', i + 3)
                i = len(text) if end < 0 else end + 3
                continue
            if c == '"':
                in_str = True
            elif c == "(":
                depth += 1
            elif c == ")":
                depth -= 1
                if depth == 0:
                    return i
        i += 1
    return -1


STALE = [
    "playbackSpeed", "recognizedText", "missingWords", "OFFLINE_RECOGNITION_READY",
    "ONLINE_RECOGNIZER_ONLY", "IssueSeverity.AWKWARD", "IssueSeverity.INAPPROPRIATE",
    "::speaker.isInitialized", "::container.isInitialized }", "setMistakeResolved",
    "androidx.compose.material.ripple.ripple", "sheetGesturesEnabled =",
]

LAZY_BUILDERS = {"LazyColumn", "LazyRow", "LazyVerticalGrid", "LazyHorizontalGrid"}
COMPOSABLE_ONLY_RE = re.compile(
    r"(?<![\w.])(?:rememberIllustration(?:Snapshot|Services)\s*\(|rememberIllustrationBitmap\s*\(|"
    r"pastelColors\s*\(|academyBrand\b|LocalAcademyUi\.current|LocalAcademyBrand\.current)"
)
NEUTRAL_BLOCKS = {"", "when", "if", "else", "try", "catch", "finally", "for", "forEach", "run", "apply", "also"}


def mask_strings(text: str) -> str:
    """Blank string/template contents while preserving length, newlines and code outside strings."""
    out = list(text)
    i, n = 0, len(text)
    while i < n:
        if text.startswith('"""', i):
            end = text.find('"""', i + 3)
            end = n if end < 0 else end + 3
            for j in range(i, end):
                if out[j] != "\n":
                    out[j] = " "
            i = end
        elif text[i] == '"':
            j = i + 1
            while j < n:
                if text[j] == "\\":
                    j += 2
                    continue
                if text[j] == '"' or text[j] == "\n":
                    break
                j += 1
            end = min(j + 1, n)
            for k in range(i, end):
                if out[k] != "\n":
                    out[k] = " "
            i = end
        elif text[i] == "'" and i + 2 < n:
            j = i + 2 if text[i + 1] != "\\" else i + 3
            if j < n and text[j] == "'":
                for k in range(i, j + 1):
                    out[k] = " "
                i = j + 1
                continue
            i += 1
        else:
            i += 1
    return "".join(out)


def paren_close_to_open(masked: str) -> dict[int, int]:
    stack: list[int] = []
    out: dict[int, int] = {}
    for m in re.finditer(r"[()]", masked):
        if m.group(0) == "(":
            stack.append(m.start())
        elif stack:
            out[m.start()] = stack.pop()
    return out


def _ident_before(masked: str, pos: int) -> str:
    j = pos - 1
    while j >= 0 and masked[j].isspace():
        j -= 1
    if j >= 0 and masked[j] == ">":
        depth = 1
        j -= 1
        while j >= 0 and depth:
            if masked[j] == ">":
                depth += 1
            elif masked[j] == "<":
                depth -= 1
            j -= 1
        while j >= 0 and masked[j].isspace():
            j -= 1
    end = j + 1
    while j >= 0 and (masked[j].isalnum() or masked[j] == "_"):
        j -= 1
    return masked[j + 1:end]


def brace_label(masked: str, open_idx: int, close_to_open: dict[int, int]) -> str:
    j = open_idx - 1
    while j >= 0 and masked[j].isspace():
        j -= 1
    if j < 0:
        return ""
    if masked[j] == ")":
        op = close_to_open.get(j)
        if op is not None:
            return _ident_before(masked, op) or "<call>"
        return "<call>"
    if masked[j] in ("=", ",", "("):
        # Lambda passed as an argument (e.g. key = { ... }); not a trailing composable content slot.
        head = masked[max(0, j - 20):j]
        if re.search(r"\b->\s*$", head):
            return ""
        return "<arg>"
    if masked[j] == ">" and j > 0 and masked[j - 1] == "-":
        return ""
    # Trailing-lambda shorthand without parentheses: `item {`, `when (...) {` handled above, `else {`, etc.
    ident = _ident_before(masked, open_idx)
    return ident or "<block>"


def enclosing_brace_labels(masked: str, upto: int, close_to_open: dict[int, int]) -> list[str]:
    """Labels of currently-open `{` blocks from innermost to outermost at offset `upto`."""
    stack: list[str] = []
    for m in re.finditer(r"[{}]", masked[:upto]):
        if m.group(0) == "{":
            stack.append(brace_label(masked, m.start(), close_to_open))
        elif stack:
            stack.pop()
    return list(reversed(stack))


IMPORT_RULES = {
    "Alignment": "androidx.compose.ui.Alignment",
    "Arrangement": "androidx.compose.foundation.layout.Arrangement",
    "FontWeight": "androidx.compose.ui.text.font.FontWeight",
    "FontStyle": "androidx.compose.ui.text.font.FontStyle",
    "TextOverflow": "androidx.compose.ui.text.style.TextOverflow",
    "TextAlign": "androidx.compose.ui.text.style.TextAlign",
    "TextDecoration": "androidx.compose.ui.text.style.TextDecoration",
    "KeyboardOptions": "androidx.compose.foundation.text.KeyboardOptions",
    "KeyboardActions": "androidx.compose.foundation.text.KeyboardActions",
    "ModalBottomSheet": "androidx.compose.material3.ModalBottomSheet",
    "rememberModalBottomSheetState": "androidx.compose.material3.rememberModalBottomSheetState",
}


def main() -> int:
    main_files = sorted(MAIN.rglob("*.kt"))
    test_files = sorted((SRC / "test").rglob("*.kt")) + sorted((SRC / "androidTest").rglob("*.kt"))
    files = main_files + [f for f in test_files if f.exists()]
    raw = {f: f.read_text(encoding="utf-8") for f in files if f.exists()}
    clean = {f: strip_comments(t) for f, t in raw.items()}

    pkg_decls: dict[str, set[str]] = {}
    type_pkgs: dict[str, set[str]] = {}
    enums: dict[str, set[str]] = {}
    ctors: dict[str, set[str]] = {}
    fun_params: dict[str, list[set[str]]] = {}

    for f, txt in clean.items():
        m = re.search(r"^package\s+([\w.]+)", txt, re.M)
        if not m:
            continue
        pkg = m.group(1)
        decls = pkg_decls.setdefault(pkg, set())
        for dm in DECL_RE.finditer(txt):
            kind, name = dm.group(1), dm.group(2)
            decls.add(name)
            if kind in ("class", "interface", "object"):
                type_pkgs.setdefault(name, set()).add(pkg)

        # Enums: gather constants before the first ';' or method/val in body
        for em in re.finditer(r"\benum\s+class\s+(\w+)\s*(?:\([^)]*\))?[^{]*\{", txt):
            name = em.group(1)
            start = em.end()
            semi = txt.find(";", start)
            brace = txt.find("}", start)
            fun = re.search(r"\b(fun|val|var|companion)\b", txt[start:brace if brace > 0 else len(txt)])
            end = len(txt)
            for cand in (semi, brace, start + fun.start() if fun else -1):
                if cand >= 0:
                    end = min(end, cand)
            head = txt[start:end]
            consts = set()
            for part in split_top_level(head):
                cm = re.match(r"\s*(?:@[^\n(]+(?:\([^)]*\))?\s*)*([A-Z][A-Z0-9_]*)\b", part)
                if cm:
                    consts.add(cm.group(1))
            if consts:
                enums[name] = consts

        # Function signatures (top-level & member)
        for fm in re.finditer(rf"\bfun\s+(?:<[^>\n{{]+>\s+)?(?:[\w.<>?,\[\] ]+\.)?(\w+)\s*\(", txt):
            fname = fm.group(1)
            op = fm.end() - 1
            cl = matching_paren(txt, op)
            if cl < 0 or cl - op > 3000:
                continue
            pset = set()
            for part in split_top_level(txt[op + 1:cl]):
                part = re.sub(r"^\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*", "", part)
                pm = re.match(r"(?:crossinline\s+|noinline\s+|vararg\s+)*(\w+)\s*:", part.strip())
                if pm:
                    pset.add(pm.group(1))
            fun_params.setdefault(fname, []).append(pset)

        # Primary constructors
        for cm in re.finditer(r"\b(?:data\s+|sealed\s+|value\s+)?class\s+(\w+)(?:\s*<[^>\n{}]+>)?\s*\(", txt):
            name = cm.group(1)
            op = cm.end() - 1
            cl = matching_paren(txt, op)
            if cl < 0:
                continue
            params = set()
            for part in split_top_level(txt[op + 1:cl]):
                part = re.sub(r"^[\s@A-Za-z0-9_.()]+?\b(?=private\s|val\s|var\s)", "", part.strip())
                pm = re.search(r"(?:private\s+|internal\s+|protected\s+)?(?:val\s+|var\s+)?(\w+)\s*:", part)
                if pm and pm.group(1) not in ("private", "val", "var", "crossinline", "noinline", "vararg"):
                    params.add(pm.group(1))
            if params:
                ctors.setdefault(name, set()).update(params)

    issues: list[str] = []
    generated = {("com.englishmaster.academy", "BuildConfig"), ("com.englishmaster.academy", "R")}

    for f, txt in clean.items():
        rel = f.relative_to(ROOT / "app")
        orig = raw[f]
        pkg_m = re.search(r"^package\s+([\w.]+)", txt, re.M)
        own_pkg = pkg_m.group(1) if pkg_m else ""
        imports = set(re.findall(r"^import\s+([\w.*]+)(?:\s+as\s+\w+)?$", txt, re.M))
        wild_pkgs = {im for im in imports if im.endswith(".*")}

        # 1. Internal imports
        for im in imports:
            if not im.startswith(PKG_PREFIX + "."):
                continue
            parts = im.split(".")
            if parts[-1] == "*":
                if ".".join(parts[:-1]) not in pkg_decls:
                    issues.append(f"{rel}: wildcard import of unknown package {im}")
                continue
            ok = False
            for i in range(len(parts), 2, -1):
                p = ".".join(parts[:i])
                rest = parts[i:]
                if not rest:
                    continue
                if (p, rest[0]) in generated:
                    ok = True
                    break
                if p in pkg_decls and rest[0] in pkg_decls[p]:
                    ok = True
                    break
            if not ok:
                issues.append(f"{rel}: unresolved internal import {im}")

        # Precompute line starts for O(log n) line lookup
        line_starts = [0]
        for m in re.finditer("\n", orig):
            line_starts.append(m.end())
        def line_of(idx: int) -> int:
            import bisect
            return bisect.bisect_right(line_starts, idx)

        # 2. Enum constants
        for em in re.finditer(r"(?<![\w.])([A-Z]\w*)\.([A-Z][A-Z0-9_]*)", txt):
            ename, c = em.group(1), em.group(2)
            consts = enums.get(ename)
            if consts is not None and c not in consts:
                issues.append(f"{rel}:{line_of(em.start())}: {ename}.{c} not in {sorted(consts)}")

        # 3. Constructor & project function named args (single pass over calls)
        for cm in re.finditer(r"(?<![\w.])(\w+)\s*\(", txt):
            cname = cm.group(1)
            op = cm.end() - 1
            params = ctors.get(cname)
            overloads = fun_params.get(cname)
            if params is None and not (overloads and any(overloads)):
                continue
            if overloads and re.search(r"\bfun\s+(?:<[^{]+>\s*)?$", txt[max(0, cm.start() - 14):cm.start()]):
                continue
            cl = matching_paren(txt, op)
            if cl < 0 or cl - op > 3000:
                continue
            named = []
            for part in split_top_level(txt[op + 1:cl]):
                am = re.match(r"\s*(\w+)\s*=(?!=)", part)
                if am:
                    named.append(am.group(1))
            if not named:
                continue
            if params is not None:
                bad = [n for n in named if n not in params]
                if bad:
                    issues.append(f"{rel}:{line_of(op)}: {cname}(...) unknown named arg(s) {bad} (have {sorted(params)})")
            if overloads and any(overloads) and not any(set(named).issubset(ov) for ov in overloads):
                issues.append(f"{rel}:{line_of(op)}: call {cname}(named={named}) matches no declared overload {[sorted(o) for o in overloads][:3]}")

        # 4. Common symbol imports
        for sym, fq in IMPORT_RULES.items():
            if not re.search(rf"(?<![\w.]){sym}\.", txt):
                continue
            if re.search(rf"\b(?:val|var|fun|class)\s+{sym}\b", txt):
                continue
            if fq in imports or fq.rsplit(".", 1)[0] + ".*" in wild_pkgs:
                continue
            issues.append(f"{rel}: uses {sym}.* without import {fq} (or wildcard)")

        # 5. FlowRow opt-in
        if re.search(r"(?<![\w])Flow(Row|Column)\s*\(", txt):
            if "ExperimentalLayoutApi" not in orig:
                issues.append(f"{rel}: FlowRow/FlowColumn without ExperimentalLayoutApi opt-in")

        # 6. Stale identifiers
        for s in STALE:
            if s in orig:
                issues.append(f"{rel}: stale identifier '{s}'")

        # 7. Composable-only reads directly inside LazyListScope DSL (outside item/items/itemsIndexed)
        if any(b + "(" in txt or b + " (" in txt for b in LAZY_BUILDERS):
            masked = mask_strings(txt)
            close_to_open = paren_close_to_open(masked)
            for cm in COMPOSABLE_ONLY_RE.finditer(masked):
                labels = enclosing_brace_labels(masked, cm.start(), close_to_open)
                for label in labels:
                    if label in LAZY_BUILDERS:
                        issues.append(
                            f"{rel}:{line_of(cm.start())}: composable read '{cm.group(0).strip()}' directly in "
                            f"{label} content lambda — hoist above the lazy list or move inside item {{ }}"
                        )
                        break
                    if label not in NEUTRAL_BLOCKS:
                        break

        # 8. Concatenated import lines from scripted edits
        for im_line in re.finditer(r"^import\s+\S+import\s+", txt, re.M):
            issues.append(f"{rel}:{line_of(im_line.start())}: concatenated import statements on one line")

        # 9. Foundation 1.7 Modifier.clickable(interactionSource = ...) requires explicit indication =
        if "clickable(" in txt:
            masked = mask_strings(txt)
            close_to_open = paren_close_to_open(masked)
            open_to_close = {op: cl for cl, op in close_to_open.items()}
            for cm in re.finditer(r"(?<![\w.])clickable\s*\(", masked):
                op = masked.index("(", cm.start())
                cl = open_to_close.get(op)
                if cl is None:
                    continue
                args = masked[op + 1 : cl]
                if re.search(r"\binteractionSource\s*=", args) and not re.search(r"\bindication\s*=", args):
                    issues.append(
                        f"{rel}:{line_of(cm.start())}: clickable(interactionSource = ...) must pass indication = "
                        "(required by Foundation 1.7; use null when press travel already provides feedback)"
                    )

        # 10. Compose ProduceStateDoesNotAssignValue: compute into a local and assign `value = loaded` on its
        # own unconditional line (`if (...) value = ...` or `value = if (...) ... suspendCall()` fail lint).
        if "produceState" in txt:
            masked = mask_strings(txt)
            close_to_open = paren_close_to_open(masked)
            open_to_close = {op: cl for cl, op in close_to_open.items()}
            no_line_comments = re.sub(r"//[^\n]*", lambda m: " " * len(m.group(0)), txt)
            for pm in re.finditer(r"(?<![\w.])produceState(?:<[^>]*>)?\s*\(", masked):
                op = masked.index("(", pm.start())
                cl = open_to_close.get(op)
                if cl is None:
                    continue
                brace = masked.find("{", cl)
                if brace < 0:
                    continue
                depth = 1
                pos = brace + 1
                while pos < len(masked) and depth:
                    if masked[pos] == "{":
                        depth += 1
                    elif masked[pos] == "}":
                        depth -= 1
                    pos += 1
                body = no_line_comments[brace + 1 : pos - 1]
                if not re.search(r"^\s*value\s*=\s*[A-Za-z_]\w*(?:\.\w+)*\s*$", body, re.M):
                    issues.append(
                        f"{rel}:{line_of(pm.start())}: produceState must compute into a local and end with an "
                        "unconditional standalone `value = loaded` line (Compose ProduceStateDoesNotAssignValue)"
                    )

    for i in issues:
        print("ISSUE:", i)
    print(f"[static_audit] files={len(files)} enums={len(enums)} ctors={len(ctors)} issues={len(issues)}")
    return 1 if issues else 0


if __name__ == "__main__":
    sys.exit(main())
