package com.englishmaster.academy.ui.pictures

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.illustrations.PicturePromptMode
import com.englishmaster.academy.domain.engine.illustrations.PictureRound
import com.englishmaster.academy.ui.components.AcademyTopBar
import com.englishmaster.academy.ui.components.EmptyStateCard
import com.englishmaster.academy.ui.components.SectionHeader
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.AnswerFeedbackBottomSheet
import com.englishmaster.academy.ui.illustrations.AnswerOutcome
import com.englishmaster.academy.ui.illustrations.BoundedCelebrationCard
import com.englishmaster.academy.ui.illustrations.CategoryCountChip
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.ChoiceVisualState
import com.englishmaster.academy.ui.illustrations.ChunkyButton
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.ListenPromptButton
import com.englishmaster.academy.ui.illustrations.PastelTone
import com.englishmaster.academy.ui.illustrations.PictureChoiceCard
import com.englishmaster.academy.ui.illustrations.SunnyChunkyButton
import com.englishmaster.academy.ui.illustrations.TextChoiceCard
import com.englishmaster.academy.ui.illustrations.XpPill
import com.englishmaster.academy.ui.illustrations.categoryPreviewItem
import com.englishmaster.academy.ui.illustrations.pastelColors
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.components.AnimatedEntrance

private val hubCategoryOrder = listOf("abcd", "numbers", "animals", "fruits", "vegetables", "objects", "tools", "characters")

private fun toneForCategory(key: String): PastelTone = when (key) {
    "abcd" -> PastelTone.BLUE
    "numbers" -> PastelTone.LEMON
    "animals" -> PastelTone.PEACH
    "fruits" -> PastelTone.LAVENDER
    "vegetables" -> PastelTone.MINT
    "objects" -> PastelTone.BLUE
    "tools" -> PastelTone.LEMON
    else -> PastelTone.LAVENDER
}

private fun categorySubtitle(key: String, total: Int, quizCount: Int): Pair<String, String> = when (key) {
    "abcd" -> "A–Z in order · $total artworks" to "ከA እስከ Z · $total ስዕሎች"
    "numbers" -> "Digits 0, 2–9 + 1-2-3 podium" to "ቁጥሮች 0፣ 2–9 + የ1-2-3 መድረክ"
    "characters" -> "$total coaches & people · no lookalike MCQ" to "$total አማካሪዎችና ሰዎች · ለስዕል ጥያቄ አይጠቀምም"
    else -> "$quizCount quiz words · $total artworks" to "$quizCount የጥያቄ ቃላት · $total ስዕሎች"
}

@Composable
fun PictureStudioHomeScreen(
    vm: PictureBrowseViewModel,
    onBack: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onPlay: (String) -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    val brand = academyBrand
    val snap = s.catalog

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AcademyTopBar(
                title = tr("Picture Studio", "የስዕል ስቱዲዮ"),
                subtitle = tr("${snap.shippedCount.takeIf { it > 0 } ?: 269} verified illustrations · offline", "የተረጋገጡ ስዕሎች · ከመስመር ውጭ"),
                onBack = onBack
            )
        }
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (snap.error != null || snap.items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = tr("Pictures unavailable", "ስዕሎች አልተገኙም"),
                    body = snap.error ?: tr("Reopen Picture Studio after the offline pack finishes loading.", "ክፍሉ ከተጫነ በኋላ እንደገና ይክፈቱ።"),
                    icon = Icons.Default.Info
                )
            }
            return@Scaffold
        }
        val banner = snap.banner("neighborhood") ?: snap.items.firstOrNull { it.bannerEligible }
        val mascot = snap.mascot("studio_home")

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("picture_studio_root"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero") {
                AnimatedEntrance(key = "hero") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd)),
                                    RoundedCornerShape(26.dp)
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(shape = CircleShape, color = brand.sunny) {
                                            Text(
                                                tr("SEE · HEAR · MATCH", "ተመልከት · አዳምጥ · አማካይ"),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = brand.onSunny
                                            )
                                        }
                                        Text(
                                            tr("Learn words with pictures", "ቃላትን በስዕል ይማሩ"),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = brand.onHero
                                        )
                                        Text(
                                            tr("8 picture rounds, gentle coaching and real spaced-repetition progress for dictionary words.", "8 የስዕል ዙሮች፣ ለስላሳ መምሪያና ለመዝገበ ቃላት እውነተኛ ዕድገት።"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = brand.onHeroMuted
                                        )
                                    }
                                    if (banner != null) {
                                        IllustrationArt(
                                            item = banner,
                                            modifier = Modifier.size(104.dp),
                                            targetPx = 384,
                                            corner = 18.dp,
                                            showHalo = false
                                        )
                                    }
                                }
                                SunnyChunkyButton(
                                    text = tr("Quick picture round", "ፈጣን የስዕል ዙር"),
                                    onClick = { onPlay("mixed") },
                                    icon = Icons.Default.PlayArrow,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "picture_quick_play"
                                )
                            }
                        }
                    }
                }
            }

            item(key = "coach") {
                AnimatedEntrance(key = "coach") {
                    CharacterCoachCard(
                        mascot = mascot,
                        titleEn = "Meet your picture coaches",
                        titleAm = "የስዕል አማካሪዎችዎን ይዋቁ",
                        messageEn = "Pick a folder to explore in order, or play 3 kinds of rounds: see the word, hear the word, and name the picture.",
                        messageAm = "ማህደሩን በቅደም ተከተል ለማየት ይምረጡ፣ ወይም ቃል ማየት፣ መስማትና ስዕል መጥራትን ይጫወቱ።",
                        tone = CoachTone.TIP
                    )
                }
            }

            item(key = "folders_header") {
                AnimatedEntrance(key = "folders_header") {
                    SectionHeader(
                        titleEn = tr("Picture folders", "የስዕል ማህደሮች"),
                        titleAm = "ማህደሮች",
                        overlineEn = "8 FOLDERS · RECORDED ORDER INSIDE EACH",
                        overlineAm = "8 ማህደሮች",
                        countText = "${snap.shippedCount}"
                    )
                }
            }

            val orderedCats = snap.categories.sortedBy { c -> hubCategoryOrder.indexOf(c.key).let { if (it < 0) 99 else it } }
            items(orderedCats.chunked(2), key = { row -> row.joinToString("_") { it.key } }) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { cat ->
                        val art = snap.category(cat.key)
                        val quizCount = snap.categoryQuizCounts[cat.key] ?: 0
                        val preview = categoryPreviewItem(snap.items, cat.key)
                        val (subEn, subAm) = categorySubtitle(cat.key, art.size, quizCount)
                        CategoryFolderCard(
                            title = if (LocalAcademyUi.current.isAmharicUi) cat.labelAm else cat.labelEn,
                            subtitle = tr(subEn, subAm),
                            preview = preview,
                            tone = toneForCategory(cat.key),
                            canQuiz = quizCount >= 4,
                            onOpen = { onOpenCategory(cat.key) },
                            onPlay = { onPlay(cat.key) },
                            modifier = Modifier.weight(1f).testTag("picture_category_${cat.key}")
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item(key = "pack_note") {
                AnimatedEntrance(key = "pack_note") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("Curated visual pack", "የተመረጠ የስዕል ስብስብ"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                tr(
                                    "${snap.totalUploaded} uploads audited: ${snap.shippedCount} shipped, ${snap.excludedCount} excluded (unsafe/stock-watermarked). Only sense-checked dictionary words update SRS; other words use curated EN/AM glosses and offline voice.",
                                    "የተረጋገጡ ስዕሎች፦ ${snap.shippedCount} ተልከዋል፣ ${snap.excludedCount} ተወግደዋል። በትክክል ከተያያዙ የመዝገበ ቃላት ቃላት ብቻ የSRS ዕድገትን ይቀይራሉ።"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFolderCard(
    title: String,
    subtitle: String,
    preview: PictureConceptItem?,
    tone: PastelTone,
    canQuiz: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (pastel, ink) = pastelColors(tone)
    Surface(
        onClick = onOpen,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(pastel, RoundedCornerShape(16.dp))
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                IllustrationArt(item = preview, modifier = Modifier.fillMaxSize(), targetPx = 320, corner = 14.dp, tintPastel = pastel)
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            if (canQuiz) {
                ChunkyButton(
                    text = tr("Play", "ጫወት"),
                    onClick = onPlay,
                    icon = Icons.Default.PlayArrow,
                    minHeight = 40.dp,
                    corner = 12.dp,
                    depth = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = null
                )
            } else {
                Surface(shape = CircleShape, color = pastel, modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)) {
                    Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text(tr("Explore & listen", "አስሱ እና አዳምጡ"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ink)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PictureCategoryScreen(
    categoryKey: String,
    vm: PictureBrowseViewModel,
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
    onOpenWord: (Long) -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snap = s.catalog
    val cat = snap.categories.firstOrNull { it.key == categoryKey }
    val items = remember(snap.items, categoryKey) { snap.category(categoryKey) }
    val quizCount = snap.categoryQuizCounts[categoryKey] ?: 0
    var selected by remember(categoryKey) { mutableStateOf<PictureConceptItem?>(null) }
    val ui = LocalAcademyUi.current

    selected?.let { item ->
        // Open directly expanded so young learners see the artwork + primary Listen button without an extra drag.
        val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { selected = null }, sheetState = detailSheetState) {
            PictureItemDetailContent(
                item = item,
                mastery = item.wordId?.let { s.masteryByWordId[it] },
                onSpeakWord = { vm.speakItem(item, includeAnchorPhrase = item.isLetter) },
                onSpeakExample = { vm.speakExample(item) },
                onOpenWord = item.wordId?.let { wid -> { selected = null; onOpenWord(wid) } }
            )
        }
    }

    Scaffold(
        topBar = {
            AcademyTopBar(
                title = if (cat != null) tr(cat.labelEn, cat.labelAm) else categoryKey,
                subtitle = when (categoryKey) {
                    "abcd" -> tr("26 letters A–Z + variants & banner", "26 ፊደላት ከA እስከ Z + ልዩ ስዕሎች")
                    "numbers" -> tr("Verified standalone digits in number order", "የተረጋገጡ ቁጥሮች በቅደም ተከተል")
                    else -> tr("${items.size} artworks in recorded upload order", "${items.size} ስዕሎች በተላኩበት ቅደም ተከተል")
                },
                onBack = onBack
            )
        }
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("picture_category_root"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (quizCount >= 4) {
                item(key = "play_cta") {
                    AnimatedEntrance(key = "play_cta") {
                        ChunkyButton(
                            text = tr("Practice $quizCount picture words", "በ$quizCount የስዕል ቃላት ልምምድ"),
                            onClick = { onPlay(categoryKey) },
                            icon = Icons.Default.PlayArrow,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "picture_play_category"
                        )
                    }
                }
            }
            when (categoryKey) {
                "abcd" -> item(key = "alphabet_note") {
                    CharacterCoachCard(
                        mascot = snap.mascot("alphabet_coach"),
                        titleEn = "Letter sounds in real words",
                        titleAm = "የፊደላት ድምፅ በቃላት ውስጥ",
                        messageEn = "Tap any letter A–Z to hear it with its example word. X is taught honestly in its common final position: “X is the last sound in box.”",
                        messageAm = "ማንኛውንም ፊደል ከA እስከ Z ይንኩ። X በተለመደ በመጨረሻው ቦታ ይማራል፦ “X is the last sound in box.”",
                        tone = CoachTone.TIP,
                        compact = true
                    )
                }
                "numbers" -> item(key = "numbers_note") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = academyBrand.pastelLemon,
                        border = BorderStroke(1.dp, academyBrand.sunny.copy(alpha = 0.5f))
                    ) {
                        Text(
                            tr(
                                "This pack contains verified standalone art for 0, 2, 4, 5, 6, 7, 8 and 9. Digits 1 and 3 have no standalone upload — see them with 2 on the 1-2-3 podium below.",
                                "በዚህ ስብስብ የተለያዩ ስዕሎች ለ0፣ 2፣ 4፣ 5፣ 6፣ 7፣ 8 እና 9 አሉ። 1 እና 3 ብቻቸውን የሆነ ስዕል የላቸውም — ከስር ካለው የ1-2-3 መድረክ ላይ ይመልከቷቸው።"
                            ),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = academyBrand.onPastelLemon
                        )
                    }
                }
                "characters" -> item(key = "characters_note") {
                    CharacterCoachCard(
                        mascot = items.firstOrNull { it.mascotEligible },
                        titleEn = "People & character art",
                        titleAm = "የሰዎችና ገጸ ባህሪያት ስዕሎች",
                        messageEn = "Explore family, jobs and coach poses. Characters are kept out of 4-picture quizzes so two similar people never become ambiguous answers.",
                        messageAm = "የቤተሰብ፣ ሙያ እና አማካሪ ስዕሎችን ያስሱ። ተመሳሳይ ሰዎች መልስ እንዳይሆኑ ገጸ ባህሪያት ከ4-ስዕል ጥያቄዎች ተወግደዋል።",
                        tone = CoachTone.THINK,
                        compact = true
                    )
                }
            }

            items(items.chunked(3), key = { row -> row.first().id }) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { item ->
                        val mastery = item.wordId?.let { s.masteryByWordId[it] } ?: 0
                        val title = when {
                            item.isLetter -> item.choiceLabel
                            item.isDigit -> item.digit.toString()
                            item.role == "COLLECTION" || item.role == "DECOR" || item.role == "MASCOT" -> item.labelEn
                            else -> item.labelEn
                        }
                        val sub = when {
                            item.isLetter -> item.anchorWord?.let { w ->
                                if (item.anchorPosition == "FINAL") "…$w" else "${item.choiceLabel} · $w"
                            } ?: item.labelEn
                            item.isDigit -> item.labelEn.substringBefore(" (")
                            ui.showAmharic && item.labelAm.isNotBlank() -> item.labelAm
                            else -> item.subcategory.replace('_', ' ')
                        }
                        PictureGalleryTile(
                            item = item,
                            title = title,
                            subtitle = sub,
                            mastered = mastery >= 3,
                            tone = toneForCategory(categoryKey),
                            onClick = { selected = item },
                            modifier = Modifier.weight(1f).testTag("picture_item_${item.id}")
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PictureGalleryTile(
    item: PictureConceptItem,
    title: String,
    subtitle: String,
    mastered: Boolean,
    tone: PastelTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (pastel, ink) = pastelColors(tone)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    ) {
        Column(Modifier.fillMaxWidth().padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(pastel, RoundedCornerShape(13.dp)).padding(4.dp)) {
                IllustrationArt(item = item, modifier = Modifier.fillMaxSize(), targetPx = 256, corner = 12.dp, tintPastel = pastel)
                if (mastered) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = tr("Practiced", "ተለማምዷል"),
                        tint = academyBrand.success,
                        modifier = Modifier.align(Alignment.TopEnd).size(18.dp)
                    )
                }
            }
            Text(
                title,
                style = if (title.length <= 2) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PictureItemDetailContent(
    item: PictureConceptItem,
    mastery: Int?,
    onSpeakWord: () -> Unit,
    onSpeakExample: () -> Unit,
    onOpenWord: (() -> Unit)?
) {
    val ui = LocalAcademyUi.current
    val brand = academyBrand
    val displayTitle = when {
        item.isLetter -> "${tr("Letter", "ፊደል")} ${item.choiceLabel} · ${item.choiceLabel.lowercase()}"
        item.isDigit -> "${item.digit} · ${item.labelEn.substringBefore(" (")}"
        else -> item.labelEn
    }
    val anchorLine = if (item.isLetter && item.anchorWord != null) {
        val am = item.anchorLabelAm?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        if (item.anchorPosition == "FINAL") {
            "${item.choiceLabel} is the last sound in ${item.anchorWord}$am."
        } else {
            "${item.choiceLabel} is for ${item.anchorWord}$am."
        }
    } else null

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IllustrationArt(
            item = item,
            modifier = Modifier.size(if (item.framed) 220.dp else 180.dp).fillMaxWidth(),
            targetPx = 640,
            corner = 24.dp,
            tintPastel = brand.pastelBlue
        )
        Text(displayTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        if (!item.isLetter && !item.isDigit && item.labelAm.isNotBlank() && (ui.showAmharic || ui.isAmharicUi)) {
            Text(item.labelAm, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryCountChip(text = item.category.replaceFirstChar { it.uppercase() }, tone = toneForCategory(item.category))
            if (item.levelCode != null) CategoryCountChip(text = item.levelCode, tone = PastelTone.BLUE)
            if (mastery != null) {
                CategoryCountChip(
                    text = if (mastery >= 3) tr("Mastered · SRS", "ተማርኩት · SRS") else tr("In SRS · level $mastery", "በSRS · ደረጃ $mastery"),
                    tone = if (mastery >= 3) PastelTone.MINT else PastelTone.LEMON
                )
            } else if (!item.isLetter && !item.isDigit && item.role == "VOCAB") {
                CategoryCountChip(text = tr("Curated gloss · TTS", "የተመረጠ ትርጉም · TTS"), tone = PastelTone.LAVENDER)
            }
        }
        ListenPromptButton(
            onClick = onSpeakWord,
            captionEn = if (item.isLetter) "Hear letter & example" else if (item.hasBundledAudioUs) "Hear studio voice" else "Hear word",
            captionAm = "አዳምጥ",
            modifier = Modifier.fillMaxWidth(),
            testTag = "picture_detail_listen"
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (anchorLine != null) {
                    Text(anchorLine, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                }
                if (item.definitionEn.isNotBlank() && !item.isLetter) {
                    Text(item.definitionEn, style = MaterialTheme.typography.bodyMedium)
                }
                if (item.exampleEn.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.exampleEn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = onSpeakExample) {
                            Icon(Icons.Default.VolumeUp, contentDescription = tr("Hear example", "ምሳሌውን አዳምጥ"), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (ui.showAmharic && item.exampleAm.isNotBlank()) {
                    Text(item.exampleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.framed) {
                    Text(
                        tr("Collection sheet · shown in its original frame", "የስብስብ ሉህ · በዋናው ማዕቀቡ ታይቷል"),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (onOpenWord != null) {
            OutlinedButton(onClick = onOpenWord, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Open sense-checked dictionary entry", "የመዝገበ ቃላት መግለጫ ክፈት"))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun PictureQuizScreen(
    vm: PictureQuizViewModel,
    onBack: () -> Unit,
    onExploreCategory: (String) -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showQuit by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    if (showQuit) {
        AlertDialog(
            onDismissRequest = { showQuit = false },
            title = { Text(tr("Leave this picture round?", "የስዕል ዙሩን ይውጡ?")) },
            text = { Text(tr("Answers already checked keep their word review, but session XP is awarded when you finish all rounds.", "የተመለሱት የቃላት ግምገማ ይቀመጣል፤ የዙሩ XP ግን ሲጨርሱ ይሰጣል።")) },
            confirmButton = {
                TextButton(onClick = { showQuit = false; onBack() }) { Text(tr("Leave round", "ውጣ"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showQuit = false }) { Text(tr("Keep playing", "ቀጥል")) }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AcademyTopBar(
                title = tr(s.categoryLabelEn, s.categoryLabelAm),
                subtitle = s.round?.let { r -> tr("Round ${r.roundIndex + 1} of ${r.totalRounds}", "ዙር ${r.roundIndex + 1} ከ${r.totalRounds}") }
                    ?: tr("Picture practice", "የስዕል ልምምድ"),
                onBack = { if (s.phase == PictureQuizPhase.PLAYING || s.phase == PictureQuizPhase.REVEALED) showQuit = true else onBack() },
                actions = {
                    if (s.results.isNotEmpty() && s.phase != PictureQuizPhase.FINISHED) {
                        XpPill(xp = s.correctCount, label = tr("right", "ትክክል"))
                    }
                }
            )
        }
    ) { padding ->
        when (s.phase) {
            PictureQuizPhase.LOADING -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            PictureQuizPhase.EMPTY -> Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = tr("Not enough picture choices yet", "በቂ የስዕል አማራጮች የሉም"),
                    body = tr("Try another folder with at least four unambiguous concepts.", "ቢያንስ አራት ግልጽ ጽንሰ ሀሳቦች ባሉት ማህደር ይሞክሩ።"),
                    actionLabel = tr("Back", "ተመለስ"),
                    onAction = onBack
                )
            }
            PictureQuizPhase.FINISHED -> {
                val score = s.summary
                val percent = score?.percent ?: 0
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .testTag("picture_result_root"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (score != null) {
                        BoundedCelebrationCard(
                            rewardItem = s.catalog.reward(percent),
                            correct = score.correct,
                            total = score.total,
                            xpEarned = score.xpEarned
                        )
                    }
                    if (s.newlyUnlocked.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = academyBrand.pastelLemon,
                            border = BorderStroke(1.dp, academyBrand.sunny.copy(alpha = 0.6f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(tr("Achievement unlocked!", "ስኬት ተከፍቷል!"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = academyBrand.onPastelLemon)
                                s.newlyUnlocked.forEach { a ->
                                    Text(a.titleEn, style = MaterialTheme.typography.bodyMedium, color = academyBrand.onPastelLemon)
                                }
                            }
                        }
                    }
                    if (s.missed.isNotEmpty()) {
                        SectionHeader(
                            titleEn = tr("Review these pictures", "እነዚህን ስዕሎች ይከልሱ"),
                            titleAm = "ይከልሱ",
                            overlineEn = "GENTLE REPAIR",
                            overlineAm = "ድጋሜ",
                            countText = "${s.missed.size}"
                        )
                        s.missed.forEach { miss ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    IllustrationArt(item = miss.item, modifier = Modifier.size(62.dp), targetPx = 192, corner = 14.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(miss.item.labelEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (LocalAcademyUi.current.showAmharic) {
                                            Text(miss.item.labelAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            tr("You tapped: ${miss.chosenLabel}", "የነካኸው፦ ${miss.chosenLabel}"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FilledTonalIconButton(onClick = { vm.speakTarget(miss.item) }) {
                                        Icon(Icons.Default.VolumeUp, contentDescription = tr("Hear ${miss.item.labelEn}", "አዳምጥ"))
                                    }
                                }
                            }
                        }
                    }
                    SunnyChunkyButton(
                        text = tr("Play again", "እንደገና ጫወት"),
                        onClick = { vm.startNewSession() },
                        icon = Icons.Default.Refresh,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "picture_play_again"
                    )
                    OutlinedButton(
                        onClick = { onExploreCategory(s.categoryKey) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Explore pictures", "ስዕሎችን አስስ"))
                    }
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(tr("Done", "ጨርሻለሁ")) }
                }
            }
            PictureQuizPhase.PLAYING, PictureQuizPhase.REVEALED -> {
                val round = s.round ?: return@Scaffold
                val revealed = s.phase == PictureQuizPhase.REVEALED
                val stepFraction = (round.roundIndex + if (revealed) 1 else 0).toFloat() / round.totalRounds.coerceAtLeast(1)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("picture_quiz_root"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AcademyAnimatedProgress(
                        fraction = stepFraction,
                        color = if (revealed && s.lastAnswerCorrect == true) academyBrand.success else MaterialTheme.colorScheme.primary
                    )
                    PicturePromptHeader(
                        round = round,
                        revealed = revealed,
                        onListen = { vm.speakTarget(round.target) }
                    )
                    if (round.usesPictureOptions) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            round.options.chunked(2).forEachIndexed { rowIdx, pair ->
                                Row(Modifier.fillMaxWidth().heightIn(min = 158.dp).height(168.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEachIndexed { colIdx, option ->
                                        val slot = rowIdx * 2 + colIdx
                                        val state = pictureOptionState(round, option.concept, s.selectedConcept, revealed)
                                        PictureChoiceCard(
                                            item = option,
                                            slotIndex = slot,
                                            state = state,
                                            onClick = { vm.choose(option) },
                                            enabled = !revealed,
                                            showLabel = revealed && (state == ChoiceVisualState.CORRECT || state == ChoiceVisualState.WRONG),
                                            modifier = Modifier.weight(1f).fillMaxSize(),
                                            testTag = "picture_choice_${option.concept}"
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            round.options.chunked(2).forEachIndexed { rowIdx, pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEachIndexed { colIdx, option ->
                                        val slot = rowIdx * 2 + colIdx
                                        val state = pictureOptionState(round, option.concept, s.selectedConcept, revealed)
                                        TextChoiceCard(
                                            label = option.choiceLabel,
                                            subtitle = if (revealed && !option.isLetter && !option.isDigit) option.labelAm else null,
                                            slotIndex = slot,
                                            state = state,
                                            onClick = { vm.choose(option) },
                                            enabled = !revealed,
                                            modifier = Modifier.weight(1f),
                                            testTag = "picture_choice_${option.concept}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val coach = s.catalog.mascot("${round.target.concept}_${round.roundIndex}")
                    CharacterCoachCard(
                        mascot = coach,
                        messageEn = when (round.mode) {
                            PicturePromptMode.NAME_TO_PICTURE -> "Say the word in your head, then tap its picture. Listen again anytime."
                            PicturePromptMode.SOUND_TO_PICTURE -> "Tap the orange button to replay the sound as often as you need."
                            PicturePromptMode.PICTURE_TO_NAME -> "Look closely at the details before choosing the English name."
                        },
                        messageAm = when (round.mode) {
                            PicturePromptMode.NAME_TO_PICTURE -> "ቃሉን በአእምሮዎ ይበሉት፣ ከዚያ ስዕሉን ይንኩ።"
                            PicturePromptMode.SOUND_TO_PICTURE -> "ድምፁን ለመድገም ብስባሽ ቁልፉን ይንኩ።"
                            PicturePromptMode.PICTURE_TO_NAME -> "ከመምረጥዎ በፊት ስዕሉን በደንብ ይመልከቱ።"
                        },
                        tone = CoachTone.THINK,
                        compact = true
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (revealed) {
                    val correct = s.lastAnswerCorrect == true
                    val target = round.target
                    val explanation = when {
                        target.isLetter && target.anchorWord != null ->
                            if (target.anchorPosition == "FINAL") "${target.choiceLabel} is the last sound in ${target.anchorWord}."
                            else "${target.choiceLabel} is for ${target.anchorWord}."
                        target.exampleEn.isNotBlank() -> target.exampleEn
                        else -> target.definitionEn.takeIf { it.isNotBlank() }
                    }
                    AnswerFeedbackBottomSheet(
                        outcome = if (correct) AnswerOutcome.CORRECT else AnswerOutcome.TRY_AGAIN,
                        correctAnswerEn = if (target.isLetter || target.isDigit) "${target.choiceLabel} · ${target.labelEn}" else target.labelEn,
                        correctAnswerAm = target.anchorLabelAm?.let { "${target.anchorWord} · $it" } ?: target.labelAm,
                        explanationEn = explanation,
                        explanationAm = target.exampleAm.takeIf { it.isNotBlank() },
                        primaryLabelEn = if (s.isLastRound) "See results" else "Continue",
                        primaryLabelAm = if (s.isLastRound) "ውጤት ተመልከት" else "ቀጥል",
                        onPrimary = vm::continueRound,
                        onHearAnswer = { vm.speakTarget(target) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PicturePromptHeader(
    round: PictureRound,
    revealed: Boolean,
    onListen: () -> Unit
) {
    val brand = academyBrand
    val target = round.target
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        when (round.mode) {
            PicturePromptMode.NAME_TO_PICTURE -> {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = brand.pastelBlue) {
                        Text(
                            tr("FIND", "ፈልግ"),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = brand.onPastelBlue
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(round.promptEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        if (LocalAcademyUi.current.showAmharic) {
                            Text(round.promptAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    FilledTonalIconButton(onClick = onListen, modifier = Modifier.size(46.dp).testTag("listen_prompt_button")) {
                        Icon(Icons.Default.VolumeUp, contentDescription = tr("Hear prompt word", "ቃሉን አዳምጥ"), tint = brand.tangerine)
                    }
                }
            }
            PicturePromptMode.SOUND_TO_PICTURE -> {
                Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(round.promptEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    if (LocalAcademyUi.current.showAmharic) {
                        Text(round.promptAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    ListenPromptButton(
                        onClick = onListen,
                        captionEn = if (revealed) target.labelEn else "Play sound",
                        captionAm = if (revealed) target.labelAm else "ድምፅ አጫውት",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            PicturePromptMode.PICTURE_TO_NAME -> {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IllustrationArt(
                        item = target,
                        modifier = Modifier.size(116.dp),
                        targetPx = 384,
                        corner = 18.dp,
                        tintPastel = brand.pastelLemon,
                        contentDescription = tr("Target picture", "ዒላማ ስዕል")
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(round.promptEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        if (LocalAcademyUi.current.showAmharic) {
                            Text(round.promptAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onListen, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), modifier = Modifier.testTag("listen_prompt_button")) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Hear it", "አዳምጥ"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun pictureOptionState(
    round: PictureRound,
    optionConcept: String,
    selectedConcept: String?,
    revealed: Boolean
): ChoiceVisualState {
    if (!revealed || selectedConcept == null) return ChoiceVisualState.IDLE
    val isTarget = round.isCorrectConcept(optionConcept)
    val isChosen = optionConcept.equals(selectedConcept, ignoreCase = true)
    return when {
        isTarget -> ChoiceVisualState.CORRECT
        isChosen -> ChoiceVisualState.WRONG
        else -> ChoiceVisualState.DIMMED
    }
}
