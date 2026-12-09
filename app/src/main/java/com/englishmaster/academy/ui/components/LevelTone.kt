package com.englishmaster.academy.ui.components

import com.englishmaster.academy.core.common.CefrLevel

/** One vibrant tone per CEFR level, so a word's level is recognisable at a glance. */
fun levelTone(level: CefrLevel): VibrantTone = when (level) {
    CefrLevel.PRE_A1 -> VibrantTone.SUNNY
    CefrLevel.A1 -> VibrantTone.BLUE
    CefrLevel.A2 -> VibrantTone.SKY
    CefrLevel.B1 -> VibrantTone.GREEN
    CefrLevel.B2 -> VibrantTone.VIOLET
    CefrLevel.C1 -> VibrantTone.TANGERINE
    CefrLevel.C2 -> VibrantTone.CORAL
}
