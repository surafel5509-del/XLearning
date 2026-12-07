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
import androidx.compose.ui.text.style.TextAlign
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

    AcademyCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                options.forEachIndexed { optIndex, opt ->
                    val isSelected = opt == selectedAnswer
                    val isCorrectOpt = question.isCorrect(opt)
                    val container = when {
                        revealFeedback && isSelected && isCorrectOpt -> MaterialTheme.colorScheme.secondaryContainer
                        revealFeedback && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.errorContainer
                        revealFeedback && selectedAnswer != null && isCorrectOpt -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val optionTextColor = when {
                        revealFeedback && isSelected && isCorrectOpt -> MaterialTheme.colorScheme.onSecondaryContainer
                        revealFeedback && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.onErrorContainer
                        revealFeedback && selectedAnswer != null && isCorrectOpt -> MaterialTheme.colorScheme.onSecondaryContainer
                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val border = BorderStroke(
                        width = if (isSelected || (revealFeedback && selectedAnswer != null && isCorrectOpt)) 1.6.dp else 1.dp,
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
                        shape = RoundedCornerShape(14.dp),
                        color = container,
                        contentColor = optionTextColor,
                        border = border
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            ) {
                                Text(
                                    ('A' + optIndex).toString(),
                                    modifier = Modifier.size(28.dp).wrapContentSize(Alignment.Center),
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold
                                )
                            }
                            Text(opt, style = MaterialTheme.typography.bodyLarge, color = optionTextColor, modifier = Modifier.weight(1f))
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
                    AcademyPrimaryButton(
                        text = tr("Check answer", "መልስ ፈትሽ"),
                        onClick = { onAnswer(draft.trim()) },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.align(Alignment.End)
                    )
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
    AcademyCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = (if (passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary).copy(alpha = 0.35f),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(
                if (passed && percent >= 80) Icons.Default.EmojiEvents else if (passed) Icons.Default.TaskAlt else Icons.Default.Replay,
                size = 64.dp, iconSize = 34.dp, corner = 20.dp,
                tint = if (passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            )
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(
                        onClick = onSecondary, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(secondaryLabel, maxLines = 2, textAlign = TextAlign.Center) }
                }
                AcademyPrimaryButton(
                    text = primaryLabel, onClick = onPrimary,
                    modifier = if (secondaryLabel != null && onSecondary != null) Modifier.weight(1f) else Modifier.fillMaxWidth()
                )
            }
        }
    }
}
