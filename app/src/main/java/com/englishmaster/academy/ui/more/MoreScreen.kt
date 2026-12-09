package com.englishmaster.academy.ui.more

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.BuildConfig
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.StreakPill
import com.englishmaster.academy.ui.illustrations.XpPill
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatMinutes

data class MoreLink(val route: String, val titleEn: String, val titleAm: String, val subtitleEn: String, val icon: ImageVector)

@Composable
fun MoreScreen(
    profile: LearnerProfile?,
    dueCount: Int,
    onNavigate: (String) -> Unit,
    routes: MoreRoutes
) {
    val ui = LocalAcademyUi.current
    val groups = listOf(
        tr("Study & Review", "ጥናትና ድግግሞሽ") to listOf(
            MoreLink(routes.focus, "Guided Focus Session", "የተመራ የትኩረት ክፍለ ጊዜ", "Step-by-step daily plan with timer & queue", AcademyBoldIcons.Target),
            MoreLink(routes.pictures, "Picture Studio", "የስዕል ስቱዲዮ", "A–Z, verified digits & 205 unambiguous picture words", Icons.Default.PhotoLibrary),
            MoreLink(routes.flashcards, "Flashcards & SRS" + if (dueCount > 0) " ($dueCount due)" else "", "ፍላሽ ካርዶች ($dueCount)", "SM-2 review queue & new words", AcademyBoldIcons.Cards),
            MoreLink(routes.decks, "Custom Decks", "የግል ዴኮች", "Build your own exam & work decks", Icons.Default.LibraryAdd),
            MoreLink(routes.notebook, "Study Notebook", "የጥናት ማስታወሻ", "Mistakes, word notes, notes & bookmarks", Icons.Default.Bookmarks),
            MoreLink(routes.writing, "Saved Writing", "የተቀመጡ ጽሑፎች", "Drafts, rubric scores & model answers", AcademyBoldIcons.Pen)
        ),
        tr("Assess & Play", "ፈተናና ጨዋታ") to listOf(
            MoreLink(routes.exams, "Exams & Placement", "ፈተናዎች", "62 unit, final, grammar & IELTS/TOEFL-style exams", Icons.Default.Assignment),
            MoreLink(routes.customQuiz, "Custom Quiz", "ብጁ ፈተና", "Choose skills, CEFR levels & length", Icons.Default.Tune),
            MoreLink(routes.dailyQuiz, "Daily Challenge", "የዕለቱ ፈተና", "10 deterministic questions every day", AcademyBoldIcons.Star),
            MoreLink(routes.games, "Game Arcade", "ጨዋታዎች", "13 offline modes incl. crossword & local rivals", AcademyBoldIcons.Gamepad)
        ),
        tr("Offline Assistants", "ከመስመር ውጭ ረዳቶች") to listOf(
            MoreLink(routes.translator, "EN ↔ AM Translator", "ተርጓሚ", "Phrase bank + inflection-aware dictionary glosses", Icons.Default.Translate),
            MoreLink(routes.tutor, "MASTER Tutor", "MASTER አማካሪ", "Deterministic offline grammar & study coach", AcademyBoldIcons.Sparkles),
            MoreLink(routes.search, "Global Search", "አጠቃላይ ፍለጋ", "FTS4 across words, grammar, phrases & notes", Icons.Default.ManageSearch)
        ),
        tr("Progress & App", "እድገትና ማቀነባበሪያ") to listOf(
            MoreLink(routes.stats, "Progress & Study Plan", "እድገትና ዕቅድ", "Ranks, 7–90d trends, skill mastery & daily plan", Icons.Default.Insights),
            MoreLink(routes.achievements, "Badge Hall & Ranks", "የስልማት አዳራሽ", "40 Bronze–Platinum badges & one-time bonus XP", AcademyBoldIcons.Trophy),
            MoreLink(routes.profiles, "Learner Profiles", "መገለጫዎች", "Separate progress for family or classmates", Icons.Default.People),
            MoreLink(routes.backup, "Backup & Restore", "ምትኬ እና መመለስ", "Checksum-verified JSON export & restore", Icons.Default.Backup),
            MoreLink(routes.settings, "Settings & Reminders", "ቅንብሮች", "Theme, Amharic UI, accent, TTS & local study reminders", Icons.Default.Settings),
            MoreLink(routes.about, "About & Open Licenses", "ስለ መተግበሪያው", "Offline design, content sources & attributions", Icons.Default.Info)
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AcademyTopBar(
                tr("More & Tools", "ተጨማሪ እና መሳሪያዎች"),
                profile?.let { "${it.displayName} · ${it.currentLevel.shortLabel}" } ?: tr("Every tool, offline", "ሁሉም መሳሪያ፣ ከመስመር ውጭ")
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (profile != null) {
                item {
                    AnimatedEntrance(key = "MoreScreen_81") {
                        AcademyCard(
                            onClick = { onNavigate(routes.profiles) },
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                AvatarInitials(profile.displayName, size = 52.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(
                                        tr("${profile.currentLevel.shortLabel} → ${profile.targetLevel.shortLabel} · ${formatMinutes(profile.totalStudySeconds)} studied",
                                            "${profile.currentLevel.shortLabel} → ${profile.targetLevel.shortLabel} · ${formatMinutes(profile.totalStudySeconds)} ጥናት"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onNavigate(routes.profiles) }) {
                                    Text(tr("Switch", "ቀይር"), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                XpPill(xp = profile.totalXp)
                                StreakPill(days = profile.currentStreak)
                            }
                        }
                    }
                }
            }
            val groupTones = listOf(VibrantTone.BLUE, VibrantTone.TANGERINE, VibrantTone.VIOLET, VibrantTone.GREEN)
            groups.forEachIndexed { groupIdx, (header, links) ->
                item(key = "header_$header") { SectionHeader(header, header) }
                item(key = "group_$header") {
                    AnimatedEntrance(key = "group_$header") {
                        AcademyCard(contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp)) {
                            links.forEachIndexed { idx, l ->
                                Surface(
                                    onClick = { onNavigate(l.route) },
                                    color = androidx.compose.ui.graphics.Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        val rowTone = if (idx == 0) groupTones[groupIdx % groupTones.size]
                                            else groupTones[(groupIdx + idx) % groupTones.size]
                                        VibrantIconBadge(l.icon, rowTone, size = 38.dp, iconSize = 20.dp)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                if (ui.isAmharicUi) l.titleAm else l.titleEn,
                                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold,
                                                maxLines = 2
                                            )
                                            if (!ui.isAmharicUi) {
                                                Text(
                                                    l.subtitleEn, style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                                                )
                                            }
                                        }
                                        Icon(
                                            AcademyBoldIcons.ArrowRight, contentDescription = null,
                                            tint = vibrantSpec(rowTone).strongInk, modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (idx < links.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 58.dp, end = 12.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class MoreRoutes(
    val flashcards: String, val decks: String, val notebook: String, val writing: String,
    val exams: String, val customQuiz: String, val dailyQuiz: String, val games: String,
    val translator: String, val tutor: String, val search: String,
    val stats: String, val achievements: String, val profiles: String, val backup: String,
    val settings: String, val about: String,
    val focus: String = "focus",
    val pictures: String = "pictures"
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(topBar = { AcademyTopBar(tr("About English Master Academy", "ስለ English Master Academy"), "v${BuildConfig.VERSION_NAME} · 100% offline", onBack = onBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AnimatedEntrance(key = "MoreScreen_175") {
                    Text("English Master Academy", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(tr("Built for Ethiopian learners · Pre-A1 to C1/C2", "ለኢትዮጵያ ተማሪዎች · Pre-A1 እስከ C1/C2"), color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                AnimatedEntrance(key = "MoreScreen_179") {
                    Card {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("What ships offline", "ከመስመር ውጭ የሚሰሩት"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("• 14,615 CEFR-tagged dictionary headwords with IPA (US/GB), definitions, examples & source-labeled Amharic glosses.")
                            Text("• 3,775 phrasal verbs, idioms, proverbs, collocations, expressions & confused-word pairs.")
                            Text("• 55 grammar topics + 30-term EN/AM glossary, Amharic transfer notes & common mistakes.")
                            Text("• 42 units, 126 CORE lessons + Business, Academic, University & Interview tracks; 1,294 questions & 62 exams.")
                            Text("• Reading (WPM + comprehension), 36 Piper listening tracks, 21 US/GB speaking scenarios + branching role-play, 119 pronunciation items.")
                            Text("• Deterministic writing rubric, EN↔AM phrase/dictionary translator, rule-based MASTER Tutor, SM-2 SRS, 13 offline games, multi-profile analytics & SHA-256 JSON backup.")
                            Text(tr("No INTERNET permission is declared. Content packs are verified by SHA-256 at first import.", "የINTERNET ፍቃድ አይጠየቅም።"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
            item {
                AnimatedEntrance(key = "MoreScreen_193") {
                    Card {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Honest capability boundaries", "ግልጽ ወሰኖች"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("• Amharic glosses are labeled CURATED (618), AHUN (11,235), or PENDING (2,762: English-only until reviewed).")
                            Text("• Translator output is exact-phrase or labeled word-by-word gloss, not neural MT; Amharic SOV word order needs human review.")
                            Text("• Writing feedback is a transparent rule-based rubric, not a human examiner or generative model.")
                            Text("• MASTER Tutor answers from bundled dictionary/grammar/rules only and says when a request needs generative AI.")
                            Text("• Speaking checks report transcript word-match only when Android provides a recognizer; self-recording comparison never invents a phoneme score.")
                            Text("• Game rivals (Sara, Dawit, Helen, Abel) are disclosed on-device probability simulations, not live players.")
                            Text("• 2,724 bundled Piper MP3s cover 908 headwords plus listening, speaking & pronunciation; other headwords use Android offline TTS when installed.")
                        }
                    }
                }
            }
            item {
                AnimatedEntrance(key = "MoreScreen_207") {
                    Card {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Content & voice attributions", "የይዘትና የድምፅ ምንጮች"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("• Princeton WordNet (NLTK WordNet 3.0 corpus) — WordNet license (English definitions & senses).")
                            Text("• Ahun Amharic–English dictionary database (CC0-1.0) — AHUN Amharic glosses.")
                            Text("• EnglishCue teaching datasets (CC BY 4.0) — phrasal verbs, collocations, confused words, idioms & CEFR cues.")
                            Text("• CEFR-J v1.5 (Tono Lab, TUFS) & Octanove C1/C2 profile (CC BY-SA 4.0); LexiCore-5000 v1.0.0 (CC BY 4.0) — level & frequency evidence.")
                            Text("• MAGPIE corpus (Haagsma et al., LREC 2020, CC BY 4.0) — sense-annotated idiom examples.")
                            Text("• Project Gutenberg #18442 (Baldwin, 1896) & #41111 (Hill ed., 1921) — US public-domain passages attributed per passage.")
                            Text("• Piper TTS (MIT runtime) with Rhasspy Piper voice models en_US-amy-low & en_GB-alan-low (per-voice dataset terms).")
                            Text("• Original curriculum, Amharic explanations, grammar glossary & exams authored for English Master Academy.")
                            Text("See docs/THIRD_PARTY_LICENSES.md in the source distribution for full license texts.", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
