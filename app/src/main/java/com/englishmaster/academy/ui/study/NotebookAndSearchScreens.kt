package com.englishmaster.academy.ui.study

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.BookmarkType
import com.englishmaster.academy.domain.engine.search.GlobalSearchResult
import com.englishmaster.academy.domain.engine.search.SearchResultType
import com.englishmaster.academy.domain.model.Bookmark
import com.englishmaster.academy.domain.model.PersonalNote
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.lexicon.VocabListRow
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun NotebookScreen(
    vm: NotebookViewModel,
    initialTab: Int = 0,
    onBack: (() -> Unit)? = null,
    onOpenBookmark: (Bookmark) -> Unit,
    onOpenWord: (Long) -> Unit,
    onWeaknessQuiz: () -> Unit,
    onOpenWriting: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(initialTab) { vm.setTab(initialTab) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }
    var noteDialog by remember { mutableStateOf<PersonalNote?>(null) }
    var newNoteRequested by remember { mutableStateOf(false) }

    if (newNoteRequested || noteDialog != null) {
        NoteEditorDialog(
            initial = noteDialog,
            onDismiss = { newNoteRequested = false; noteDialog = null },
            onSave = { note -> vm.saveNote(note); newNoteRequested = false; noteDialog = null }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                tr("Study Notebook", "የጥናት ማስታወሻ"),
                tr("Mistakes · word notes · notes · bookmarks", "ስህተቶች · የቃል ማስታወሻ · ማስታወሻዎች · ምልክቶች"),
                onBack = onBack,
                actions = {
                    IconButton(onClick = onOpenWriting) { Icon(Icons.Default.EditNote, tr("Saved writing", "የተቀመጡ ጽሑፎች")) }
                    if (s.tab == 2) IconButton(onClick = { newNoteRequested = true }) { Icon(Icons.Default.NoteAdd, tr("New note", "አዲስ ማስታወሻ")) }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = s.tab, edgePadding = 12.dp) {
                val unresolved = s.mistakes.count { !it.resolved }
                Tab(s.tab == 0, { vm.setTab(0) }, text = { Text(tr("Mistakes ($unresolved)", "ስህተቶች ($unresolved)")) })
                Tab(s.tab == 1, { vm.setTab(1) }, text = { Text(tr("Words (${s.notebookWords.size})", "ቃላት (${s.notebookWords.size})")) })
                Tab(s.tab == 2, { vm.setTab(2) }, text = { Text(tr("Notes (${s.notes.size})", "ማስታወሻ (${s.notes.size})")) })
                Tab(s.tab == 3, { vm.setTab(3) }, text = { Text(tr("Bookmarks (${s.bookmarks.size})", "ምልክቶች (${s.bookmarks.size})")) })
            }

            OutlinedTextField(
                value = s.query, onValueChange = vm::setQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(tr("Filter this tab…", "እዚህ ውስጥ ፈልግ…")) },
                leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
            )
            val q = s.query.trim()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (s.tab) {
                    0 -> {
                        item {
                            AnimatedEntrance(key = "NotebookAndSearchScreens_91") {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = s.showResolved, onClick = vm::toggleResolved, label = { Text(tr("Include resolved", "የተፈቱንም ጨምር")) })
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = onWeaknessQuiz) { Text(tr("Practice weak areas", "ልምምድ")) }
                                }
                            }
                        }
                        val list = s.mistakes.filter { (s.showResolved || !it.resolved) && (q.isBlank() || it.promptText.contains(q, true) || it.topicTag.contains(q, true) || it.correctAnswer.contains(q, true)) }
                        if (list.isEmpty()) {
                            item { EmptyStateCard(tr("No open mistakes", "ያልተፈታ ስህተት የለም"), tr("Missed questions from lessons, reading, listening, exams & games appear here automatically. Answering a missed question correctly resolves it.", "ከልምምዶች የተሳሳቷቸው ጥያቄዎች በራስ-ሰር እዚህ ይመዘገባሉ።"), icon = Icons.Default.FactCheck) }
                        }
                        items(list, key = { it.id }) { m ->
                            ElevatedCard {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${m.skill.labelEn} · ${m.sourceType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        if (m.topicTag.isNotBlank()) Text(m.topicTag, style = MaterialTheme.typography.labelSmall)
                                        Spacer(Modifier.weight(1f))
                                        if (m.occurrences > 1) InfoPill(Icons.Default.Repeat, "×${m.occurrences}", tint = MaterialTheme.colorScheme.error)
                                        if (m.resolved) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                    }
                                    Text(m.promptText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(tr("Your answer: ${m.userAnswer}", "የእርስዎ መልስ፦ ${m.userAnswer}"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                    Text(tr("Correct: ${m.correctAnswer}", "ትክክል፦ ${m.correctAnswer}"), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    BilingualBlock(m.explanationEn, m.explanationAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!m.resolved) {
                                            OutlinedButton(onClick = { vm.resolveMistake(m.id) }) {
                                                Icon(Icons.Default.Check, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(tr("Mark mastered", "ተማርኩት"))
                                            }
                                        } else {
                                            TextButton(onClick = { vm.reopenMistake(m.id) }) { Text(tr("Reopen", "እንደገና ክፈት")) }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        IconButton(onClick = { vm.deleteMistake(m.id) }) { Icon(Icons.Default.DeleteOutline, tr("Delete", "ሰርዝ")) }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val list = s.notebookWords.filter { q.isBlank() || it.first.word.contains(q, true) || it.second.personalNote.contains(q, true) || it.first.translationAm.contains(q, true) }
                        if (list.isEmpty()) {
                            item { EmptyStateCard(tr("No saved word notes yet", "የቃል ማስታወሻ የለም"), tr("Open any word in Dictionary and write your own note or example.", "በመዝገበ ቃላት ማንኛውንም ቃል ከፍተው ማስታወሻ ይጻፉ።"), icon = Icons.Default.Bookmarks) }
                        }
                        items(list, key = { it.first.id }) { (w, p) ->
                            var draft by remember(w.id, p.personalNote) { mutableStateOf(p.personalNote) }
                            Card {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(w.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        CefrChip(w.level)
                                        IconButton(onClick = { vm.playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word) }) { Icon(Icons.Default.VolumeUp, null) }
                                        IconButton(onClick = { onOpenWord(w.id) }) { Icon(Icons.Default.OpenInNew, tr("Open word", "ክፈት")) }
                                    }
                                    if (w.translationAm.isNotBlank() && ui.showAmharic) Text(w.translationAm, style = MaterialTheme.typography.bodyMedium)
                                    Text(w.definitionEn, style = MaterialTheme.typography.bodySmall)
                                    OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(), label = { Text(tr("My note", "ማስታወሻዬ")) }, minLines = 2)
                                    Row {
                                        OutlinedButton(onClick = { vm.saveWordNote(w.id, draft) }) { Text(tr("Save note", "አስቀምጥ")) }
                                        Spacer(Modifier.weight(1f))
                                        TextButton(onClick = { vm.removeNotebookWord(w.id) }) { Text(tr("Remove", "አውጣ")) }
                                    }
                                }
                            }
                        }
                        if (s.favorites.isNotEmpty()) {
                            item { SectionHeader(tr("Favorite words (${s.favorites.size})", "ተወዳጅ ቃላት (${s.favorites.size})"), "ተወዳጅ ቃላት") }
                            items(s.favorites.take(30), key = { "fav_${it.id}" }) { w ->
                                VocabListRow(w, ui.showAmharic, onPlay = { vm.playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word) }, onClick = { onOpenWord(w.id) })
                            }
                        }
                    }

                    2 -> {
                        val list = s.notes.filter { q.isBlank() || it.title.contains(q, true) || it.body.contains(q, true) || it.tags.any { t -> t.contains(q, true) } }
                            .sortedWith(compareByDescending<PersonalNote> { it.isPinned }.thenByDescending { it.updatedAt })
                        if (list.isEmpty()) {
                            item { EmptyStateCard(tr("No personal notes yet", "ማስታወሻ የለም"), tr("Capture classroom rules, Amharic reminders, or study goals. All notes are searchable offline.", "ማስታወሻዎችን ይመዝግቡ።"), icon = Icons.Default.StickyNote2, actionLabel = tr("Write a note", "ማስታወሻ ጻፍ"), onAction = { newNoteRequested = true }) }
                        }
                        items(list, key = { it.id }) { n ->
                            ElevatedCard(onClick = { noteDialog = n }) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (n.isPinned) Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(n.title.ifBlank { tr("Untitled note", "ያልተሰየመ") }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { vm.saveNote(n.copy(isPinned = !n.isPinned)) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.PushPin, tr("Pin", "አሰቃቅል"), modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { vm.deleteNote(n.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.DeleteOutline, tr("Delete", "ሰርዝ"), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(n.body, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    if (n.tags.isNotEmpty()) Text(n.tags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    3 -> {
                        item {
                            AnimatedEntrance(key = "NotebookAndSearchScreens_194") {
                                ChipSelectorRow(BookmarkType.entries, s.bookmarkFilter, { it.labelEn }, vm::setBookmarkFilter, allLabel = tr("All", "ሁሉም"))
                            }
                        }
                        val list = s.bookmarks.filter { q.isBlank() || it.title.contains(q, true) || it.subtitle.contains(q, true) }
                        if (list.isEmpty()) {
                            item { EmptyStateCard(tr("No bookmarks yet", "ምልክት የለም"), tr("Bookmark words, grammar topics, readings & phrases for quick access.", "ለፈጣን መመለስ ምልክት ያድርጉ።"), icon = Icons.Default.BookmarkBorder) }
                        }
                        items(list, key = { "${it.itemType}_${it.itemId}" }) { b ->
                            OutlinedCard(onClick = { onOpenBookmark(b) }) {
                                ListItem(
                                    headlineContent = { Text(b.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = { Text("${b.itemType.labelEn} · ${b.subtitle}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingContent = { Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { IconButton(onClick = { vm.removeBookmark(b) }) { Icon(Icons.Default.BookmarkRemove, tr("Remove", "አውጣ")) } }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteEditorDialog(initial: PersonalNote?, onDismiss: () -> Unit, onSave: (PersonalNote) -> Unit) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var tags by remember(initial?.id) { mutableStateOf(initial?.tags?.joinToString(", ").orEmpty()) }
    var pinned by remember(initial?.id) { mutableStateOf(initial?.isPinned ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) tr("Edit note", "ማስታወሻ አርትዕ") else tr("New note", "አዲስ ማስታወሻ")) },
        text = {
            Column(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "ርዕስ")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it }, label = { Text(tr("Note (English or Amharic)", "ማስታወሻ")) }, minLines = 5, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tags, { tags = it }, label = { Text(tr("Tags (comma separated)", "መለያዎች")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text(tr("Pin to top", "ከላይ አሰቃቅል"))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        PersonalNote(
                            id = initial?.id ?: 0L, profileId = initial?.profileId ?: "",
                            title = title, body = body, linkedType = initial?.linkedType, linkedId = initial?.linkedId,
                            tags = tags.split(',').map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.distinct(),
                            colorKey = initial?.colorKey ?: "default", isPinned = pinned,
                            createdAt = initial?.createdAt ?: now, updatedAt = now
                        )
                    )
                }, enabled = title.isNotBlank() || body.isNotBlank()
            ) { Text(tr("Save", "አስቀምጥ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ሰርዝ")) } }
    )
}

@Composable
fun GlobalSearchScreen(
    vm: GlobalSearchViewModel,
    initialQuery: String = "",
    onBack: () -> Unit,
    onOpenResult: (GlobalSearchResult) -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(initialQuery) { if (initialQuery.isNotBlank()) vm.setQuery(initialQuery) }

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Search Everything", "ሁሉንም ፈልግ"), tr("Dictionary · grammar · phrases · lessons · notes", "መዝገበ ቃላት · ሰዋሰው · ሐረጎች · ትምህርቶች"), onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = s.query, onValueChange = vm::setQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(tr("Type English or Amharic (2+ chars)…", "በእንግሊዝኛ ወይም በአማርኛ ይፈልጉ…")) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (s.query.isNotEmpty()) IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Default.Clear, null) } },
                singleLine = true
            )
            ChipSelectorRow(SearchResultType.entries, s.type, { it.labelEn }, vm::setType, modifier = Modifier.padding(horizontal = 16.dp), allLabel = tr("All", "ሁሉም"))
            if (s.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.query.trim().length >= 2 && !s.searching && s.results.isEmpty()) {
                    item { EmptyStateCard(tr("No matches for “${s.query}”", "ውጤት አልተገኘም"), tr("Check spelling or try a root word.", "ፊደሉን ያረጋግጡ ወይም መሠረታዊ ቃል ይሞክሩ።"), icon = Icons.Default.SearchOff) }
                }
                items(s.results, key = { "${it.type}_${it.id}" }) { r ->
                    ElevatedCard(onClick = { onOpenResult(r) }) {
                        ListItem(
                            overlineContent = { Text(r.type.labelEn + (r.levelCode?.let { " · $it" } ?: "")) },
                            headlineContent = { Text(r.title, fontWeight = FontWeight.SemiBold) },
                            supportingContent = {
                                Column {
                                    if (r.subtitle.isNotBlank()) Text(r.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (r.secondaryText.isNotBlank()) Text(r.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                }
                            },
                            leadingContent = {
                                Icon(
                                    when (r.type) {
                                        SearchResultType.WORD -> Icons.Default.Book
                                        SearchResultType.GRAMMAR -> Icons.Default.Rule
                                        SearchResultType.LESSON -> Icons.Default.School
                                        SearchResultType.READING -> Icons.Default.MenuBook
                                        SearchResultType.PHRASE -> Icons.Default.FormatQuote
                                        SearchResultType.NOTE -> Icons.Default.StickyNote2
                                    }, null, tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
