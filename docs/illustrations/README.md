# Uploaded Illustrations — Provenance & Organization

All **274** user-uploaded images were visually inspected on contact sheets and organized
into the eight requested folders (`characters`, `objects`, `animals`, `tools`, `vegetables`,
`fruits`, `abcd`, `numbers`). Prepared dishes and home/nature items live under `objects/` with a
`food`, `nature`, `places`, etc. `subcategory`.

## Deterministic order

Upload batch commit timestamp order (c691c2a -> 20d201b -> bca6d4b -> a7b4783 -> 07d214c), then original filename sort order within each batch (GitHub web upload does not store picker order).

Each file keeps its 1-based `globalOrder` as a zero-padded filename prefix (`001_…` … `274_…`),
and `app/src/main/assets/illustrations/manifest.json` lists every upload in that same order.
Within ABCD and Numbers, `conceptOrder` additionally records pedagogical A→Z / digit order.

## Folder counts (shipped)

| Folder | Shipped |
|---|---:|
| `characters` — Characters / ገጸ ባህሪያት | 27 |
| `objects` — Objects / እቃዎች | 70 |
| `animals` — Animals / እንስሳት | 68 |
| `tools` — Tools / መሣሪያዎች | 18 |
| `vegetables` — Vegetables / አትክልቶች | 15 |
| `fruits` — Fruits / ፍራፍሬዎች | 21 |
| `abcd` — ABCD / ፊደላት (A–Z) | 40 |
| `numbers` — Numbers / ቁጥሮች | 10 |

Shipped total: **269** · Excluded total: **5**
Roles (shipped): {'COLLECTION': 7, 'DECOR': 3, 'MASCOT': 11, 'VARIANT': 36, 'VOCAB': 212}

## Excluded from APK (kept in `excluded/` for provenance)

| Global order | File | Reason |
|---:|---|---|
| 85 | `docs/illustrations/excluded/tools/085_rifle-weapon-prop-not-for-learning.webp` | weapon prop not for learning |
| 237 | `docs/illustrations/excluded/objects/237_radiation-sign-hazard-symbol-not-for-beginner-vocab.png` | hazard symbol not for beginner vocab |
| 267 | `docs/illustrations/excluded/animals/267_dinosaur-shutterstock-watermark-2650299219.jpg` | shutterstock watermark 2650299219 |
| 268 | `docs/illustrations/excluded/animals/268_dinosaur-shutterstock-watermark-2650299225.jpg` | shutterstock watermark 2650299225 |
| 272 | `docs/illustrations/excluded/characters/272_unicorn-shutterstock-watermark-2600439393.jpg` | shutterstock watermark 2600439393 |

## Accuracy & safety notes

- **A–Z**: all 26 primary letters use the consistent blue-doodle set; purple/pink 3D A, wooden Z,
  pop-art and bubble letters are cataloged as `VARIANT`. X is taught honestly in final position
  (`X is the last sound in box`), never as initial /z/.
- **Numbers**: standalone verified digits are `0, 2, 4, 5, 6, 7, 8, 9`. No standalone `1` or `3`
  exists in the uploads, so first/second/third (1–2–3) use the real podium image as a group card;
  no other image is mislabeled as `1` or `3`.
- **Misleading original filenames** (verified visually): `20d201b #16` is a teddy bear (not a clay
  crab); `20d201b #30` shows two toads (not a chameleon); `20d201b #97` is a rain cloud (not a fox
  face); `a7b4783 #21` is an adult white hen; `07d214c #7` is a light bulb with a coffee bean.
- **Dictionary sense guard**: a `wordId` is attached only when the packaged seed definition matches
  the depicted sense. Polysemous/wrong-first-sense rows (e.g. `turtle`=turtleneck, `sloth`=laziness,
  `peacock`=butterfly, `lettuce`=slang money, `hammer`=gunlock part, `wrench`=verb) keep `wordId=null`
  and use the curated EN/AM gloss in `manifest.json`. Picture-quiz SRS/mastery writes happen only
  for genuine `wordId`-bound targets; session XP/activity is recorded for every completed round.
- **Licensing**: illustrations were supplied by the repository owner. Three Shutterstock-watermarked
  preview JPGs are excluded from the app bundle. See `docs/THIRD_PARTY_LICENSES.md`.

Regenerate/verify with `python tools/illustrations/organize_illustrations.py --verify` (also run by
`tools/verify_packaged_assets.py`).
