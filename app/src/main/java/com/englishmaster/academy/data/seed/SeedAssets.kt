package com.englishmaster.academy.data.seed

import android.content.res.AssetManager
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * Opens a bundled seed asset by its logical `seed/...` path.
 *
 * Android resource packaging can strip a trailing `.gz` suffix from asset entry names even when `"gz"`
 * is listed in `androidResources.noCompress` (observed in merged assets as `curriculum.json` for
 * `curriculum.json.gz`). The stored bytes are identical; `SeedImporter` verifies the raw SHA-256 against
 * `seed/manifest.json` before gunzipping regardless of which entry name the `AssetManager` exposes.
 */
fun AssetManager.openSeed(path: String): InputStream = try {
    open(path)
} catch (missing: FileNotFoundException) {
    val alternate = when {
        path.endsWith(".gz") -> path.removeSuffix(".gz")
        path.endsWith(".json") -> "$path.gz"
        else -> null
    }
    if (alternate == null) throw missing
    try {
        open(alternate)
    } catch (_: FileNotFoundException) {
        throw missing
    }
}
