#!/usr/bin/env python3
"""Organize and verify the 274 user-uploaded illustrations in deterministic order.

Usage:
  python tools/illustrations/organize_illustrations.py --apply    # one-time git mv + manifest build
  python tools/illustrations/organize_illustrations.py --verify   # stdlib-only CI verification

Shipped art lives in:
  app/src/main/assets/illustrations/<category>/<globalOrder:03d>_<slug>.<ext>
Excluded art (watermarked previews / weapon / hazard symbol) is preserved for provenance in:
  docs/illustrations/excluded/<category>/<globalOrder:03d>_<slug>.<ext>
and is NEVER packaged under app/.
"""
from __future__ import annotations

import argparse
import glob
import gzip
import hashlib
import json
import os
import struct
import subprocess
import sys
from collections import Counter
from pathlib import Path
from typing import Any

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))

from catalog_spec import (  # noqa: E402
    ALPHABET_WORDS,
    ALL_CONCEPTS,
    BATCHES,
    CATEGORIES,
    CONCEPTS,
    ITEMS,
)

ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets"
ILLUS_DIR = ASSETS_DIR / "illustrations"
MANIFEST_PATH = ILLUS_DIR / "manifest.json"
EXCLUDED_DIR = ROOT / "docs" / "illustrations" / "excluded"
SEED_DIR = ASSETS_DIR / "seed"

ORDER_RULE = (
    "Upload batch commit timestamp order (c691c2a -> 20d201b -> bca6d4b -> a7b4783 -> 07d214c), "
    "then original filename sort order within each batch (GitHub web upload does not store picker order)."
)

ANCHOR_AM = {
    "ice": "በረዶ", "queen": "ንግሥት", "umbrella": "ጃንጥላ", "van": "የጭነት መኪና",
    "water": "ውሃ", "yellow": "ቢጫ", "box": "ሳጥን", "star": "ኮከብ",
    "zebra": "የሜዳ አህያ", "elephant": "ዝሆን", "grape": "ወይን ፍሬ", "nest": "የወፍ ጎጆ",
    "orange": "ብርቱካን", "key": "ቁልፍ", "jacket": "ጃኬት",
}

# Exact concept labels for letter anchors when an uploaded illustration depicts that anchor.
ANCHOR_CONCEPT = {
    "a": "apple", "b": "banana", "c": "cat", "d": "dog", "e": "elephant", "f": "fish",
    "g": "grape", "h": "house", "j": "jacket", "k": "key", "l": "lion", "m": "monkey",
    "n": "nest", "o": "orange", "p": "pen", "r": "rabbit", "t": "tree", "x": "box", "z": "zebra",
}

BANNED_CONCEPTS = {"rifle", "radiation_sign", "unicorn"}

# Concepts that must not appear together in one picture-choice grid:
#   * hypernym vs member (generic 'bird' with toucan/pigeon…, generic 'fish' with shark)
#   * near-lookalikes at beginner level (one big cat per grid; orange vs tangerine; pen/pencil/stationery)
BIRD_SPECIES = {"pigeon", "seagull", "toucan", "peacock", "ostrich", "flamingo", "hen", "rooster", "chick"}


def choice_group(concept: str) -> str | None:
    if concept in ("lion", "tiger", "leopard", "cheetah"):
        return "big_cat"
    if concept == "bird":
        return "bird_hypernym"
    if concept in BIRD_SPECIES:
        return "bird_member"
    if concept == "fish":
        return "fish_hypernym"
    if concept == "shark":
        return "fish_member"
    if concept in ("orange", "tangerine"):
        return "orange_citrus"
    if concept in ("pen", "pencil", "stationery"):
        return "writing_tool"
    if concept in ("avocado", "lime"):
        return None  # halved seed avocado vs green citrus half are visually distinct
    if concept in ("boy", "girl", "child"):
        return "person_age_gender"
    return None


def load_seed_words() -> dict[str, dict[str, Any]]:
    out: dict[str, dict[str, Any]] = {}
    for path in sorted(SEED_DIR.glob("vocab_*.json.gz")):
        with gzip.open(path, "rt", encoding="utf-8") as fh:
            for row in json.load(fh):
                out[row["normalizedWord"].lower()] = row
    return out


def image_info_stdlib(data: bytes) -> tuple[int, int, str, bool]:
    """Return (width, height, ext, alpha_flag) from PNG / WebP / JPEG headers without Pillow."""
    if data.startswith(b"\x89PNG\r\n\x1a\n") and data[12:16] == b"IHDR":
        w, h = struct.unpack(">II", data[16:24])
        color_type = data[25]
        alpha = color_type in (4, 6) or b"tRNS" in data[: min(len(data), 4096)]
        return w, h, ".png", alpha
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        kind = data[12:16]
        if kind == b"VP8X":
            flags = data[20]
            w = 1 + int.from_bytes(data[24:27], "little")
            h = 1 + int.from_bytes(data[27:30], "little")
            return w, h, ".webp", bool(flags & 0x10)
        if kind == b"VP8L":
            b0, b1, b2, b3 = data[21:25]
            w = 1 + (b0 | ((b1 & 0x3F) << 8))
            h = 1 + ((b1 >> 6) | (b2 << 2) | ((b3 & 0x0F) << 6))
            return w, h, ".webp", True
        if kind == b"VP8 ":
            idx = data.find(b"\x9d\x01\x2a", 20, 40)
            if idx > 0:
                w = struct.unpack("<H", data[idx + 3: idx + 5])[0] & 0x3FFF
                h = struct.unpack("<H", data[idx + 5: idx + 7])[0] & 0x3FFF
                return w, h, ".webp", False
        return 0, 0, ".webp", True
    if data[:2] == b"\xff\xd8":
        i = 2
        while i + 9 < len(data):
            if data[i] != 0xFF:
                i += 1
                continue
            marker = data[i + 1]
            if marker in (0xD8, 0x01) or 0xD0 <= marker <= 0xD7:
                i += 2
                continue
            seg_len = struct.unpack(">H", data[i + 2: i + 4])[0]
            if marker in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
                h, w = struct.unpack(">HH", data[i + 5: i + 9])
                return w, h, ".jpg", False
            i += 2 + seg_len
        return 0, 0, ".jpg", False
    raise ValueError("Unsupported image header")


def image_visual_flags(path: Path) -> tuple[int, int, bool, bool]:
    """Return (width, height, has_alpha, framed_opaque_corners); falls back to stdlib headers."""
    data = path.read_bytes()
    w, h, _ext, alpha = image_info_stdlib(data)
    if not alpha:
        return w, h, False, True
    try:
        from PIL import Image  # type: ignore
    except ImportError:
        return w, h, alpha, False
    with Image.open(path) as im:
        rgba = im.convert("RGBA")
        rw, rh = rgba.size
        corners = [
            rgba.getpixel((2, 2))[3],
            rgba.getpixel((rw - 3, 2))[3],
            rgba.getpixel((2, rh - 3))[3],
            rgba.getpixel((rw - 3, rh - 3))[3],
        ]
        return rw, rh, alpha, min(corners) > 200


def batch_files(batch: str) -> list[str]:
    raw = subprocess.check_output(
        ["git", "diff-tree", "--no-commit-id", "--name-only", "-r", "-z", batch],
        cwd=str(ROOT),
    ).decode("utf-8")
    exts = (".png", ".webp", ".jpg", ".jpeg")
    return sorted(f for f in raw.split("\0") if f.lower().endswith(exts) and "/" not in f)


def slug_for(concept_key: str, role: str, style: str, flag: str | None, used: set[tuple[str, str]]) -> str:
    base = concept_key.replace("_", "-")
    if concept_key.startswith("letter_") and role == "VOCAB":
        return base
    if role == "VOCAB":
        candidate = base
    else:
        suffix = (flag or style or role.lower()).replace("_", "-")
        # Avoid redundant concept names inside notes such as mascot_coffee_sloth.
        for prefix in ("mascot-", "az-primary-", "digit-primary-"):
            if suffix.startswith(prefix):
                suffix = suffix[len(prefix):]
        candidate = f"{base}-{suffix}" if suffix else f"{base}-{role.lower()}"
    cat_key = base
    if (cat_key, candidate) not in used:
        return candidate
    n = 2
    while (cat_key, f"{candidate}-{n}") in used:
        n += 1
    return f"{candidate}-{n}"


def build_records(
    words: dict[str, dict[str, Any]],
    source_resolver,
    apply: bool,
    recorded_items: list[dict] | None = None,
) -> tuple[list[dict], list[str]]:
    errors: list[str] = []
    expected_keys = set()
    records: list[dict] = []
    used_slugs: set[tuple[str, str]] = set()
    concept_counts: Counter[str] = Counter()
    global_order = 0

    for batch, uploaded_at, count in BATCHES:
        if not apply and recorded_items is not None:
            # --verify / --rebuild must also pass on shallow CI checkouts (actions/checkout fetch-depth: 1)
            # where historical upload commits are not in the local object store. Order comes from the manifest.
            batch_rows = sorted(
                (r for r in recorded_items if r["batch"] == batch),
                key=lambda r: r["batchIndex"],
            )
            files = [r["originalFile"] for r in batch_rows]
            if [r["batchIndex"] for r in batch_rows] != list(range(1, len(batch_rows) + 1)):
                errors.append(f"{batch}: non-contiguous batchIndex in manifest")
            origin = "manifest"
        else:
            files = batch_files(batch)
            origin = "git"
        if len(files) != count:
            errors.append(f"{batch}: {origin} lists {len(files)} images, spec expects {count}")
        for idx, original in enumerate(files, 1):
            global_order += 1
            key = (batch, idx)
            expected_keys.add(key)
            if key not in ITEMS:
                errors.append(f"Missing spec entry for {batch}:{idx} ({original})")
                continue
            category, subcategory, concept_key, role, style, flag = ITEMS[key]
            if category not in {c[0] for c in CATEGORIES}:
                errors.append(f"{batch}:{idx}: unknown category {category}")
            if concept_key not in ALL_CONCEPTS:
                errors.append(f"{batch}:{idx}: unknown concept {concept_key}")
                continue

            src = source_resolver(original, batch, idx, category)
            if src is None or not src.exists():
                errors.append(f"{batch}:{idx}: missing image file for {original}")
                continue
            raw = src.read_bytes()
            digest = hashlib.sha256(raw).hexdigest()
            ext = src.suffix.lower()
            try:
                w, h, hdr_ext, hdr_alpha = image_info_stdlib(raw)
            except ValueError as exc:
                errors.append(f"{original}: {exc}")
                continue
            if hdr_ext != ext:
                errors.append(f"{original}: extension {ext} != header {hdr_ext}")
            if apply:
                w, h, has_alpha, framed = image_visual_flags(src)
            else:
                has_alpha, framed = hdr_alpha, not hdr_alpha
            if w <= 0 or h <= 0:
                errors.append(f"{original}: invalid image dimensions {w}x{h}")

            concept_counts[(category, concept_key)] += 1
            slug = slug_for(concept_key, role, style, flag, used_slugs)
            used_slugs.add((concept_key, slug))
            filename = f"{global_order:03d}_{slug}{ext}"

            label_en, label_am, def_en, ex_en, ex_am, headword, def_any = ALL_CONCEPTS[concept_key]
            word_id = None
            level_code = None
            has_mp3 = False
            anchor = None

            if concept_key.startswith("letter_") and len(concept_key) == 8:
                ch = concept_key[-1]
                aw = ALPHABET_WORDS[ch]
                arow = words.get(aw)
                a_am = ANCHOR_AM.get(aw)
                if a_am is None and ch in ANCHOR_CONCEPT:
                    a_am = ALL_CONCEPTS[ANCHOR_CONCEPT[ch]][1]
                a_am = a_am or (arow["translationAm"].split("/")[0].strip() if arow else aw)
                if ch == "x":
                    ex_en = "X is the last sound in box."
                    ex_am = f"X በ box ({a_am}) መጨረሻ ላይ ይሰማል።"
                    position = "FINAL"
                else:
                    ex_en = f"{ch.upper()} is for {aw}."
                    ex_am = f"{ch.upper()} ለ {aw} ({a_am}) ነው።"
                    position = "INITIAL"
                def_en = f"The letter {ch.upper()} (lowercase {ch}) of the English alphabet."
                anchor = {
                    "word": aw,
                    "wordId": arow["id"] if arow else None,
                    "labelAm": a_am,
                    "position": position,
                    "hasBundledAudioUs": bool(
                        arow and arow.get("bundledAudioUs")
                        and (ASSETS_DIR / arow["bundledAudioUs"]).exists()
                    ),
                }
                if arow is None:
                    errors.append(f"letter {ch}: anchor word '{aw}' missing from seed")

            if headword:
                row = words.get(headword.lower())
                if row is None:
                    errors.append(f"{batch}:{idx} {concept_key}: headword '{headword}' missing from seed")
                else:
                    pos = row.get("partOfSpeech", "")
                    if pos not in ("noun", "number") and not (headword == "orange" and pos == "adjective"):
                        errors.append(f"{concept_key} -> {headword}: unexpected POS {pos}")
                    defn = row.get("definitionEn", "").lower()
                    if def_any and not any(k.lower() in defn for k in def_any):
                        errors.append(
                            f"{concept_key} -> {headword}#{row['id']}: sense guard failed "
                            f"(need one of {def_any}; got {row.get('definitionEn', '')!r})"
                        )
                    word_id = row["id"]
                    level_code = row["levelCode"]
                    au = row.get("bundledAudioUs")
                    has_mp3 = bool(au and (ASSETS_DIR / au).exists())

            shipped = role != "EXCLUDED"
            # Characters serve as coaches and word-detail art, not lookalike people MCQ options.
            quiz_eligible = category != "characters" and (
                (shipped and role == "VOCAB" and not concept_key.startswith("letter_"))
                or (shipped and role == "VOCAB" and flag == "az_primary")
            )
            digit_value = None
            if category == "numbers" and concept_key in (
                "zero", "two", "four", "five", "six", "seven", "eight", "nine"
            ):
                digit_value = {"zero": 0, "two": 2, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9}[concept_key]
            concept_order = None
            if concept_key.startswith("letter_") and len(concept_key) == 8:
                concept_order = ord(concept_key[-1]) - ord("a") + 1
            elif digit_value is not None:
                concept_order = digit_value + 1

            rel_repo = (
                f"app/src/main/assets/illustrations/{category}/{filename}"
                if shipped else f"docs/illustrations/excluded/{category}/{filename}"
            )
            note_parts: list[str] = []
            if flag and flag not in ("az_primary", "digit_primary"):
                note_parts.append(flag.replace("_", " "))
            if headword and label_en.lower() != headword.lower():
                note_parts.append(f"dictionary sense: {headword}")
            if headword is None and role == "VOCAB" and not concept_key.startswith("letter_") and category != "numbers":
                note_parts.append("curated catalog gloss (no exact-sense seed headword)")

            rec = {
                "id": f"ill_{global_order:03d}_{concept_key}",
                "globalOrder": global_order,
                "batch": batch,
                "batchIndex": idx,
                "uploadedAt": uploaded_at,
                "originalFile": original,
                "category": category,
                "subcategory": subcategory,
                "fileName": filename,
                "assetPath": f"illustrations/{category}/{filename}" if shipped else None,
                "repoPath": rel_repo,
                "shipped": shipped,
                "excludeReason": flag.replace("_", " ") if not shipped else None,
                "role": role,
                "style": style,
                "concept": concept_key,
                "conceptOrder": concept_order,
                "digit": digit_value,
                "labelEn": label_en,
                "labelAm": label_am,
                "definitionEn": def_en,
                "exampleEn": ex_en,
                "exampleAm": ex_am,
                "aliases": sorted({x for x in (concept_key.replace("_", " "), headword or "") if x}),
                "wordId": word_id,
                "headword": headword,
                "levelCode": level_code,
                "hasBundledAudioUs": has_mp3,
                "anchor": anchor,
                "quizEligible": bool(quiz_eligible and concept_key not in BANNED_CONCEPTS),
                "choiceGroup": choice_group(concept_key) if quiz_eligible else None,
                "mascotEligible": bool(
                    shipped and (role == "MASCOT" or flag is not None and str(flag).startswith("mascot"))
                    and "photo" not in style and "fruit" not in str(flag) and "vegetable" not in str(flag)
                ),
                "rewardEligible": bool(shipped and (flag in ("reward", "mascot_cheer", "reward_and_ordinal_banner") or concept_key == "podium_123")),
                "bannerEligible": bool(shipped and flag == "banner"),
                "width": w,
                "height": h,
                "hasAlpha": bool(has_alpha),
                "framed": bool(framed or style == "framed" or style == "framed_vector"),
                "bytes": len(raw),
                "sha256": digest,
            }
            records.append(rec)

    missing_keys = expected_keys - set(ITEMS.keys())
    extra_keys = set(ITEMS.keys()) - expected_keys
    if missing_keys:
        errors.append(f"Unspecified uploads: {sorted(missing_keys)}")
    if extra_keys:
        errors.append(f"Stale spec keys: {sorted(extra_keys)}")
    return records, errors


def annotate_primaries(records: list[dict]) -> None:
    by_concept: dict[str, list[dict]] = {}
    for r in records:
        if r["shipped"]:
            by_concept.setdefault(r["concept"], []).append(r)
    for _concept, group in by_concept.items():
        group.sort(key=lambda r: (
            0 if r["role"] == "VOCAB" else (1 if r["role"] == "MASCOT" else 2),
            r["globalOrder"],
        ))
        primary = next((r for r in group if r["role"] in ("VOCAB", "MASCOT")), None)
        for r in group:
            r["primaryForConcept"] = bool(primary is not None and r["id"] == primary["id"])


def verify_records(records: list[dict], errors: list[str]) -> None:
    if len(records) != 274:
        errors.append(f"Expected 274 records, got {len(records)}")
    orders = [r["globalOrder"] for r in records]
    if orders != list(range(1, len(records) + 1)):
        errors.append("globalOrder must be contiguous 1..N in recorded order")
    ids = [r["id"] for r in records]
    if len(ids) != len(set(ids)):
        errors.append("Duplicate illustration ids")
    names = [r["repoPath"] for r in records]
    if len(names) != len(set(names)):
        errors.append("Duplicate destination paths")
    for r in records:
        if r["shipped"] and r["concept"] in BANNED_CONCEPTS:
            errors.append(f"Banned concept shipped: {r['id']} {r['concept']}")
        if r["shipped"] and r["excludeReason"]:
            errors.append(f"Shipped item has excludeReason: {r['id']}")
        if not r["shipped"] and (r["quizEligible"] or r["mascotEligible"] or r["assetPath"] is not None):
            errors.append(f"Excluded item exposed to app: {r['id']}")
        if r["category"] == "numbers" and r["role"] == "VOCAB" and r["digit"] not in (0, 2, 4, 5, 6, 7, 8, 9):
            errors.append(f"Unexpected standalone digit: {r['id']} -> {r['digit']}")

    az = [r for r in records if r["shipped"] and r["category"] == "abcd" and r["role"] == "VOCAB"]
    az_letters = sorted((r["conceptOrder"], r["concept"][-1]) for r in az)
    if [c for _o, c in az_letters] != list("abcdefghijklmnopqrstuvwxyz"):
        errors.append(f"Primary A-Z set incomplete: {az_letters}")
    digits = sorted(r["digit"] for r in records if r["shipped"] and r["category"] == "numbers" and r["role"] == "VOCAB")
    if digits != [0, 2, 4, 5, 6, 7, 8, 9]:
        errors.append(f"Standalone digits mismatch: {digits}")
    # Digits 1 and 3 are intentionally represented only by the 1-2-3 podium collection art.
    if any(r["digit"] in (1, 3) for r in records):
        errors.append("Standalone digit 1 or 3 claimed without a verified standalone image")

    def has_ethiopic(text: str) -> bool:
        return any("\u1200" <= c <= "\u137f" for c in text)

    for r in records:
        if not r["shipped"]:
            continue
        if not r["labelEn"].strip() or not r["definitionEn"].strip():
            errors.append(f"{r['id']}: missing English label/definition")
        if not has_ethiopic(r["labelAm"]) or not has_ethiopic(r["exampleAm"]):
            errors.append(f"{r['id']}: missing Ethiopic gloss/exampleAm")
        if not r["quizEligible"]:
            continue
        if r["category"] == "characters":
            errors.append(f"{r['id']}: characters are coach/detail art, not lookalike MCQ options")
        if r["choiceGroup"] == "bird_hypernym" and r["concept"] != "bird":
            errors.append(f"{r['id']}: invalid bird choiceGroup")

    quiz_by_cat: dict[str, set[str]] = {}
    for r in records:
        if r["quizEligible"]:
            quiz_by_cat.setdefault(r["category"], set()).add(r["concept"])
    for cat in ("objects", "animals", "tools", "vegetables", "fruits", "abcd", "numbers"):
        if len(quiz_by_cat.get(cat, set())) < 4:
            errors.append(f"Category {cat} has <4 distinct quiz concepts: {sorted(quiz_by_cat.get(cat, set()))}")

    shipped_paths = {
        str(p.relative_to(ASSETS_DIR)).replace(os.sep, "/")
        for p in ILLUS_DIR.rglob("*") if p.is_file() and p.name != "manifest.json"
    }
    expected_shipped = {r["assetPath"] for r in records if r["shipped"]}
    if shipped_paths != expected_shipped:
        errors.append(
            f"Packaged illustration files differ: missing={sorted(expected_shipped - shipped_paths)[:5]} "
            f"extra={sorted(shipped_paths - expected_shipped)[:5]}"
        )
    for r in records:
        p = ROOT / r["repoPath"]
        if not p.exists():
            errors.append(f"Missing organized file: {r['repoPath']}")
            continue
        data = p.read_bytes()
        if len(data) != r["bytes"] or hashlib.sha256(data).hexdigest() != r["sha256"]:
            errors.append(f"Byte/hash drift: {r['repoPath']}")
        try:
            w, h, _e, _a = image_info_stdlib(data)
            if (w, h) != (r["width"], r["height"]):
                errors.append(f"Dimension mismatch: {r['repoPath']} {w}x{h} != {r['width']}x{r['height']}")
        except ValueError as exc:
            errors.append(f"{r['repoPath']}: {exc}")
        if not r["shipped"] and str(p).startswith(str(ROOT / "app")):
            errors.append(f"Excluded art under app/: {r['repoPath']}")

    root_strays = [
        p.name for p in ROOT.iterdir()
        if p.is_file() and p.suffix.lower() in (".png", ".webp", ".jpg", ".jpeg")
    ]
    if root_strays:
        errors.append(f"Unorganized root images remain: {root_strays[:5]} (total {len(root_strays)})")


def write_docs(records: list[dict]) -> None:
    by_cat = Counter(r["category"] for r in records if r["shipped"])
    by_role = Counter(r["role"] for r in records if r["shipped"])
    lines = [
        "# Uploaded Illustrations — Provenance & Organization",
        "",
        f"All **{len(records)}** user-uploaded images were visually inspected on contact sheets and organized",
        "into the eight requested folders (`characters`, `objects`, `animals`, `tools`, `vegetables`,",
        "`fruits`, `abcd`, `numbers`). Prepared dishes and home/nature items live under `objects/` with a",
        "`food`, `nature`, `places`, etc. `subcategory`.",
        "",
        "## Deterministic order",
        "",
        ORDER_RULE,
        "",
        "Each file keeps its 1-based `globalOrder` as a zero-padded filename prefix (`001_…` … `274_…`),",
        "and `app/src/main/assets/illustrations/manifest.json` lists every upload in that same order.",
        "Within ABCD and Numbers, `conceptOrder` additionally records pedagogical A→Z / digit order.",
        "",
        "## Folder counts (shipped)",
        "",
        "| Folder | Shipped |",
        "|---|---:|",
    ]
    for key, en, am in CATEGORIES:
        lines.append(f"| `{key}` — {en} / {am} | {by_cat[key]} |")
    lines += [
        "",
        f"Shipped total: **{sum(by_cat.values())}** · Excluded total: **{sum(1 for r in records if not r['shipped'])}**",
        f"Roles (shipped): {dict(sorted(by_role.items()))}",
        "",
        "## Excluded from APK (kept in `excluded/` for provenance)",
        "",
        "| Global order | File | Reason |",
        "|---:|---|---|",
    ]
    for r in records:
        if not r["shipped"]:
            lines.append(f"| {r['globalOrder']} | `{r['repoPath']}` | {r['excludeReason']} |")
    lines += [
        "",
        "## Accuracy & safety notes",
        "",
        "- **A–Z**: all 26 primary letters use the consistent blue-doodle set; purple/pink 3D A, wooden Z,",
        "  pop-art and bubble letters are cataloged as `VARIANT`. X is taught honestly in final position",
        "  (`X is the last sound in box`), never as initial /z/.",
        "- **Numbers**: standalone verified digits are `0, 2, 4, 5, 6, 7, 8, 9`. No standalone `1` or `3`",
        "  exists in the uploads, so first/second/third (1–2–3) use the real podium image as a group card;",
        "  no other image is mislabeled as `1` or `3`.",
        "- **Misleading original filenames** (verified visually): `20d201b #16` is a teddy bear (not a clay",
        "  crab); `20d201b #30` shows two toads (not a chameleon); `20d201b #97` is a rain cloud (not a fox",
        "  face); `a7b4783 #21` is an adult white hen; `07d214c #7` is a light bulb with a coffee bean.",
        "- **Dictionary sense guard**: a `wordId` is attached only when the packaged seed definition matches",
        "  the depicted sense. Polysemous/wrong-first-sense rows (e.g. `turtle`=turtleneck, `sloth`=laziness,",
        "  `peacock`=butterfly, `lettuce`=slang money, `hammer`=gunlock part, `wrench`=verb) keep `wordId=null`",
        "  and use the curated EN/AM gloss in `manifest.json`. Picture-quiz SRS/mastery writes happen only",
        "  for genuine `wordId`-bound targets; session XP/activity is recorded for every completed round.",
        "- **Licensing**: illustrations were supplied by the repository owner. Three Shutterstock-watermarked",
        "  preview JPGs are excluded from the app bundle. See `docs/THIRD_PARTY_LICENSES.md`.",
        "",
        "Regenerate/verify with `python tools/illustrations/organize_illustrations.py --verify` (also run by",
        "`tools/verify_packaged_assets.py`).",
    ]
    out = ROOT / "docs" / "illustrations" / "README.md"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_manifest(records: list[dict]) -> None:
    ILLUS_DIR.mkdir(parents=True, exist_ok=True)
    manifest = {
        "schemaVersion": 1,
        "orderRule": ORDER_RULE,
        "totalUploaded": len(records),
        "shippedCount": sum(1 for r in records if r["shipped"]),
        "excludedCount": sum(1 for r in records if not r["shipped"]),
        "standaloneDigits": [0, 2, 4, 5, 6, 7, 8, 9],
        "categories": [{"key": k, "labelEn": en, "labelAm": am} for k, en, am in CATEGORIES],
        "items": records,
    }
    MANIFEST_PATH.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    write_docs(records)


def main() -> int:
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--apply", action="store_true", help="Move root uploads into folders and write manifest")
    mode.add_argument("--rebuild", action="store_true", help="Re-emit manifest/docs from already organized files")
    mode.add_argument("--verify", action="store_true")
    args = parser.parse_args()

    words = load_seed_words()
    errors: list[str] = []

    if args.apply:
        def root_source(original: str, _b: str, _i: int, _c: str) -> Path:
            return ROOT / original

        # Phase 1: validate all 274 headers, spec coverage and dictionary sense guards before moving anything.
        records, errs = build_records(words, root_source, apply=True)
        errors.extend(errs)
        if errors:
            for e in errors:
                print("ERROR:", e, file=sys.stderr)
            return 1
        annotate_primaries(records)

        # Phase 2: move every upload into its category folder with git mv (preserving exact bytes).
        for r in records:
            dst = ROOT / r["repoPath"]
            dst.parent.mkdir(parents=True, exist_ok=True)
            if dst.exists():
                print(f"ERROR: destination exists: {r['repoPath']}", file=sys.stderr)
                return 1
            subprocess.run(["git", "mv", "--", r["originalFile"], r["repoPath"]], cwd=str(ROOT), check=True)

        verify_records(records, errors)
        if errors:
            for e in errors:
                print("ERROR:", e, file=sys.stderr)
            return 1
        write_manifest(records)
        print(f"Organized {len(records)} uploads: {manifest_count(records, True)} shipped, {manifest_count(records, False)} excluded.")
        return 0

    manifest = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    records = manifest["items"]

    def repo_source(original: str, batch: str, idx: int, _category: str) -> Path:
        rec = next(
            (r for r in records if r["batch"] == batch and r["batchIndex"] == idx and r["originalFile"] == original),
            None,
        )
        return ROOT / rec["repoPath"] if rec else ROOT / original

    rebuilt, errs = build_records(words, repo_source, apply=False, recorded_items=records)
    errors.extend(errs)
    annotate_primaries(rebuilt)

    if args.rebuild:
        verify_records(rebuilt, errors)
        if errors:
            for e in errors:
                print("ERROR:", e, file=sys.stderr)
            return 1
        write_manifest(rebuilt)
        print(f"Rebuilt manifest: {len(rebuilt)} uploads ({manifest_count(rebuilt, True)} shipped).")
        return 0

    if len(rebuilt) != len(records):
        errors.append(f"Rebuilt {len(rebuilt)} records != manifest {len(records)}")
    else:
        for old, new in zip(records, rebuilt):
            for k in ("globalOrder", "batch", "batchIndex", "originalFile", "category", "concept", "role",
                      "fileName", "assetPath", "repoPath", "shipped", "wordId", "quizEligible",
                      "mascotEligible", "choiceGroup", "primaryForConcept", "bytes", "sha256",
                      "width", "height", "conceptOrder", "digit", "anchor"):
                if old.get(k) != new.get(k):
                    errors.append(f"Manifest drift on {old['id']} field {k}: {old.get(k)!r} != {new.get(k)!r}")
    verify_records(records, errors)
    if manifest.get("shippedCount") != manifest_count(records, True):
        errors.append("manifest.shippedCount mismatch")
    if manifest.get("excludedCount") != manifest_count(records, False):
        errors.append("manifest.excludedCount mismatch")

    if errors:
        for e in errors:
            print("ILLUSTRATION ERROR:", e, file=sys.stderr)
        return 1
    words_bound = {r["wordId"] for r in records if r["shipped"] and r["wordId"] is not None}
    quiz_concepts = {r["concept"] for r in records if r["quizEligible"]}
    print(
        f"Illustrations OK: {len(records)} uploads = {manifest['shippedCount']} shipped + "
        f"{manifest['excludedCount']} excluded | A-Z=26 | digits=0,2,4,5,6,7,8,9 | "
        f"quiz concepts={len(quiz_concepts)} | sense-checked dictionary words={len(words_bound)}"
    )
    return 0


def manifest_count(records: list[dict], shipped: bool) -> int:
    return sum(1 for r in records if r["shipped"] == shipped)


if __name__ == "__main__":
    raise SystemExit(main())
