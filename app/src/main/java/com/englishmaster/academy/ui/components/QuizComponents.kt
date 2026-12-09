package com.englishmaster.academy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.core.common.QuestionType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.model.Question
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.PastelTone
import com.englishmaster.academy.ui.illustrations.StarRatingRow
import com.englishmaster.academy.ui.illustrations.pastelColors
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.testTag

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
    forceLocked: Boolean = false,
    tone: VibrantTone = questionToneFor(index),
    celebrate: Boolean = !forceLocked
) {
    val ui = LocalAcademyUi.current
    val options = remember(question.id, shuffleSeed) { question.shuffledOptions(shuffleSeed) }
    val isChoice = question.type == QuestionType.MCQ || question.type == QuestionType.TRUE_FALSE
    val hasAnswer = !selectedAnswer.isNullOrBlank()
    val locked = forceLocked || (revealFeedback && hasAnswer && (isChoice || onLockAnswer == null))
    var draft by remember(question.id) { mutableStateOf(selectedAnswer.orEmpty()) }
    val answeredCorrectly = revealFeedback && hasAnswer && question.isCorrect(selectedAnswer.orEmpty())
    val headerSpec = vibrantSpec(tone)
    val quizArt = rememberIllustrationSnapshot()

    Box(modifier.fillMaxWidth()) {
        AnimatedEntrance(key = question.id) {
            AcademyCard(
                modifier = Modifier.fillMaxWidth().testTag("question_card_${question.id}"),
                borderColor = when {
                    revealFeedback && hasAnswer && answeredCorrectly -> vibrantSpec(VibrantTone.GREEN).fill.copy(alpha = 0.45f)
                    revealFeedback && hasAnswer -> vibrantSpec(VibrantTone.CORAL).fill.copy(alpha = 0.45f)
                    else -> headerSpec.fill.copy(alpha = 0.45f)
                },
                contentPadding = PaddingValues(0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(headerSpec.fill).padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("Question ${index + 1} of $total", "ጥያቄ ${index + 1} ከ$total"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = headerSpec.onFill
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TonePill(text = question.level.shortLabel, tone = tone, testTag = "question_tone_${tone.name}")
                        TonePill(
                            text = tr(question.skill.labelEn, question.skill.labelAm),
                            tone = tone,
                            icon = question.skill.skillIcon()
                        )
                    }
                }
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (question.contextText.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onSpeakContext != null) {
                                val buddy = quizArt.coach("ill_263_fox", "question_${question.skill.name}")
                                if (buddy != null) {
                                    IllustrationArt(
                                        item = buddy, modifier = Modifier.size(48.dp), targetPx = 144,
                                        showHalo = false, contentDescription = null
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                color = headerSpec.soft,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, headerSpec.fill.copy(alpha = 0.20f))
                            ) {
                                Text(
                                    question.contextText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = headerSpec.onSoft
                                )
                            }
                            if (onSpeakContext != null) {
                                IconButton(onClick = { onSpeakContext(question.contextText) }) {
                                    Icon(
                                        AcademyBoldIcons.Volume,
                                        contentDescription = tr("Listen", "አዳምጥ"),
                                        tint = headerSpec.strongInk
                                    )
                                }
                            }
                        }
                    }

                    BilingualBlock(
                        en = question.promptEn,
                        am = question.promptAm,
                        enStyle = MaterialTheme.typography.titleLarge,
                        enWeight = FontWeight.ExtraBold
                    )

                    if (isChoice) {
                        options.forEachIndexed { optIndex, opt ->
                        AnimatedEntrance(key = "${question.id}:$optIndex", delayMs = optIndex * 45L) {
                            val isSelected = opt == selectedAnswer
                            val isCorrectOpt = question.isCorrect(opt)
                            val brand = academyBrand
                            val slotTone = listOf(VibrantTone.BLUE, VibrantTone.GREEN, VibrantTone.TANGERINE, VibrantTone.VIOLET)[optIndex % 4]
                            val slotSpec = vibrantSpec(slotTone)
                            val container = when {
                                revealFeedback && isSelected && isCorrectOpt -> brand.successContainer
                                revealFeedback && isSelected && !isCorrectOpt -> brand.dangerContainer
                                revealFeedback && hasAnswer && isCorrectOpt -> brand.successContainer.copy(alpha = 0.75f)
                                isSelected -> slotSpec.fill
                                else -> slotSpec.soft
                            }
                            val optionTextColor = when {
                                revealFeedback && isSelected && isCorrectOpt -> brand.onSuccessContainer
                                revealFeedback && isSelected && !isCorrectOpt -> brand.onDangerContainer
                                revealFeedback && hasAnswer && isCorrectOpt -> brand.onSuccessContainer
                                isSelected -> slotSpec.onFill
                                else -> slotSpec.onSoft
                            }
                            val border = BorderStroke(
                                width = if (isSelected || (revealFeedback && hasAnswer && isCorrectOpt)) 2.5.dp else 1.5.dp,
                                color = when {
                                    revealFeedback && hasAnswer && isCorrectOpt -> brand.success
                                    revealFeedback && isSelected -> brand.danger
                                    isSelected -> slotSpec.fill
                                    else -> slotSpec.fill.copy(alpha = if (isDarkSurface()) 0.55f else 0.40f)
                                }
                            )
                            val lipColor = when {
                                revealFeedback && hasAnswer && isCorrectOpt -> vibrantSpec(VibrantTone.GREEN).fill.copy(alpha = 0.45f)
                                revealFeedback && isSelected && !isCorrectOpt -> vibrantSpec(VibrantTone.CORAL).fill.copy(alpha = 0.45f)
                                isSelected -> slotSpec.lip
                                locked -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                else -> slotSpec.fill.copy(alpha = if (isDarkSurface()) 0.55f else 0.40f)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 3.dp)
                                    .background(lipColor, RoundedCornerShape(16.dp))
                                    .padding(bottom = 2.5.dp)
                                    .selectable(
                                        selected = isSelected,
                                        enabled = !locked,
                                        role = Role.RadioButton,
                                        onClick = { onAnswer(opt) }
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                color = container,
                                contentColor = optionTextColor,
                                border = border
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            revealFeedback && hasAnswer && isCorrectOpt -> brand.success.copy(alpha = 0.18f)
                                            revealFeedback && isSelected && !isCorrectOpt -> brand.danger.copy(alpha = 0.16f)
                                            else -> slotSpec.fill
                                        },
                                        contentColor = when {
                                            revealFeedback && hasAnswer && isCorrectOpt -> brand.onSuccessContainer
                                            revealFeedback && isSelected && !isCorrectOpt -> brand.onDangerContainer
                                            else -> slotSpec.onFill
                                        }
                                    ) {
                                        Text(
                                            ('A' + optIndex).toString(),
                                            modifier = Modifier.size(32.dp).wrapContentSize(Alignment.Center),
                                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Text(
                                        opt,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = optionTextColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (revealFeedback && hasAnswer && isCorrectOpt) {
                                        Icon(AcademyBoldIcons.Check, contentDescription = null, tint = optionTextColor, modifier = Modifier.size(22.dp))
                                    } else if (revealFeedback && isSelected) {
                                        Icon(AcademyBoldIcons.Close, contentDescription = null, tint = optionTextColor, modifier = Modifier.size(22.dp))
                                    }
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
                                tone = tone,
                                icon = AcademyBoldIcons.Check,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }

                    if (revealFeedback && hasAnswer) {
                        HorizontalDivider()
                        val fbSpec = vibrantSpec(if (answeredCorrectly) VibrantTone.GREEN else VibrantTone.CORAL)
                        val fbBg = fbSpec.soft
                        val fbInk = fbSpec.onSoft
                        Surface(
                            color = fbBg,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, fbSpec.fill.copy(alpha = 0.30f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(fbSpec.fill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (answeredCorrectly) AcademyBoldIcons.Check else AcademyBoldIcons.Close,
                                            contentDescription = null,
                                            tint = fbSpec.onFill,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        if (answeredCorrectly) tr("Good Job! Correct!", "በጣም ጥሩ! ትክክል ነው!")
                                        else tr("Not quite — correct answer: ${question.correctAnswer}", "የተሳሳተ — ትክክለኛ መልስ፦ ${question.correctAnswer}"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = fbInk,
                                        modifier = Modifier.weight(1f)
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
        if (celebrate) {
            ConfettiBurst(
                trigger = if (revealFeedback && hasAnswer && answeredCorrectly) "${question.id}:${selectedAnswer.orEmpty()}" else null,
                modifier = Modifier.matchParentSize()
            )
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
    val artSnap = rememberIllustrationSnapshot()
    val reward = artSnap.reward(percent)
    val passMark = passingPercent ?: 60
    val stars = when { total <= 0 -> 0; percent >= 90 -> 3; percent >= passMark -> 2; passed -> 2; else -> if (percent > 0) 1 else 0 }
    Box(modifier.fillMaxWidth()) {
    AcademyCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = (if (passed) academyBrand.sunny else MaterialTheme.colorScheme.primary).copy(alpha = 0.55f),
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val cheer = artSnap.coach("ill_228_boy", "result_${percent}")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reward != null) {
                IllustrationArt(
                    item = reward,
                    modifier = Modifier.size(104.dp),
                    targetPx = 320,
                    corner = 22.dp,
                    tintPastel = academyBrand.pastelLemon
                )
                if (cheer != null && passed) {
                    IllustrationArt(
                        item = cheer, modifier = Modifier.size(76.dp), targetPx = 192,
                        showHalo = false, contentDescription = null
                    )
                }
            } else {
                VibrantIconBadge(
                    icon = if (passed && percent >= 80) AcademyBoldIcons.Trophy else if (passed) AcademyBoldIcons.Check else AcademyBoldIcons.Refresh,
                    tone = if (passed) VibrantTone.SUNNY else VibrantTone.BLUE,
                    size = 64.dp, iconSize = 34.dp, filled = passed
                )
            }
            }
            StarRatingRow(earned = stars, total = 3, size = 26.dp)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            AnimatedCountUp(
                value = percent,
                suffix = "%",
                style = MaterialTheme.typography.displaySmall,
                color = vibrantSpec(if (passed) VibrantTone.GREEN else VibrantTone.CORAL).strongInk
            )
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
                    OutlineChunkyButton(
                        text = secondaryLabel,
                        onClick = onSecondary,
                        tone = VibrantTone.VIOLET,
                        icon = AcademyBoldIcons.Refresh,
                        modifier = Modifier.weight(1f)
                    )
                }
                ColorfulChunkyButton(
                    text = primaryLabel,
                    onClick = onPrimary,
                    tone = if (passed) VibrantTone.GREEN else VibrantTone.BLUE,
                    modifier = if (secondaryLabel != null && onSecondary != null) Modifier.weight(1f) else Modifier.fillMaxWidth()
                )
            }
        }
    }
        ConfettiBurst(trigger = if (passed) "$title:$percent" else null, modifier = Modifier.matchParentSize())
    }
}
