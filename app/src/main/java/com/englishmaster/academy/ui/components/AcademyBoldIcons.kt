package com.englishmaster.academy.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.path

/**
 * Bold professional icon set drawn on a 24dp grid with 2.3dp rounded strokes / solid geometric fills.
 * Independent of material-icons-extended so glyphs stay heavy, legible at 18–32dp, and consistent across
 * path nodes, duotone badges, bottom navigation, quiz options and game cards.
 */
object AcademyBoldIcons {
    private val ink = SolidColor(Color.White)

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private fun ImageVector.Builder.stroke(
        width: Float = 2.3f,
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit
    ) {
        path(
            stroke = ink,
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = fillType
        ) { block() }
    }

    private fun ImageVector.Builder.fill(
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit
    ) {
        path(fill = ink, pathFillType = fillType) { block() }
    }

    val Play: ImageVector by lazy {
        icon("BoldPlay") {
            fill {
                moveTo(7.5f, 5.2f)
                curveTo(7.5f, 4.1f, 8.7f, 3.5f, 9.6f, 4.1f)
                lineTo(18.8f, 10.8f)
                curveTo(19.6f, 11.4f, 19.6f, 12.6f, 18.8f, 13.2f)
                lineTo(9.6f, 19.9f)
                curveTo(8.7f, 20.5f, 7.5f, 19.9f, 7.5f, 18.8f)
                close()
            }
        }
    }

    val Star: ImageVector by lazy {
        icon("BoldStar") {
            fill {
                moveTo(12f, 2.6f)
                lineTo(14.9f, 8.5f)
                lineTo(21.4f, 9.4f)
                lineTo(16.7f, 14f)
                lineTo(17.8f, 20.5f)
                lineTo(12f, 17.5f)
                lineTo(6.2f, 20.5f)
                lineTo(7.3f, 14f)
                lineTo(2.6f, 9.4f)
                lineTo(9.1f, 8.5f)
                close()
            }
        }
    }

    val Flame: ImageVector by lazy {
        icon("BoldFlame") {
            fill(fillType = PathFillType.EvenOdd) {
                moveTo(13.2f, 2.2f)
                curveTo(14.8f, 6.2f, 19.5f, 8.4f, 19.5f, 13.6f)
                curveTo(19.5f, 18.1f, 16.2f, 21.5f, 12f, 21.5f)
                curveTo(7.8f, 21.5f, 4.5f, 18.1f, 4.5f, 13.6f)
                curveTo(4.5f, 10.3f, 6.6f, 7.6f, 9.2f, 5.4f)
                curveTo(9.0f, 8.0f, 10.1f, 9.6f, 11.2f, 10.3f)
                curveTo(11.4f, 7.4f, 12.0f, 4.6f, 13.2f, 2.2f)
                close()
                moveTo(12f, 12.4f)
                curveTo(10.4f, 14.2f, 9.1f, 15.4f, 9.1f, 17.0f)
                curveTo(9.1f, 18.6f, 10.4f, 19.6f, 12f, 19.6f)
                curveTo(13.6f, 19.6f, 14.9f, 18.6f, 14.9f, 17.0f)
                curveTo(14.9f, 15.4f, 13.5f, 14.0f, 12f, 12.4f)
                close()
            }
        }
    }

    val Bolt: ImageVector by lazy {
        icon("BoldBolt") {
            fill {
                moveTo(13.6f, 2f)
                lineTo(5.2f, 13.1f)
                curveTo(4.8f, 13.7f, 5.2f, 14.4f, 5.9f, 14.4f)
                horizontalLineTo(10.6f)
                lineTo(9.8f, 21.4f)
                curveTo(9.7f, 22.2f, 10.7f, 22.5f, 11.2f, 21.9f)
                lineTo(18.9f, 11.2f)
                curveTo(19.3f, 10.6f, 18.9f, 9.9f, 18.2f, 9.9f)
                horizontalLineTo(13.4f)
                lineTo(14.3f, 2.6f)
                curveTo(14.4f, 1.9f, 13.8f, 1.6f, 13.6f, 2f)
                close()
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        icon("BoldBook") {
            stroke(2.3f) {
                moveTo(12f, 6.2f)
                curveTo(9.8f, 4.4f, 6.6f, 4.2f, 3.2f, 4.8f)
                lineTo(3.2f, 18.6f)
                curveTo(6.6f, 18.0f, 9.8f, 18.2f, 12f, 19.8f)
                curveTo(14.2f, 18.2f, 17.4f, 18.0f, 20.8f, 18.6f)
                lineTo(20.8f, 4.8f)
                curveTo(17.4f, 4.2f, 14.2f, 4.4f, 12f, 6.2f)
                close()
                moveTo(12f, 6.2f)
                lineTo(12f, 19.8f)
            }
        }
    }

    val Headphones: ImageVector by lazy {
        icon("BoldHeadphones") {
            stroke(2.3f) {
                moveTo(4f, 14f)
                verticalLineTo(12f)
                curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
                verticalLineTo(14f)
                moveTo(4f, 13.5f)
                curveTo(4f, 12.4f, 4.9f, 11.6f, 6f, 11.6f)
                horizontalLineTo(7.2f)
                verticalLineTo(18.4f)
                horizontalLineTo(6f)
                curveTo(4.9f, 18.4f, 4f, 17.6f, 4f, 16.5f)
                close()
                moveTo(20f, 13.5f)
                curveTo(20f, 12.4f, 19.1f, 11.6f, 18f, 11.6f)
                horizontalLineTo(16.8f)
                verticalLineTo(18.4f)
                horizontalLineTo(18f)
                curveTo(19.1f, 18.4f, 20f, 17.6f, 20f, 16.5f)
                close()
            }
        }
    }

    val Mic: ImageVector by lazy {
        icon("BoldMic") {
            stroke(2.3f) {
                moveTo(9f, 6f)
                curveTo(9f, 4.3f, 10.3f, 3f, 12f, 3f)
                curveTo(13.7f, 3f, 15f, 4.3f, 15f, 6f)
                verticalLineTo(11.5f)
                curveTo(15f, 13.2f, 13.7f, 14.5f, 12f, 14.5f)
                curveTo(10.3f, 14.5f, 9f, 13.2f, 9f, 11.5f)
                close()
                moveTo(6f, 11f)
                curveTo(6f, 14.6f, 8.7f, 17f, 12f, 17f)
                curveTo(15.3f, 17f, 18f, 14.6f, 18f, 11f)
                moveTo(12f, 17f)
                verticalLineTo(20.8f)
                moveTo(8.8f, 20.8f)
                horizontalLineTo(15.2f)
            }
        }
    }

    /** Three heavy rounded bars matching the speaking showcase CTA in the reference slides. */
    val Waveform: ImageVector by lazy {
        icon("BoldWaveform") {
            stroke(3.2f) {
                moveTo(6.5f, 10f)
                verticalLineTo(14f)
                moveTo(12f, 6f)
                verticalLineTo(18f)
                moveTo(17.5f, 9f)
                verticalLineTo(15f)
            }
        }
    }

    val Chest: ImageVector by lazy {
        icon("BoldChest") {
            fill(fillType = PathFillType.EvenOdd) {
                moveTo(4f, 9f)
                curveTo(4f, 6.2f, 6.2f, 4.5f, 9f, 4.5f)
                horizontalLineTo(15f)
                curveTo(17.8f, 4.5f, 20f, 6.2f, 20f, 9f)
                verticalLineTo(18.8f)
                curveTo(20f, 19.5f, 19.4f, 20f, 18.7f, 20f)
                horizontalLineTo(5.3f)
                curveTo(4.6f, 20f, 4f, 19.5f, 4f, 18.8f)
                close()
                moveTo(6f, 10.8f)
                horizontalLineTo(10.2f)
                verticalLineTo(13.6f)
                horizontalLineTo(13.8f)
                verticalLineTo(10.8f)
                horizontalLineTo(18f)
                verticalLineTo(9.2f)
                horizontalLineTo(6f)
                close()
            }
        }
    }

    val Trophy: ImageVector by lazy {
        icon("BoldTrophy") {
            stroke(2.3f) {
                moveTo(7f, 4f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                curveTo(17f, 13.1f, 14.8f, 15.2f, 12f, 15.2f)
                curveTo(9.2f, 15.2f, 7f, 13.1f, 7f, 10f)
                close()
                moveTo(7f, 6f)
                horizontalLineTo(3.8f)
                curveTo(3.8f, 9.6f, 5.2f, 11.2f, 7.6f, 11.5f)
                moveTo(17f, 6f)
                horizontalLineTo(20.2f)
                curveTo(20.2f, 9.6f, 18.8f, 11.2f, 16.4f, 11.5f)
                moveTo(12f, 15.2f)
                verticalLineTo(19.2f)
                moveTo(8.2f, 20f)
                horizontalLineTo(15.8f)
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        icon("BoldShield") {
            stroke(2.3f) {
                moveTo(12f, 3f)
                lineTo(19.5f, 6f)
                verticalLineTo(11.8f)
                curveTo(19.5f, 16.3f, 16.4f, 19.3f, 12f, 21f)
                curveTo(7.6f, 19.3f, 4.5f, 16.3f, 4.5f, 11.8f)
                verticalLineTo(6f)
                close()
                moveTo(8.8f, 12f)
                lineTo(11.2f, 14.4f)
                lineTo(15.5f, 9.8f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("BoldCheck") {
            stroke(2.8f) {
                moveTo(5f, 12.5f)
                lineTo(10f, 17.2f)
                lineTo(19f, 7.2f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("BoldClose") {
            stroke(2.8f) {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("BoldLock") {
            stroke(2.3f) {
                moveTo(6f, 10.5f)
                horizontalLineTo(18f)
                verticalLineTo(20f)
                horizontalLineTo(6f)
                close()
                moveTo(8.5f, 10.5f)
                verticalLineTo(7.5f)
                curveTo(8.5f, 5.5f, 9.8f, 4f, 12f, 4f)
                curveTo(14.2f, 4f, 15.5f, 5.5f, 15.5f, 7.5f)
                verticalLineTo(10.5f)
            }
            fill {
                moveTo(11f, 14f)
                horizontalLineTo(13f)
                verticalLineTo(17f)
                horizontalLineTo(11f)
                close()
            }
        }
    }

    val Gamepad: ImageVector by lazy {
        icon("BoldGamepad") {
            stroke(2.3f) {
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                curveTo(19.8f, 7f, 21f, 10f, 20.6f, 14.5f)
                curveTo(20.3f, 18f, 17.8f, 18.6f, 15.8f, 16f)
                horizontalLineTo(8.2f)
                curveTo(6.2f, 18.6f, 3.7f, 18f, 3.4f, 14.5f)
                curveTo(3f, 10f, 4.2f, 7f, 7f, 7f)
                close()
                moveTo(7.5f, 10.2f)
                verticalLineTo(13.8f)
                moveTo(5.8f, 12f)
                horizontalLineTo(9.2f)
                moveTo(15.5f, 11f)
                horizontalLineTo(15.6f)
                moveTo(17.6f, 13.2f)
                horizontalLineTo(17.7f)
            }
        }
    }

    val Cards: ImageVector by lazy {
        icon("BoldCards") {
            stroke(2.2f) {
                moveTo(8.5f, 3.5f)
                horizontalLineTo(18.5f)
                curveTo(19.4f, 3.5f, 20f, 4.2f, 20f, 5.2f)
                verticalLineTo(14.5f)
                curveTo(20f, 15.4f, 19.4f, 16f, 18.5f, 16f)
                horizontalLineTo(8.5f)
                curveTo(7.6f, 16f, 7f, 15.4f, 7f, 14.5f)
                verticalLineTo(5.2f)
                curveTo(7f, 4.2f, 7.6f, 3.5f, 8.5f, 3.5f)
                close()
                moveTo(4f, 7.8f)
                verticalLineTo(18.5f)
                curveTo(4f, 19.6f, 4.8f, 20.2f, 5.8f, 20.2f)
                horizontalLineTo(16.5f)
            }
        }
    }

    val Target: ImageVector by lazy {
        icon("BoldTarget") {
            stroke(2.2f) {
                moveTo(20f, 12f)
                curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
                curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
                curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
                close()
                moveTo(16f, 12f)
                curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
                curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f)
                curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f)
                curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f)
                close()
            }
            fill {
                moveTo(13.5f, 12f)
                curveTo(13.5f, 12.8f, 12.8f, 13.5f, 12f, 13.5f)
                curveTo(11.2f, 13.5f, 10.5f, 12.8f, 10.5f, 12f)
                curveTo(10.5f, 11.2f, 11.2f, 10.5f, 12f, 10.5f)
                curveTo(12.8f, 10.5f, 13.5f, 11.2f, 13.5f, 12f)
                close()
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        icon("BoldSparkles") {
            fill {
                moveTo(11f, 3f)
                curveTo(11.8f, 7.8f, 13.2f, 9.2f, 18f, 10f)
                curveTo(13.2f, 10.8f, 11.8f, 12.2f, 11f, 17f)
                curveTo(10.2f, 12.2f, 8.8f, 10.8f, 4f, 10f)
                curveTo(8.8f, 9.2f, 10.2f, 7.8f, 11f, 3f)
                close()
                moveTo(18f, 14f)
                curveTo(18.4f, 16.6f, 19.2f, 17.4f, 21f, 17.8f)
                curveTo(19.2f, 18.2f, 18.4f, 19f, 18f, 21f)
                curveTo(17.6f, 19f, 16.8f, 18.2f, 15f, 17.8f)
                curveTo(16.8f, 17.4f, 17.6f, 16.6f, 18f, 14f)
                close()
            }
        }
    }

    val GradCap: ImageVector by lazy {
        icon("BoldGradCap") {
            fill {
                moveTo(12f, 3.2f)
                lineTo(22f, 8f)
                lineTo(12f, 12.8f)
                lineTo(2f, 8f)
                close()
                moveTo(5.5f, 10.6f)
                verticalLineTo(15.2f)
                curveTo(5.5f, 17.5f, 18.5f, 17.5f, 18.5f, 15.2f)
                verticalLineTo(10.6f)
                lineTo(12f, 13.8f)
                close()
            }
            stroke(2f) {
                moveTo(20.5f, 9f)
                verticalLineTo(15f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        icon("BoldArrowRight") {
            stroke(2.6f) {
                moveTo(4f, 12f)
                horizontalLineTo(19.5f)
                moveTo(13.5f, 6f)
                lineTo(19.5f, 12f)
                lineTo(13.5f, 18f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("BoldRefresh") {
            stroke(2.4f) {
                moveTo(19.5f, 8f)
                curveTo(18.3f, 5.4f, 15.5f, 4f, 12.2f, 4f)
                curveTo(7.8f, 4f, 4.5f, 7.6f, 4.5f, 12f)
                curveTo(4.5f, 16.4f, 7.8f, 20f, 12.2f, 20f)
                curveTo(15.8f, 20f, 18.8f, 17.7f, 19.6f, 14.5f)
                moveTo(19.5f, 3.8f)
                verticalLineTo(8.2f)
                horizontalLineTo(15.2f)
            }
        }
    }

    val Home: ImageVector by lazy {
        icon("BoldHome") {
            stroke(2.4f) {
                moveTo(3.5f, 10.6f)
                lineTo(12f, 3.6f)
                lineTo(20.5f, 10.6f)
                moveTo(5.8f, 9.2f)
                verticalLineTo(19.6f)
                curveTo(5.8f, 20.2f, 6.2f, 20.6f, 6.8f, 20.6f)
                horizontalLineTo(10f)
                verticalLineTo(14.8f)
                horizontalLineTo(14f)
                verticalLineTo(20.6f)
                horizontalLineTo(17.2f)
                curveTo(17.8f, 20.6f, 18.2f, 20.2f, 18.2f, 19.6f)
                verticalLineTo(9.2f)
            }
        }
    }

    val Grid: ImageVector by lazy {
        icon("BoldGrid") {
            stroke(2.4f) {
                moveTo(4f, 4f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(4f)
                close()
                moveTo(14f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                close()
                moveTo(4f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(14f, 14f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(14f)
                close()
            }
        }
    }

    val Volume: ImageVector by lazy {
        icon("BoldVolume") {
            fill {
                moveTo(3.5f, 9f)
                horizontalLineTo(7f)
                lineTo(11.5f, 5f)
                curveTo(12.1f, 4.5f, 13f, 4.9f, 13f, 5.7f)
                verticalLineTo(18.3f)
                curveTo(13f, 19.1f, 12.1f, 19.5f, 11.5f, 19f)
                lineTo(7f, 15f)
                horizontalLineTo(3.5f)
                close()
            }
            stroke(2.2f) {
                moveTo(15.8f, 8.8f)
                curveTo(17.3f, 10.6f, 17.3f, 13.4f, 15.8f, 15.2f)
                moveTo(18.4f, 6.2f)
                curveTo(21.2f, 9.4f, 21.2f, 14.6f, 18.4f, 17.8f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("BoldSearch") {
            stroke(2.6f) {
                moveTo(15.8f, 10.4f)
                curveTo(15.8f, 13.4f, 13.4f, 15.8f, 10.4f, 15.8f)
                curveTo(7.4f, 15.8f, 5f, 13.4f, 5f, 10.4f)
                curveTo(5f, 7.4f, 7.4f, 5f, 10.4f, 5f)
                curveTo(13.4f, 5f, 15.8f, 7.4f, 15.8f, 10.4f)
                close()
                moveTo(14.4f, 14.4f)
                lineTo(20f, 20f)
            }
        }
    }

    val Flag: ImageVector by lazy {
        icon("BoldFlag") {
            stroke(2.4f) {
                moveTo(5.5f, 21f)
                verticalLineTo(3.5f)
                moveTo(5.5f, 4f)
                curveTo(9f, 2.5f, 11f, 5.8f, 18.5f, 4.2f)
                verticalLineTo(14f)
                curveTo(11f, 15.6f, 9f, 12.3f, 5.5f, 13.8f)
                close()
            }
        }
    }

    /** Faceted gem used for total XP / achievement currency in the top stat strip. */
    val Gem: ImageVector by lazy {
        icon("BoldGem") {
            stroke(2.2f) {
                moveTo(7f, 3.8f)
                horizontalLineTo(17f)
                lineTo(21f, 9.2f)
                lineTo(12f, 20.5f)
                lineTo(3f, 9.2f)
                close()
                moveTo(3f, 9.2f)
                horizontalLineTo(21f)
                moveTo(9.2f, 9.2f)
                lineTo(12f, 20.5f)
                lineTo(14.8f, 9.2f)
                moveTo(7f, 3.8f)
                lineTo(9.2f, 9.2f)
                moveTo(17f, 3.8f)
                lineTo(14.8f, 9.2f)
            }
        }
    }

    val Pen: ImageVector by lazy {
        icon("BoldPen") {
            stroke(2.3f) {
                moveTo(4.5f, 19.5f)
                lineTo(5.4f, 15.6f)
                lineTo(15.8f, 5.2f)
                curveTo(17.0f, 4.0f, 18.8f, 4.0f, 20.0f, 5.2f)
                curveTo(21.2f, 6.4f, 21.2f, 8.2f, 20.0f, 9.4f)
                lineTo(9.6f, 19.8f)
                close()
                moveTo(14.2f, 6.8f)
                lineTo(18.4f, 11.0f)
            }
        }
    }

    val Stop: ImageVector by lazy {
        icon("BoldStop") {
            fill {
                moveTo(7f, 6f)
                horizontalLineTo(17f)
                curveTo(17.6f, 6f, 18f, 6.4f, 18f, 7f)
                verticalLineTo(17f)
                curveTo(18f, 17.6f, 17.6f, 18f, 17f, 18f)
                horizontalLineTo(7f)
                curveTo(6.4f, 18f, 6f, 17.6f, 6f, 17f)
                verticalLineTo(7f)
                curveTo(6f, 6.4f, 6.4f, 6f, 7f, 6f)
                close()
            }
        }
    }

    val Question: ImageVector by lazy {
        icon("BoldQuestion") {
            stroke(2.7f) {
                moveTo(8.4f, 8.6f)
                curveTo(8.6f, 6.2f, 10.1f, 4.8f, 12.2f, 4.8f)
                curveTo(14.5f, 4.8f, 16f, 6.3f, 16f, 8.4f)
                curveTo(16f, 10.8f, 12.2f, 11.2f, 12.2f, 14.2f)
                moveTo(12.2f, 18.2f)
                lineTo(12.3f, 18.3f)
            }
        }
    }
    val Pause: ImageVector by lazy {
        icon("BoldPause") {
            fill {
                moveTo(7.5f, 5f)
                horizontalLineTo(9.5f)
                curveTo(10.3f, 5f, 10.8f, 5.5f, 10.8f, 6.3f)
                verticalLineTo(17.7f)
                curveTo(10.8f, 18.5f, 10.3f, 19f, 9.5f, 19f)
                horizontalLineTo(7.5f)
                curveTo(6.7f, 19f, 6.2f, 18.5f, 6.2f, 17.7f)
                verticalLineTo(6.3f)
                curveTo(6.2f, 5.5f, 6.7f, 5f, 7.5f, 5f)
                close()
                moveTo(14.5f, 5f)
                horizontalLineTo(16.5f)
                curveTo(17.3f, 5f, 17.8f, 5.5f, 17.8f, 6.3f)
                verticalLineTo(17.7f)
                curveTo(17.8f, 18.5f, 17.3f, 19f, 16.5f, 19f)
                horizontalLineTo(14.5f)
                curveTo(13.7f, 19f, 13.2f, 18.5f, 13.2f, 17.7f)
                verticalLineTo(6.3f)
                curveTo(13.2f, 5.5f, 13.7f, 5f, 14.5f, 5f)
                close()
            }
        }
    }

    val Clock: ImageVector by lazy {
        icon("BoldClock") {
            stroke(2.3f) {
                moveTo(12f, 3.2f)
                curveTo(16.86f, 3.2f, 20.8f, 7.14f, 20.8f, 12f)
                curveTo(20.8f, 16.86f, 16.86f, 20.8f, 12f, 20.8f)
                curveTo(7.14f, 20.8f, 3.2f, 16.86f, 3.2f, 12f)
                curveTo(3.2f, 7.14f, 7.14f, 3.2f, 12f, 3.2f)
                close()
                moveTo(12f, 7.2f)
                lineTo(12f, 12.2f)
                lineTo(15.4f, 14.2f)
            }
        }
    }
}
