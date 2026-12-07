"""Reading Master aggregator: 31 graded passages (22 original + 9 public-domain Gutenberg),
all >= 500 words, across all 9 ReadingGenre values and all 7 CEFR levels, with 5 questions each."""
from __future__ import annotations

from functools import lru_cache

from .gutenberg_readings import build_gutenberg_passages
from .reading_original_a import build_original_a
from .reading_original_b import build_original_b
from .reading_original_c import build_original_c


@lru_cache(maxsize=1)
def build_reading_passages() -> list[dict]:
    passages = (
        build_original_a()
        + build_gutenberg_passages()
        + build_original_b()
        + build_original_c()
    )
    ids = [p["id"] for p in passages]
    assert len(ids) == len(set(ids)), "Duplicate reading passage IDs"
    return passages


if __name__ == "__main__":
    from collections import Counter

    ps = build_reading_passages()
    print("Total passages:", len(ps))
    print("By level:", dict(Counter(p["level"] for p in ps)))
    print("By genre:", dict(Counter(p["genre"] for p in ps)))
    print("Total reading questions:", sum(len(p["questions"]) for p in ps))
    print("Min words:", min(p["wordCount"] for p in ps), "Max words:", max(p["wordCount"] for p in ps))
