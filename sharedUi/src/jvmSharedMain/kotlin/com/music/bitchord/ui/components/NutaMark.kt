package com.music.bitchord.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Nuta's mark: one wavy "N" drawn as three ribbons. Same geometry as the web
 * app (viewBox 240 x 195 after the ribbons' offsets). The ribbons take the
 * time-of-day accent: a darker one behind, the accent, a lighter one in front.
 *
 * Only this mark animates with playback: while [playing] the ribbons drift up
 * and down out of step with each other; paused, they rest.
 */
private const val N_PATH =
    "M71 200 L66 110 C65 80 90 62 118 72 C150 85 175 130 200 142 C225 152 245 130 240 100 L229 25"

/** Width over height of the mark's drawing area. */
const val NUTA_ASPECT = 240f / 195f

@Composable
fun NutaMark(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    /** Draws all three ribbons in this one colour (at three strengths) instead of the accent set. */
    single: Color? = null,
    playing: Boolean = false,
) {
    val path = remember { PathParser().parsePathString(N_PATH).toPath() }
    val phase = if (playing) {
        rememberInfiniteTransition(label = "nuta-mark").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
            label = "nuta-phase",
        ).value
    } else {
        0f
    }
    val colors = if (single != null) {
        listOf(single.copy(alpha = 0.5f), single.copy(alpha = 0.75f), single)
    } else {
        listOf(lerp(accent, Color.Black, 0.22f), accent, lerp(accent, Color.White, 0.4f))
    }
    Canvas(modifier.aspectRatio(NUTA_ASPECT)) {
        val s = size.width / 240f
        withTransform({
            scale(s, s, Offset.Zero)
            translate(left = -16f, top = -15f)
        }) {
            colors.forEachIndexed { i, color ->
                val dy = if (playing) (sin(phase + i * 0.9f) * 6f) else 0f
                withTransform({ translate(left = -40f + 20f * i, top = dy) }) {
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 20f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

/** The header wordmark: the N, then "uta" in white, in the app's own font. */
@Composable
fun NutaWordmark(
    height: Dp,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
) {
    val fontSize = with(LocalDensity.current) { height.toSp() } * 1.05f
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        NutaMark(Modifier.height(height), playing = playing)
        Spacer(Modifier.width(2.dp))
        Text(
            text = "uta",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = fontSize,
                lineHeight = fontSize,
            ),
            fontWeight = FontWeight.W800,
            color = Color.White,
            modifier = Modifier.offset(y = height * 0.1f),
        )
    }
}
