package com.englishmaster.academy.ui.more

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.backup.BackupImportMode
import com.englishmaster.academy.core.backup.BackupManager
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.tr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun BackupScreen(
    vm: BackupViewModel,
    onBack: () -> Unit,
    onRestored: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val shareBackupTitle = tr("Share backup", "ምትኬ አጋራ")
    val snackbarHost = remember { SnackbarHostState() }
    var confirmMode by remember { mutableStateOf<BackupImportMode?>(null) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupManager.MIME_TYPE)) { uri ->
        if (uri != null) vm.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.inspect(uri)
    }

    confirmMode?.let { mode ->
        val sum = s.inspected
        AlertDialog(
            onDismissRequest = { confirmMode = null },
            icon = { Icon(if (mode == BackupImportMode.REPLACE_ALL) Icons.Default.WarningAmber else Icons.Default.MergeType, null) },
            title = { Text(if (mode == BackupImportMode.REPLACE_ALL) tr("Replace all local learner data?", "ሁሉንም ይተካ?") else tr("Merge backup into this device?", "ምትኬውን አዋህድ?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(mode.descriptionEn)
                    if (sum != null) Text(tr("File: ${sum.profileCount} profile(s) (${sum.profileNames.joinToString(", ")}), ${sum.totalRecords} records.", "${sum.profileCount} መገለጫዎች · ${sum.totalRecords} መዝገቦች"), style = MaterialTheme.typography.bodySmall)
                    if (mode == BackupImportMode.REPLACE_ALL) {
                        Text(tr("An automatic safety snapshot of current data is saved in app storage before replacing. Content packs (dictionary/curriculum) are never touched.", "ከመተካቱ በፊት የአሁኑ መረጃ ራስ-ሰር ምትኬ ይቀመጣል።"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(tr("Matching profile IDs update shared records; colliding history rows get new IDs so other profiles are not overwritten.", "የሚጋሩ የታሪክ መዝገቦች አዲስ ID ይሰጣቸዋል።"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { confirmMode = null; vm.restore(mode, onRestored) },
                    colors = if (mode == BackupImportMode.REPLACE_ALL) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()
                ) { Text(if (mode == BackupImportMode.REPLACE_ALL) tr("Save snapshot & replace", "ተካ") else tr("Merge", "አዋህድ")) }
            },
            dismissButton = { TextButton(onClick = { confirmMode = null }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }, topBar = { AcademyTopBar(tr("Backup & Restore", "ምትኬ እና መመለስ"), tr("Versioned JSON · SHA-256 verified", "JSON · SHA-256 የተረጋገጠ"), onBack = onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            s.error?.let { ErrorBanner(it) }

            Card {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Export learner data", "መረጃ ላክ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(tr("${s.profileCount} profile(s) · ${s.recordCount} learner records on this device.", "${s.profileCount} መገለጫዎች · ${s.recordCount} መዝገቦች"), style = MaterialTheme.typography.bodySmall)
                    Text(tr("Includes profiles, XP/streaks, lesson & exam progress, SRS schedules, custom decks, mistakes, notes, bookmarks, saved writing, tutor history & app preferences. The bundled dictionary/audio stay in the APK.", "መገለጫዎችን፣ XP፣ SRS፣ ማስታወሻዎችንና ቅንብሮችን ያካትታል።"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = {
                            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(java.time.LocalDateTime.now())
                            exportLauncher.launch("english_master_academy_$stamp.json")
                        }, enabled = !s.busy && s.profileCount > 0, modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.SaveAlt, null); Spacer(Modifier.width(8.dp)); Text(tr("Save backup to file / Drive / SD", "ምትኬ አስቀምጥ"))
                    }
                    OutlinedButton(
                        onClick = {
                            vm.buildShareIntent { intent ->
                                runCatching { ctx.startActivity(Intent.createChooser(intent, shareBackupTitle)) }
                            }
                        }, enabled = !s.busy && s.profileCount > 0, modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text(tr("Share backup file", "ምትኬ አጋራ"))
                    }
                    s.lastSummary?.let { sum ->
                        Text(tr("Last export ✓ ${sum.profileCount} profiles · ${sum.totalRecords} records", "የመጨረሻ ላክ ✓ ${sum.totalRecords}"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            Card {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Restore from a backup", "ከምትኬ መልስ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf(BackupManager.MIME_TYPE, "application/octet-stream", "text/plain")) },
                        enabled = !s.busy, modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text(tr("Choose & verify backup file", "የምትኬ ፋይል ምረጥ"))
                    }
                    val inspected = s.inspected
                    if (inspected != null) {
                        val whenText = remember(inspected.exportedAt) {
                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.ofEpochMilli(inspected.exportedAt).atZone(ZoneId.systemDefault()))
                        }
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr("✓ Format & SHA-256 checksum verified", "✓ ቅርጸትና SHA-256 ተረጋግጧል"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                                Text("Exported: $whenText\nProfiles: ${inspected.profileNames.joinToString(", ").ifBlank { "—" }}\nRecords: ${inspected.totalRecords}", style = MaterialTheme.typography.bodySmall)
                                Button(onClick = { confirmMode = BackupImportMode.MERGE }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                                    Text(tr("Merge (${BackupImportMode.MERGE.labelEn})", "አዋህድ"))
                                }
                                OutlinedButton(onClick = { confirmMode = BackupImportMode.REPLACE_ALL }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                                    Text(tr("Replace all (${BackupImportMode.REPLACE_ALL.labelEn})", "ሁሉንም ተካ"))
                                }
                                TextButton(onClick = vm::clearInspected, modifier = Modifier.align(androidx.compose.ui.Alignment.End)) { Text(tr("Dismiss", "ዝጋ")) }
                            }
                        }
                    }
                    s.lastRestore?.let { r ->
                        Text(tr("Last restore ✓ ${r.mode.name}: ${r.profileCount} profiles · ${r.totalRecords} records", "መመለስ ተሳክቷል ✓"), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Privacy & integrity", "ግላዊነትና ታማኝነት"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("• Backups never leave this device unless you choose a destination or share target.")
                    Text("• Android cloud backup / device-transfer extraction is disabled so profiles stay under your control.")
                    Text("• Modified or corrupted files fail the SHA-256 check before any database transaction begins.")
                }
            }
        }
    }
}
