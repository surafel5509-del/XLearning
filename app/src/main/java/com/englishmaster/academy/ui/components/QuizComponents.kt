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
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.PastelTone
import com.englishmaster.academy.ui.illustrations.StarRatingRow
import com.englishmaster.academy.ui.illustrations.pastelColors
import com.englishmaster.academy.ui.illustrations.rememberIllustrationServices
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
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
                    val brand = academyBrand
                    val container = when {
                        revealFeedback && isSelected && isCorrectOpt -> brand.successContainer
                        revealFeedback && isSelected && !isCorrectOpt -> brand.dangerContainer
                        revealFeedback && selectedAnswer != null && isCorrectOpt -> brand.successContainer.copy(alpha = 0.75f)
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val optionTextColor = when {
                        revealFeedback && isSelected && isCorrectOpt -> brand.onSuccessContainer
                        revealFeedback && isSelected && !isCorrectOpt -> brand.onDangerContainer
                        revealFeedback && selectedAnswer != null && isCorrectOpt -> brand.onSuccessContainer
                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val border = BorderStroke(
                        width = if (isSelected || (revealFeedback && selectedAnswer != null && isCorrectOpt)) 2.dp else 1.2.dp,
                        color = when {
                            revealFeedback && selectedAnswer != null && isCorrectOpt -> brand.success
                            revealFeedback && isSelected -> brand.danger
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                    val (slotPastel, onSlotPastel) = pastelColors(PastelTone.entries[optIndex % PastelTone.entries.size])
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = isSelected,
                                enabled = !locked,
                                role = Role.RadioButton,
                                onClick = { onAnswer(opt) }
                            ),
                        shape = RoundedCornerShape(16.dp),
                        color = container,
                        contentColor = optionTextColor,
                        border = border,
                        shadowElevation = if (isSelected) 0.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    revealFeedback && selectedAnswer != null && isCorrectOpt -> brand.success.copy(alpha = 0.18f)
                                    revealFeedback && isSelected && !isCorrectOpt -> brand.danger.copy(alpha = 0.16f)
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    else -> slotPastel
                                },
                                contentColor = when {
                                    revealFeedback && selectedAnswer != null && isCorrectOpt -> brand.onSuccessContainer
                                    revealFeedback && isSelected && !isCorrectOpt -> brand.onDangerContainer
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    else -> onSlotPastel
                                }
                            ) {
                                Text(
                                    ('A' + optIndex).toString(),
                                    modifier = Modifier.size(28.dp).wrapContentSize(Alignment.Center),
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold
                                )
                            }
                            Text(opt, style = MaterialTheme.typography.bodyLarge, color = optionTextColor, modifier = Modifier.weight(1f))
                            if (revealFeedback && selectedAnswer != null && isCorrectOpt) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = brand.success)
                            } else if (revealFeedback && isSelected) {
                                Icon(Icons.Default.Cancel, contentDescription = null, tint = brand.danger)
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
                val fbBrand = academyBrand
                val fbBg = if (answeredCorrectly) fbBrand.successContainer else fbBrand.dangerContainer
                val fbInk = if (answeredCorrectly) fbBrand.onSuccessContainer else fbBrand.onDangerContainer
                Surface(
                    color = fbBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, (if (answeredCorrectly) fbBrand.success else fbBrand.danger).copy(alpha = 0.30f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (answeredCorrectly) Icons.Default.CheckCircle else Icons.Default.Favorite,
                                contentDescription = null,
                                tint = if (answeredCorrectly) fbBrand.success else fbBrand.danger,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                if (answeredCorrectly) tr("Correct!", "ትክክል ነው!")
                                else tr("Not quite — correct answer: ${question.correctAnswer}", "የተሳሳተ — ትክክለኛ መልስ፦ ${question.correctAnswer}"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = fbInk
                            )
                        }
                        if (question.explanationEn.isNotBlank()) {
                            Text(question.explanationEn, style = MaterialTheme.typography.bodyMedium, color = fbInk)
                            if (LocalAcademyUi.current.showAmharic && question.explanationAm.isNotBlank()) {
                                Text(question.explanationAm, style = MaterialTheme.typography.bodySmall, color = fbInk.copy(alpha = 0.9f))
                            }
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
    val services = rememberIllustrationServices()
    val artSnap by produceState(initialValue = services.catalog.peek(), services) {
        if (!value.isReady) value = services.catalog.load()
    }
    val reward = artSnap.reward(percent)
    val stars = when { total <= 0 -> 0; percent >= 90 -> 3; percent >= 60 -> 2; else -> 1 }
    AcademyCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = (if (passed) academyBrand.sunny else MaterialTheme.colorScheme.primary).copy(alpha = 0.55f),
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (reward != null) {
                IllustrationArt(
                    item = reward,
                    modifier = Modifier.size(104.dp),
                    targetPx = 320,
                    corner = 22.dp,
                    tintPastel = academyBrand.pastelLemon
                )
            } else {
                IconBadge(
                    if (passed && percent >= 80) Icons.Default.EmojiEvents else if (passed) Icons.Default.TaskAlt else Icons.Default.Replay,
                    size = 64.dp, iconSize = 34.dp, corner = 20.dp,
                    tint = if (passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            }
            StarRatingRow(earned = stars, total = 3, size = 26.dp)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text("$percent%", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(tr("$correct of $total correct · +$xpEarned XP", "ከ$total $correct ትክክል · +$xpEarned XP"), style = MaterialTheme.typography.bodyLarge)
            if (passingPercent != null) {
                Text(
                    if (passed) tr("Passed (minimum $passingPercent%)", "ዓልፈዋል (ዝቅተኛ $passingPercent%)")
                    else tr("Below the $passingPercent% pass mark — review explanations and try again.", "ከ$passingPercent% በታች — ማብራሪያዎችን አንብበው እንደገና ይሞክሩ።"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (passed) academyBrand.success else academyBrand.danger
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
