package com.music.bitchord.lockscreen

import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.components.NUTA_ASPECT
import com.music.bitchord.ui.components.NutaMark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URL

/** Colours lifted from the cover: the glow, the tint and the progress line all come from here. */
data class LockPalette(val accent: Color, val deep: Color, val pale: Color)

data class LockArt(val bitmap: ImageBitmap?, val palette: LockPalette?)

private fun mix(a: Color, b: Color, t: Float): Color = lerp(a, b, t)

private fun hsvOf(color: Int): FloatArray = FloatArray(3).also { AndroidColor.colorToHSV(color, it) }

private fun paletteOf(bitmap: android.graphics.Bitmap): LockPalette? {
    val palette = androidx.palette.graphics.Palette.from(bitmap)
        .clearFilters()
        .maximumColorCount(32)
        .generate()
    val candidates = listOfNotNull(
        palette.vibrantSwatch,
        palette.lightVibrantSwatch,
        palette.darkVibrantSwatch,
        palette.mutedSwatch,
        palette.dominantSwatch,
    )
    val best = candidates.maxByOrNull { swatch ->
        val hsv = hsvOf(swatch.rgb)
        hsv[1] * (0.35f + hsv[2])
    } ?: return null
    val hsv = hsvOf(best.rgb)
    val hue = hsv[0]
    // Pushed bright and saturated enough to read as a glow on a dark card; the
    // pale end is the same hue taken most of the way to white.
    val accent = AndroidColor.HSVToColor(floatArrayOf(hue, hsv[1].coerceAtLeast(0.45f), 0.95f))
    val deep = AndroidColor.HSVToColor(floatArrayOf(hue, (hsv[1] * 0.75f).coerceAtLeast(0.35f), 0.18f))
    val pale = AndroidColor.HSVToColor(floatArrayOf(hue, (hsv[1] * 0.22f).coerceIn(0.03f, 0.16f), 0.97f))
    return LockPalette(Color(accent), Color(deep), Color(pale))
}

@Composable
fun rememberLockArt(song: Song?): LockArt? {
    val url = song?.thumbnailUrl
    val art by produceState<LockArt?>(initialValue = null, url) {
        value = withContext(Dispatchers.IO) {
            if (url.isNullOrBlank()) return@withContext null
            runCatching {
                val bitmap = URL(url).openStream().use { BitmapFactory.decodeStream(it) }
                    ?: return@runCatching null
                LockArt(bitmap.asImageBitmap(), paletteOf(bitmap))
            }.getOrNull()
        }
    }
    return art
}

private fun formatTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000L
    return "%d:%02d".format(total / 60L, total % 60L)
}

@Composable
fun NutaLockCard(
    song: Song?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    variant: LockVariant,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleVariant: () -> Unit,
) {
    val art = rememberLockArt(song)
    val accent = art?.palette?.accent ?: Color(0xFF8B8CFF)
    val deep = art?.palette?.deep ?: Color(0xFF151521)
    val pale = art?.palette?.pale ?: Color(0xFFF3EDE4)

    val light = variant == LockVariant.C
    val ink = if (light) Color(0xFF221B12) else Color.White
    val inkDim = if (light) Color(0x99221B12) else Color(0xCCFFFFFF)

    val tint = when (variant) {
        LockVariant.A -> mix(deep, accent, 0.16f).copy(alpha = 0.82f)
        LockVariant.B -> mix(deep, accent, 0.12f).copy(alpha = 0.26f)
        LockVariant.C -> mix(pale, accent, 0.10f).copy(alpha = 0.88f)
        LockVariant.D -> mix(deep, accent, 0.20f).copy(alpha = 0.20f)
    }
    val glowAlpha = when (variant) {
        LockVariant.A -> 0.26f
        LockVariant.B -> 0.22f
        LockVariant.C -> 0.18f
        LockVariant.D -> 0.62f
    }
    val edgeWhite = when (variant) {
        LockVariant.A -> 0.18f
        LockVariant.B -> 0.42f
        LockVariant.C -> 0.65f
        LockVariant.D -> 0.30f
    }
    val corner = 22.dp
    val shape = RoundedCornerShape(corner)

    var showLabel by remember { mutableStateOf(true) }
    LaunchedEffect(variant) {
        showLabel = true
        delay(1900)
        showLabel = false
    }

    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp, vertical = 15.dp)
    ) {
        // The glow: a soft ring on the card's own edge, strongest at the
        // corners, dying almost to nothing along the straight runs. Four
        // widening passes stand in for a blur, so it costs nothing and reads
        // the same on every API level.
        Canvas(Modifier.matchParentSize()) {
            val inset = 15.dp.toPx()
            val radius = corner.toPx()
            for (pass in 0..4) {
                val grow = (pass * 1.6f).dp.toPx()
                val alpha = glowAlpha * (1f - pass * 0.19f) * 0.5f
                drawRoundRect(
                    color = accent.copy(alpha = alpha.coerceAtLeast(0f)),
                    topLeft = Offset(inset - grow, inset - grow),
                    size = Size(
                        (size.width - inset * 2f) + grow * 2f,
                        (size.height - inset * 2f) + grow * 2f,
                    ),
                    cornerRadius = CornerRadius(radius + grow),
                    style = Stroke(width = (1.3f + pass * 1.5f).dp.toPx()),
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(tint)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.55f),
                            Color.White.copy(alpha = edgeWhite),
                            accent.copy(alpha = 0.40f),
                        )
                    ),
                    shape = shape,
                )
                .padding(horizontal = 11.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(57.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    art?.bitmap?.let { bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "Nothing playing",
                        color = ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song?.artist ?: "Nuta",
                        color = inkDim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Canvas(Modifier.width(24.dp).height(16.dp)) {
                    val bars = floatArrayOf(0.42f, 0.78f, 1f, 0.62f, 0.88f)
                    val step = size.width / bars.size
                    bars.forEachIndexed { index, height ->
                        val barHeight = size.height * height
                        val x = step * index + step / 2f
                        drawLine(
                            color = ink.copy(alpha = 0.75f),
                            start = Offset(x, (size.height - barHeight) / 2f),
                            end = Offset(x, (size.height + barHeight) / 2f),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            Spacer(Modifier.height(9.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (light) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.24f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.85f), mix(accent, Color.White, 0.35f))
                            )
                        )
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(positionMs), color = inkDim, fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (durationMs > 0L) "-" + formatTime(durationMs - positionMs) else "-",
                    color = inkDim,
                    fontSize = 10.sp,
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = ink,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onPrevious() }
                            .padding(5.dp),
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = ink,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onTogglePlay() }
                            .padding(5.dp),
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = ink,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onNext() }
                            .padding(5.dp),
                    )
                }
                Box(Modifier.width(46.dp), contentAlignment = Alignment.CenterEnd) {
                    NutaMark(
                        modifier = Modifier
                            .width(22.dp)
                            .aspectRatio(NUTA_ASPECT)
                            .clickable { onCycleVariant() },
                        accent = accent,
                        single = if (light) ink else null,
                        playing = isPlaying,
                    )
                }
            }
        }

        if (showLabel) {
            Text(
                text = variant.label,
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-13).dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}
