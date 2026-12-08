package com.englishmaster.academy.ui.illustrations

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.EnglishMasterApp
import com.englishmaster.academy.core.common.DefaultDispatcherProvider
import com.englishmaster.academy.core.illustrations.IllustrationBitmapCache
import com.englishmaster.academy.data.illustrations.IllustrationCatalog
import com.englishmaster.academy.data.illustrations.IllustrationCatalogSnapshot
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.ui.components.isDarkSurface
import com.englishmaster.academy.ui.theme.academyBrand

@Immutable
data class IllustrationUiServices(
    val catalog: IllustrationCatalog,
    val bitmaps: IllustrationBitmapCache
)

private object FallbackIllustrationServices {
    @Volatile private var instance: IllustrationUiServices? = null

    fun get(context: Context): IllustrationUiServices {
        val appCtx = context.applicationContext
        (appCtx as? EnglishMasterApp)?.takeIf { it.isContainerReady }?.let { app ->
            return IllustrationUiServices(app.container.illustrationCatalog, app.container.illustrationBitmaps)
        }
        instance?.let { return it }
        return synchronized(this) {
            instance ?: IllustrationUiServices(
                catalog = IllustrationCatalog(appCtx, DefaultDispatcherProvider),
                bitmaps = IllustrationBitmapCache(appCtx, DefaultDispatcherProvider)
            ).also { instance = it }
        }
    }
}

val LocalIllustrationServices = staticCompositionLocalOf<IllustrationUiServices?> { null }

@Composable
fun rememberIllustrationServices(): IllustrationUiServices {
    val provided = LocalIllustrationServices.current
    val ctx = LocalContext.current
    return provided ?: remember(ctx) { FallbackIllustrationServices.get(ctx) }
}

/** Shared one-shot snapshot of the offline catalog; uses preloaded state immediately when available. */
@Composable
fun rememberIllustrationSnapshot(): IllustrationCatalogSnapshot {
    val services = rememberIllustrationServices()
    // Keyed state resets synchronously to any preloaded snapshot; LaunchedEffect loads at most once per
    // services instance (IllustrationCatalog.load() is itself memoized on a single Deferred).
    val state = remember(services) { mutableStateOf(services.catalog.peek()) }
    LaunchedEffect(services) {
        val current = state.value
        if (!current.isReady && current.error == null) {
            state.value = services.catalog.load()
        }
    }
    return state.value
}

@Composable
fun rememberIllustrationBitmap(assetPath: String?, targetPx: Int = 512): Bitmap? {
    val services = rememberIllustrationServices()
    // Keying remember on (assetPath, targetPx, cache) swaps in any LRU-cached bitmap during composition,
    // avoiding a one-frame stale image when Lazy rows recycle across concepts.
    val state = remember(assetPath, targetPx, services.bitmaps) {
        mutableStateOf(assetPath?.let { services.bitmaps.peek(it, targetPx) })
    }
    LaunchedEffect(assetPath, targetPx, services.bitmaps) {
        val path = assetPath
        state.value = if (path.isNullOrBlank()) null else services.bitmaps.load(path, targetPx)
    }
    return state.value
}

/**
 * Renders one bundled illustration without network access or reflection.
 * Opaque framed sheets (`framed = true`) always stay inside a rounded white/pastel frame; transparent
 * cutouts float over a soft tonal halo. Placeholder is static so Compose idling never spins forever.
 */
@Composable
fun IllustrationImage(
    assetPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    targetPx: Int = 512,
    framed: Boolean = false,
    corner: Dp = 18.dp,
    showHalo: Boolean = !framed,
    haloColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkSurface()) 0.35f else 0.55f),
    frameColor: Color = if (isDarkSurface()) MaterialTheme.colorScheme.surfaceContainerLow else Color.White,
    contentScale: ContentScale = ContentScale.Fit,
    padding: Dp = if (framed) 6.dp else 4.dp
) {
    val bitmap = rememberIllustrationBitmap(assetPath, targetPx)
    val shape = RoundedCornerShape(corner)
    val bg = if (showHalo) {
        Modifier.background(
            Brush.radialGradient(
                listOf(haloColor, haloColor.copy(alpha = 0.35f), Color.Transparent)
            )
        )
    } else {
        Modifier.background(frameColor, shape)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .then(bg)
            .then(
                if (framed) Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                    shape
                ) else Modifier
            )
            .semantics(mergeDescendants = true) {
                if (contentDescription != null) this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentScale = if (framed) ContentScale.Fit else contentScale
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun IllustrationArt(
    item: PictureConceptItem?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    targetPx: Int = 512,
    corner: Dp = 18.dp,
    showHalo: Boolean = true,
    tintPastel: Color? = null
) {
    val brand = academyBrand
    val isFramed = item?.framed == true
    val resolvedDescription = contentDescription ?: item?.let { art -> "${art.labelEn} (${art.labelAm})" }
    IllustrationImage(
        assetPath = item?.assetPath,
        contentDescription = resolvedDescription,
        modifier = modifier,
        targetPx = targetPx,
        framed = isFramed,
        corner = corner,
        showHalo = showHalo && !isFramed,
        haloColor = (tintPastel ?: brand.pastelBlue).copy(alpha = if (isDarkSurface()) 0.45f else 0.85f)
    )
}

/** Deterministic category preview art (primary concept in recorded order, or collection/banner when requested). */
fun categoryPreviewItem(items: List<PictureConceptItem>, categoryKey: String): PictureConceptItem? {
    val pool = items.filter { it.category == categoryKey && it.assetPath.isNotBlank() }.sortedBy { it.globalOrder }
    val primary = pool.firstOrNull { it.primaryForConcept && it.conceptOrder == null }
    val letterOrDigit = pool.filter { it.primaryForConcept && it.conceptOrder != null }
        .sortedBy { it.conceptOrder }
        .firstOrNull { it.conceptOrder == 2 || it.conceptOrder == 3 }
        ?: pool.firstOrNull { it.primaryForConcept }
    return when (categoryKey) {
        PictureConceptItem.CATEGORY_ABCD, PictureConceptItem.CATEGORY_NUMBERS -> letterOrDigit ?: primary
        PictureConceptItem.CATEGORY_CHARACTERS -> pool.firstOrNull { it.mascotEligible } ?: pool.firstOrNull()
        else -> primary ?: pool.firstOrNull()
    }
}
