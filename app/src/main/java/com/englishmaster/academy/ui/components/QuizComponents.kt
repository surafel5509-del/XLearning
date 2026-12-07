package com.englishmaster.academy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.core.common.QuestionType
import com.englishmaster.academy.domain.model.Question
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun QuestionCard(
    question: Question,
    index: Int,
    total: Int,
    selectedAnswer: String?,
    onAnswer: (String) -> Unit,
    modifier: Modifier = Modifier,
    revealFeedback: Boolean = true,
    shuffleSeed: Long = 0L,
    onSpeakContext: ((String) -> Unit)? = null,
    onLockAnswer: (() -> Unit)? = null,
    forceLocked: Boolean = false
) {
    val ui = LocalAcademyUi.current
    val options = remember(question.id, shuffleSeed) { question.shuffledOptions(shuffleSeed) }
    val isChoice = question.type == QuestionType.MCQ || question.type == QuestionType.TRUE_FALSE
    val locked = forceLocked || (revealFeedback && selectedAnswer != null && (isChoice || onLockAnswer == null))
    var draft by remember(question.id) { mutableStateOf(selectedAnswer.orEmpty()) }
    val answeredCorrectly = revealFeedback && selectedAnswer != null && question.isCorrect(selectedAnswer)

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CefrChip(question.level)
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = { Text(tr("${question.skill.labelEn} · ${index + 1}/$total", "${question.skill.labelAm} · ${index + 1}/$total")) }
                    )
                }
                if (onSpeakContext != null && question.contextText.isNotBlank()) {
                    IconButton(onClick = { onSpeakContext(question.contextText) }) {
                        Icon(Icons.Default.VolumeUp, contentDescription = tr("Listen", "አዳምጥ"), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (question.contextText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        question.contextText,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            BilingualBlock(
                en = question.promptEn,
                am = question.promptAm,
                enStyle = MaterialTheme.typography.titleMedium,
                enWeight = FontWeight.SemiBold
            )

            if (isChoice) {
                options.forEach { opt ->
                    val isSelected = opt == selectedAnswer
                    val isCorrectOpt = question.isCorrect(opt)
                    val container = when {
                        revealFeedback && isSelected && isCorrectOpt -> MaterialTheme.colorScheme.secondaryContainer
                        revealFeedback && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.errorContainer
                        revealFeedback && selectedAnswer != null && isCorrectOpt -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val border = BorderStroke(
                        width = if (isSelected || (revealFeedback && selectedAnswer != null && isCorrectOpt)) 1.5.dp else 1.dp,
                        color = when {
                            revealFeedback && selectedAnswer != null && isCorrectOpt -> MaterialTheme.colorScheme.secondary
                            revealFeedback && isSelected -> MaterialTheme.colorScheme.error
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = isSelected,
                                enabled = !locked,
                                role = Role.RadioButton,
                                onClick = { onAnswer(opt) }
                            ),
                        shape = RoundedCornerShape(12.dp),
                        color = container,
                        border = border
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = isSelected, onClick = null, enabled = !locked)
                            Text(opt, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (revealFeedback && selectedAnswer != null && isCorrectOpt) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            } else if (revealFeedback && isSelected) {
                                Icon(Icons.Default.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (!locked) draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            when (question.type) {
                                QuestionType.DICTATION -> tr("Type exactly what you hear", "የሰማኸውን በትክክል ጻፍ")
                                QuestionType.REORDER -> tr("Write the words in correct order", "ቃላቱን በትክክለኛ ቅደም ተከተል ጻፍ")
                                else -> tr("Your answer", "መልስህ")
                            }
                        )
                    },
                    singleLine = question.type != QuestionType.ERROR_CORRECTION,
                    enabled = !locked,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (draft.isNotBlank()) onAnswer(draft.trim())
                    })
                )
                if (!locked) {
                    Button(
                        onClick = { onAnswer(draft.trim()) },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.align(Alignment.End)
                    ) { Text(tr("Check answer", "መልስ ፈትሽ")) }
                }
            }

            if (revealFeedback && selectedAnswer != null) {
                HorizontalDivider()
                Surface(
                    color = (if (answeredCorrectly) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (answeredCorrectly) tr("Correct!", "ትክክል ነው!")
                            else tr("Not quite — correct answer: ${question.correctAnswer}", "የተሳሳተ — ትክክለኛ መልስ፦ ${question.correctAnswer}"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (answeredCorrectly) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                        )
                        if (question.explanationEn.isNotBlank()) {
                            BilingualBlock(
                                question.explanationEn, question.explanationAm,
                                enStyle = MaterialTheme.typography.bodyMedium,
                                amStyle = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuizResultCard(
    title: String,
    correct: Int,
    total: Int,
    xpEarned: Int,
    modifier: Modifier = Modifier,
    passingPercent: Int? = null,
    extraLines: List<String> = emptyList(),
    primaryLabel: String = tr("Done", "ጨርስ"),
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    val percent = if (total > 0) (correct * 100) / total else 0
    val passed = passingPercent == null || percent >= passingPercent
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                if (passed && percent >= 80) Icons.Default.EmojiEvents else if (passed) Icons.Default.TaskAlt else Icons.Default.Replay,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = if (passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            )
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("$percent%", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(tr("$correct of $total correct · +$xpEarned XP", "ከ$total $correct ትክክል · +$xpEarned XP"), style = MaterialTheme.typography.bodyLarge)
            if (passingPercent != null) {
                Text(
                    if (passed) tr("Passed (minimum $passingPercent%)", "ዓልፈዋል (ዝቅተኛ $passingPercent%)")
                    else tr("Below the $passingPercent% pass mark — review explanations and try again.", "ከ$passingPercent% በታች — ማብራሪያዎችን አንብበው እንደገና ይሞክሩ።"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                )
            }
            extraLines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(onClick = onSecondary) { Text(secondaryLabel) }
                }
                Button(onClick = onPrimary) { Text(primaryLabel) }
            }
        }
    }
}
