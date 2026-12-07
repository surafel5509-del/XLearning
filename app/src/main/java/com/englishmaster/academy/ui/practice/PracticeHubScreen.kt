package com.englishmaster.academy.ui.practice

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.study.SrsHomeViewModel
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr

@Composable
fun PracticeHubScreen(
    srsVm: SrsHomeViewModel,
    onDaily: () -> Unit,
    onCustom: () -> Unit,
    onWeakness: () -> Unit,
    onFlashcards: () -> Unit,
    onGames: () -> Unit,
    onExams: () -> Unit,
    onPlacement: () -> Unit,
    onSearch: () -> Unit
) {
    val s by srsVm.state.collectAsStateWithLifecycle()
    val brand = academyBrand
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(srsVm)) },
        topBar = {
            AcademyTopBar(
                tr("Practice & Test", "ልምምድና ፈተና"),
                tr("${s.level.shortLabel} · ${s.dueCount} flashcards due", "${s.level.shortLabel} · ${s.dueCount} ካርዶች"),
                actions = { IconButton(onClick = onSearch) { Icon(Icons.Default.Search, tr("Search", "ፈልግ")) } }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    onClick = onDaily, shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent, shadowElevation = 2.dp
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd)))
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            IconBadge(
                                Icons.Default.CalendarToday, tint = brand.heroHighlight,
                                containerColor = Color.White.copy(alpha = 0.15f), size = 48.dp, corner = 15.dp
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    tr("Today's Daily Challenge", "የዛሬው የዕለት ፈተና"),
                                    style = MaterialTheme.typography.titleLarge, color = brand.onHero, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    tr("10 questions · offline all day · up to +40 XP", "10 ጥያቄዎች · በየቀኑ አዲስ · እስከ +40 XP"),
                                    style = MaterialTheme.typography.bodySmall, color = brand.onHeroMuted
                                )
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = brand.onHero)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AcademyCard(
                        onClick = onFlashcards, modifier = Modifier.weight(1f),
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                    ) {
                        IconBadge(Icons.Default.Style, tint = MaterialTheme.colorScheme.secondary, size = 38.dp, corner = 12.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("${s.dueCount}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(tr("SRS flashcards", "የSRS ካርዶች"), style = MaterialTheme.typography.labelLarge, maxLines = 2)
                    }
                    AcademyCard(
                        onClick = onCustom, modifier = Modifier.weight(1f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    ) {
                        IconBadge(Icons.Default.Tune, tint = MaterialTheme.colorScheme.primary, size = 38.dp, corner = 12.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(tr("Custom", "ብጁ"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(tr("Build a quiz", "ፈተና ስራ"), style = MaterialTheme.typography.labelLarge, maxLines = 2)
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(tr("Targeted practice & exams", "የታለመ ልምምድና ፈተና"), "የታለመ ልምምድና ፈተና")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AcademyActionRow(
                        Icons.Default.Healing, tr("Weakness Repair Quiz", "የድክመት ማጠናከሪያ"),
                        tr("Retargets unresolved mistakes & weakest grammar tags.", "ያልተፈቱ ስህተቶችዎንና ደካማ ሰዋሰውን ያለማዕ ያደርጋል።"),
                        onWeakness, tint = MaterialTheme.colorScheme.error
                    )
                    AcademyActionRow(
                        Icons.Default.SportsEsports, tr("Game Arcade · 13 modes", "ጨዋታዎች · 13 አይነት"),
                        tr("Crossword, memory, scramble, spelling, speed quiz & local rivals.", "ክሮስወርድ፣ ትውስታ፣ ፊደል እና የአካባቢ ውድድር።"),
                        onGames, tint = MaterialTheme.colorScheme.tertiary
                    )
                    AcademyActionRow(
                        Icons.Default.Assignment, tr("Exams · Unit / Final / IELTS / TOEFL", "ፈተናዎች · ክፍል / መጨረሻ / IELTS / TOEFL"),
                        tr("Timed, palette navigation, flags & full answer review.", "ሰዓት የተገደበላቸው፣ ከዝርዝር መልስ ግምገማ ጋር።"),
                        onExams, tint = MaterialTheme.colorScheme.primary
                    )
                    AcademyActionRow(
                        Icons.Default.Speed, tr("CEFR Placement Test", "የCEFR ደረጃ መለየት"),
                        tr("Find or re-check your recommended starting level.", "የሚመከርዎትን የመነሻ ደረጃ ይወስኑ።"),
                        onPlacement, tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}
