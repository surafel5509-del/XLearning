package com.englishmaster.academy.ui.practice

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.study.SrsHomeViewModel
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
    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(srsVm)) },
        topBar = {
            AcademyTopBar(
                tr("Practice & Test", "ልምምድና ፈተና"),
                tr("${s.level.shortLabel} · ${s.dueCount} flashcards due", "${s.level.shortLabel} · ${s.dueCount} ካርዶች"),
                actions = { IconButton(onClick = onSearch) { Icon(Icons.Default.Search, tr("Search", "ፈልግ")) } }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                ElevatedCard(onClick = onDaily, colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
                    Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("Today's Daily Challenge", "የዛሬው የዕለት ፈተና"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(tr("10 deterministic questions · identical offline all day · up to +40 XP", "10 ጥያቄዎች · በየቀኑ አዲስ · እስከ +40 XP"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ElevatedCard(onClick = onFlashcards, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Style, null, tint = MaterialTheme.colorScheme.secondary)
                            Text("${s.dueCount}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(tr("SRS flashcards", "የSRS ካርዶች"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    ElevatedCard(onClick = onCustom, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary)
                            Text(tr("Custom", "ብጁ"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(tr("Build a quiz", "ፈተና ስራ"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            item { PracticeActionCard(Icons.Default.Healing, tr("Weakness Repair Quiz", "የድክመት ማጠናከሪያ"), tr("Retargets your unresolved mistakes & weakest grammar tags.", "ያልተፈቱ ስህተቶችዎን ያለማዕ ያደርጋል።"), onWeakness) }
            item { PracticeActionCard(Icons.Default.SportsEsports, tr("Game Arcade · 13 modes", "ጨዋታዎች · 13 አይነት"), tr("Crossword, memory, scramble, spelling, speed quiz & simulated local rivals.", "ክሮስወርድ፣ ትውስታ፣ ፊደል እና የአካባቢ ውድድር።"), onGames) }
            item { PracticeActionCard(Icons.Default.Assignment, tr("Exams · Unit / Final / IELTS / TOEFL style", "ፈተናዎች"), tr("Timed, palette navigation, flags & full answer review.", "ሰዓት የተገደበላቸው፣ ከዝርዝር መልስ ግምገማ ጋር።"), onExams) }
            item { PracticeActionCard(Icons.Default.Speed, tr("CEFR Placement Test", "የCEFR ደረጃ መለየት"), tr("Find or re-check your recommended starting level.", "የሚመከርዎትን ደረጃ ይወስኑ።"), onPlacement) }
        }
    }
}

@Composable
private fun PracticeActionCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick) {
        ListItem(
            headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text(body) },
            leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) },
            trailingContent = { Icon(Icons.Default.ChevronRight, null) }
        )
    }
}
