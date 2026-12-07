#!/usr/bin/env python3
"""
English Master Academy — Reproducible offline content & verification toolchain fetcher.

Downloads ONLY open-licensed / public-domain linguistic sources and local build/test tools into
tools/content_pipeline/cache/ (gitignored). Every upstream source & license is recorded in
docs/THIRD_PARTY_LICENSES.md and attributed inside the app's About screen.

Usage:
    python3 tools/content_pipeline/fetch_sources.py [--with-voices] [--with-kotlinc]
"""
from __future__ import annotations

import argparse
import base64
import io
import json
import os
import subprocess
import sys
import tarfile
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(__file__).resolve().parent / "cache"
RAW = CACHE / "raw_sources"
VOICES = CACHE / "voices"
TOOLS = CACHE / "tools"
VENV = ROOT / "tools" / ".venv"

CODELOAD_ARCHIVES = [
    # (slug, repo, ref, license)
    ("amharic_lexicon", "hileamlakB/amharic-dictionary-database", "master", "CC0-1.0"),
    ("englishcue", "agnremote-code/english-teaching-datasets", "main", "CC-BY-4.0"),
    ("cefrj", "openlanguageprofiles/olp-en-cefrj", "master", "CEFR-J Terms / Octanove CC-BY-SA-4.0"),
    ("lexicore", "X-Trivle/LexiCore", "main", "CC-BY-4.0"),
    ("nltk_wordnet", "nltk/nltk_data", "gh-pages", "Princeton WordNet License"),
    ("pg_aesop_children", "GITenberg/The-Aesop-for-Children--13-With-pictures-by-Milo-Winter_19994", "master", "US Public Domain (1919)"),
    ("pg_aesop_jones", "GITenberg/Aesop-s-Fables--a-new-translation_11339", "master", "US Public Domain (1912)"),
    ("pg_fifty_stories", "GITenberg/Fifty-Famous-Stories-Retold_18442", "master", "US Public Domain (1896)"),
    ("pg_grimm", "GITenberg/Grimms-Fairy-Tales_2591", "master", "US Public Domain (1884 translation)"),
    ("pg_indian_tales", "GITenberg/Indian-Fairy-Tales_7128", "master", "US Public Domain (1892)"),
    ("pg_wonder_book", "GITenberg/The-Wonder-Book-of-KnowledgeSimply-Explained_41111", "master", "US Public Domain (1921)"),
]

GIT_BLOB_FILES = [
    # (out_path, repo, path, license)
    (RAW / "magpie.jsonl", "hslh/magpie-corpus", "MAGPIE_filtered_split_random.jsonl", "CC-BY-4.0"),
    (VOICES / "en_US-amy-low.onnx", "siva-sub/NekoSpeak", "app/src/main/assets/piper/en_US-amy-low.onnx", "Piper voice dataset (see VOICE_LICENSE.md)"),
    (VOICES / "en_US-amy-low.onnx.json", "siva-sub/NekoSpeak", "app/src/main/assets/piper/en_US-amy-low.onnx.json", "Piper voice config"),
    (VOICES / "en_GB-alan-low.onnx", "electronicengine/kufibot.cpp", "ai.models/engSpeechModel/en_GB-alan-low.onnx", "Piper voice dataset"),
    (VOICES / "en_GB-alan-low.onnx.json", "electronicengine/kufibot.cpp", "ai.models/engSpeechModel/en_GB-alan-low.onnx.json", "Piper voice config"),
]


def download_bytes(url: str, timeout: int = 180) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "EnglishMasterAcademy-ContentPipeline/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


def extract_codeload(slug: str, repo: str, ref: str) -> None:
    dest = RAW / slug
    if dest.exists() and any(dest.iterdir()):
        print(f"[skip] {slug} already cached")
        return
    print(f"[fetch] {repo}@{ref} -> {slug}")
    data = download_bytes(f"https://codeload.github.com/{repo}/tar.gz/refs/heads/{ref}")
    tmp = RAW / f".{slug}_tmp"
    if tmp.exists():
        import shutil
        shutil.rmtree(tmp)
    tmp.mkdir(parents=True, exist_ok=True)
    with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as tf:
        members = tf.getmembers()
        for m in members:
            # Security: prevent path traversal from tarballs
            target = (tmp / m.name).resolve()
            if not str(target).startswith(str(tmp.resolve())):
                raise RuntimeError(f"Unsafe tar member {m.name}")
        tf.extractall(tmp)
    subdirs = [p for p in tmp.iterdir() if p.is_dir()]
    src = subdirs[0] if len(subdirs) == 1 else tmp
    dest.parent.mkdir(parents=True, exist_ok=True)
    src.rename(dest)
    if tmp.exists():
        import shutil
        shutil.rmtree(tmp)
    # For nltk_data we only need wordnet.zip; drop the rest to save disk.
    if slug == "nltk_wordnet":
        import shutil
        for p in dest.rglob("*"):
            if p.is_file() and p.name != "wordnet.zip":
                p.unlink()


def fetch_github_blob(out_path: Path, repo: str, path: str) -> None:
    if out_path.exists() and out_path.stat().st_size > 100:
        print(f"[skip] {out_path.name} already cached ({out_path.stat().st_size:,} bytes)")
        return
    print(f"[fetch-blob] {repo}:{path}")
    meta = json.loads(subprocess.check_output(["gh", "api", f"repos/{repo}/contents/{path}"]))
    if meta["size"] > 1_000_000:
        blob = json.loads(subprocess.check_output(["gh", "api", f"repos/{repo}/git/blobs/{meta['sha']}"]))
        data = base64.b64decode(blob["content"])
    else:
        data = subprocess.check_output(["gh", "api", f"repos/{repo}/contents/{path}", "-H", "Accept: application/vnd.github.raw"])
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_bytes(data)
    print(f"  wrote {out_path.name} ({len(data):,} bytes)")


def setup_python_tools() -> Path:
    if not VENV.exists():
        print("[venv] creating tools/.venv")
        subprocess.check_call([sys.executable, "-m", "venv", str(VENV)])
    pip = VENV / "bin" / "pip"
    marker = VENV / ".deps_installed"
    if not marker.exists():
        subprocess.check_call([
            str(pip), "install", "--quiet",
            "jdk4py==17.0.9.2", "piper-tts==1.9.0", "espeakng_loader==0.2.4", "lameenc==1.9.0"
        ])
        marker.write_text("ok")
    return VENV


NPM_ARCHIVES = [
    # (slug, package, version, license)
    ("idioms_js", "idioms.js", "1.1.0", "MIT"),
]


def extract_npm_archives() -> None:
    import shutil
    for slug, pkg, version, _lic in NPM_ARCHIVES:
        dest = RAW / slug
        if (dest / "package" / "package.json").exists():
            print(f"[skip] {slug} already cached")
            continue
        print(f"[fetch-npm] {pkg}@{version}")
        tarball = f"{pkg.replace('/', '-')}-{version}.tgz"
        data = download_bytes(f"https://registry.npmjs.org/{pkg}/-/{tarball}")
        tmp = RAW / f".{slug}_tmp"
        if tmp.exists():
            shutil.rmtree(tmp)
        tmp.mkdir(parents=True, exist_ok=True)
        with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as tf:
            for m in tf.getmembers():
                target = (tmp / m.name).resolve()
                if not str(target).startswith(str(tmp.resolve())):
                    raise RuntimeError("Unsafe npm tar member")
            tf.extractall(tmp)
        dest.parent.mkdir(parents=True, exist_ok=True)
        if dest.exists():
            shutil.rmtree(dest)
        tmp.rename(dest)


def setup_kotlinc() -> None:
    kc_dir = TOOLS / "kotlinc"
    if (kc_dir / "bin" / "kotlinc").exists():
        print("[skip] kotlinc already cached")
        return
    print("[fetch] Kotlin CLI compiler (npm mirror of JetBrains distribution)")
    data = download_bytes("https://registry.npmjs.org/kotlin-compiler/-/kotlin-compiler-2.5.0.tgz")
    TOOLS.mkdir(parents=True, exist_ok=True)
    with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as tf:
        for m in tf.getmembers():
            target = (TOOLS / m.name).resolve()
            if not str(target).startswith(str(TOOLS.resolve())):
                raise RuntimeError("Unsafe tar member")
        tf.extractall(TOOLS)
    (TOOLS / "package").rename(kc_dir)
    print("  kotlinc ready at", kc_dir)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--with-voices", action="store_true", default=True)
    parser.add_argument("--with-kotlinc", action="store_true", default=True)
    args = parser.parse_args()

    for d in (CACHE, RAW, VOICES, TOOLS):
        d.mkdir(parents=True, exist_ok=True)

    venv = setup_python_tools()
    for slug, repo, ref, _lic in CODELOAD_ARCHIVES:
        extract_codeload(slug, repo, ref)
    extract_npm_archives()

    blob_files = GIT_BLOB_FILES if args.with_voices else GIT_BLOB_FILES[:1]
    for out_path, repo, path, _lic in blob_files:
        fetch_github_blob(out_path, repo, path)

    if args.with_kotlinc:
        setup_kotlinc()

    manifest = {
        "codeload": [{"slug": s, "repo": r, "ref": b, "license": l} for s, r, b, l in CODELOAD_ARCHIVES],
        "npm": [{"slug": s, "package": p, "version": v, "license": l} for s, p, v, l in NPM_ARCHIVES],
        "github_blobs": [{"output": str(o.relative_to(CACHE)), "repo": r, "path": p, "license": l} for o, r, p, l in blob_files],
        "venv": str(venv.relative_to(ROOT)),
    }
    (CACHE / "sources_manifest.json").write_text(json.dumps(manifest, indent=2))
    print("\nAll sources and tools cached under", CACHE)


if __name__ == "__main__":
    main()
