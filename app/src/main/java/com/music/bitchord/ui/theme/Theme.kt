package com.music.bitchord.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppFont

// Nuta's accent follows the time of day, as on the web app: sky blue in the
// morning (05:00 to 12:00), violet through the day, deep blue at night
// (20:00 to 05:00). It tints the dark theme, which is the app's own look.
enum class Daypart(val accent: Color, val onAccent: Color) {
    Morning(Color(0xFF5CC8FF), Color(0xFF06202F)),
    Day(Color(0xFF8175FF), Color(0xFF0F0B2E)),
    Night(Color(0xFF3F6BFF), Color(0xFFFFFFFF)),
    ;

    companion object {
        fun at(hour: Int): Daypart = when {
            hour in 5..11 -> Morning
            hour >= 20 || hour < 5 -> Night
            else -> Day
        }

        fun now(): Daypart = at(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
    }
}

/** The current daypart, shared by every reader; BitChordTheme refreshes it every minute. */
private val liveDaypart = mutableStateOf(Daypart.now())

/** The brand accent right now. Read inside composition so it re-tints with the daypart. */
val AccentRed: Color get() = liveDaypart.value.accent

/**
 * Nuta's dark theme: the deep navy surfaces the app has always painted, with
 * the daypart accent as the primary colour. These are the colours the app
 * shipped with; the light theme below is the light palette from the rebrand.
 */
private fun nutaDarkColors(d: Daypart) = darkColorScheme(
    primary = d.accent,
    onPrimary = d.onAccent,
    background = Color(0xFF151824),
    onBackground = Color(0xFFEDF1E4),
    surface = Color(0xFF1D2231),
    onSurface = Color(0xFFEDF1E4),
    surfaceVariant = Color(0xFF282E40),
    onSurfaceVariant = Color(0xFF9AA1B2),
    outline = Color(0xFF353C50),
)

/**
 * Nuta's light theme, from the rebrand: a near-white page, white cards, lime
 * accents. Kept so Light stays Nuta instead of landing on BitChord's
 * black-on-white scheme.
 */
private val NutaLightColors = lightColorScheme(
    primary = Color(0xFF5E8C00),
    onPrimary = Color.White,
    background = Color(0xFFF7F8F2),
    onBackground = Color(0xFF161A22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161A22),
    surfaceVariant = Color(0xFFEBEFE2),
    onSurfaceVariant = Color(0xFF68705C),
    outline = Color(0xFFD6DACB),
)

@Composable
fun BitChordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    font: AppFont = AppFont.DEFAULT,
    content: @Composable () -> Unit,
) {
    // The daypart accent is Nuta's, so it keeps ticking whichever theme is up.
    LaunchedEffect(Unit) {
        while (true) {
            liveDaypart.value = Daypart.now()
            delay(60_000L)
        }
    }
    val isPersian = LocalConfiguration.current.locales.get(0)?.language == "fa"
    MaterialTheme(
        colorScheme = if (darkTheme) nutaDarkColors(liveDaypart.value) else NutaLightColors,
        typography = when {
            isPersian -> VazirmatnTypography
            font == AppFont.LEGACY -> LegacyTypography
            else -> BitChordTypography
        },
        content = content,
    )
}

/**
 * Draws the status and navigation bar glyphs dark or light.
 *
 * `enableEdgeToEdge()` decides this from the *system* dark-mode setting, which
 * is the wrong input the moment the in-app theme disagrees with it: Light theme
 * on a phone in dark mode left white icons on a white bar, invisible. The bars
 * have to follow the content the app is actually painting. The player supplies
 * its own stable light-icon value and paints contrast behind it; every other
 * surface follows the theme. Hence a parameter rather than reading it here.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

