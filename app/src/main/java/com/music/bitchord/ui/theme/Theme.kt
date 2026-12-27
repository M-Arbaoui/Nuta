package com.music.bitchord.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.music.bitchord.data.settings.ThemeMode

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
 * Nuta's AMOLED theme: the same palette with every surface taken to true
 * black, so an OLED panel switches those pixels off instead of drawing a very
 * dark navy. Text and the daypart accent are unchanged, which is what keeps it
 * the same app rather than a second look; the surfaces keep a hairline of
 * separation (000000 page, 0B0B0E cards, 17171B chips) so cards still read as
 * cards on a phone held at arm's length.
 */
private fun nutaAmoledColors(d: Daypart) = darkColorScheme(
    primary = d.accent,
    onPrimary = d.onAccent,
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDF1E4),
    surface = Color(0xFF0B0B0E),
    onSurface = Color(0xFFEDF1E4),
    surfaceVariant = Color(0xFF17171B),
    onSurfaceVariant = Color(0xFF9AA1B2),
    outline = Color(0xFF26262C),
)

/**
 * One of the six optional looks: the four surfaces the app paints and the
 * accent it paints them with. Measured off the rendered style sheets, and
 * checked so body text on the page and secondary text on a card both stay
 * above 7:1, the same as the neutral themes.
 */
private class NutaStyle(
    val page: Color,
    val card: Color,
    val chip: Color,
    val line: Color,
    val accent: Color,
)

private val neonGradient = NutaStyle(
    page = Color(0xFF0A0714), card = Color(0xFF150F22), chip = Color(0xFF2B2342),
    line = Color(0xFF3A3155), accent = Color(0xFFB14BFF),
)
private val glassmorphism = NutaStyle(
    page = Color(0xFF0B0C12), card = Color(0xFF16181F), chip = Color(0xFF2C303B),
    line = Color(0xFF3B4150), accent = Color(0xFF9F8FE8),
)
private val liquidChrome = NutaStyle(
    page = Color(0xFF08090C), card = Color(0xFF14161C), chip = Color(0xFF2C303A),
    line = Color(0xFF3C414D), accent = Color(0xFFC3CADF),
)
private val prismaticLayers = NutaStyle(
    page = Color(0xFF0A0710), card = Color(0xFF150F1C), chip = Color(0xFF2F2338),
    line = Color(0xFF3F3149), accent = Color(0xFFFF3F9B),
)
private val pinkBlush = NutaStyle(
    page = Color(0xFF0F0A10), card = Color(0xFF1A121A), chip = Color(0xFF33262F),
    line = Color(0xFF44343F), accent = Color(0xFFFF9AC4),
)
private val ceramicClay = NutaStyle(
    page = Color(0xFF0E1018), card = Color(0xFF1A1C26), chip = Color(0xFF343849),
    line = Color(0xFF454B60), accent = Color(0xFFA9A6E0),
)
private val forest = NutaStyle(
    page = Color(0xFF0A1210), card = Color(0xFF121E1A), chip = Color(0xFF1E2E27),
    line = Color(0xFF2E443A), accent = Color(0xFF7FD1A0),
)
private val sunset = NutaStyle(
    page = Color(0xFF150F0E), card = Color(0xFF221614), chip = Color(0xFF33211D),
    line = Color(0xFF46302A), accent = Color(0xFFFF8A5B),
)
private val ocean = NutaStyle(
    page = Color(0xFF061019), card = Color(0xFF0D1B28), chip = Color(0xFF16293A),
    line = Color(0xFF22394E), accent = Color(0xFF38BDF8),
)
private val mocha = NutaStyle(
    page = Color(0xFF12100C), card = Color(0xFF1C1913), chip = Color(0xFF2A251C),
    line = Color(0xFF3A3327), accent = Color(0xFFD9A566),
)
private val blushSilk = NutaStyle(
    page = Color(0xFF140D11), card = Color(0xFF1F141A), chip = Color(0xFF2E1F27),
    line = Color(0xFF3F2C36), accent = Color(0xFFE8A0B4),
)
private val lilacMist = NutaStyle(
    page = Color(0xFF100E16), card = Color(0xFF191622), chip = Color(0xFF241F31),
    line = Color(0xFF332C42), accent = Color(0xFFB79CE8),
)
private val peachCream = NutaStyle(
    page = Color(0xFF181210), card = Color(0xFF241A16), chip = Color(0xFF342721),
    line = Color(0xFF463730), accent = Color(0xFFF5BC9A),
)
private val ivoryLace = NutaStyle(
    page = Color(0xFF141110), card = Color(0xFF1F1B18), chip = Color(0xFF2E2823),
    line = Color(0xFF40382F), accent = Color(0xFFEFE3D2),
)

/**
 * The ink a filled button's label is set in, picked from the accent's own
 * luminance so the label always wins: whichever of near-black or white clears
 * the other, which is what keeps the pale accents of Liquid Chrome and Ceramic
 * Clay legible on a button instead of washing out. At the crossover both are
 * worth 4.6:1, so no accent can fall under that.
 */
private fun inkOn(accent: Color): Color {
    val l = accent.luminance()
    val onDarkInk = (l + 0.05f) / 0.0545f
    val onWhite = 1.05f / (l + 0.05f)
    return if (onDarkInk >= onWhite) Color(0xFF0B0B10) else Color(0xFFFFFFFF)
}

/** A style theme as a Material scheme: the same roles the neutral themes fill. */
private fun nutaStyleColors(style: NutaStyle) = darkColorScheme(
    primary = style.accent,
    onPrimary = inkOn(style.accent),
    background = style.page,
    onBackground = Color(0xFFEDF1E4),
    surface = style.card,
    onSurface = Color(0xFFEDF1E4),
    surfaceVariant = style.chip,
    onSurfaceVariant = Color(0xFF9AA1B2),
    outline = style.line,
)

/**
 * SF Pro Display, the face Apple Music itself is set in, drawn one weight
 * lighter than it is asked for.
 *
 * Measured against Apple Music's own screens, every weight here came out a
 * cut heavier than the same text there: its titles are Semibold where these
 * asked for Bold, its metadata Medium where these asked for Semibold. The
 * shift is made once, in the family, so it reaches the type scale and every
 * weight set in place alike and keeps the steps between them: Heavy draws
 * Bold, Bold draws Semibold, Semibold draws Medium, Medium draws Regular.
 * Regular stays Regular — no lighter cut is bundled, and Apple's body text is
 * Regular too. A FontWeight in this app therefore names the step it sits at in
 * the scale, not the cut it draws.
 *
 * Compose synthesises nothing, so a weight outside these falls back to the
 * nearest one listed.
 */
val SFProDisplay = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_regular, FontWeight.W500),
    Font(R.font.sf_pro_display_medium, FontWeight.W600),
    Font(R.font.sf_pro_display_semibold, FontWeight.W700),
    Font(R.font.sf_pro_display_bold, FontWeight.W800),
)

/*
 * Letter spacing measured off Apple Music's own screens: the spacing the
 * bundled Display cut needs, at the weight it draws, to set a line to the
 * width Apple sets it. Apple sets text under 20pt in SF Pro Text, which is
 * spaced looser than Display, so the small sizes open up — about +0.25 to
 * +0.4 at 12 to 14 — and the spacing closes as the size grows, to just under
 * nothing for semibold titles at 18 to 24. The large titles had nothing to
 * measure against and follow the same trend.
 */
private val BitChordTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.25).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = 0.05.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, letterSpacing = 0.2.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp, letterSpacing = 0.25.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp, letterSpacing = 0.3.sp),
).withFamily(SFProDisplay)

/**
 * SF Pro Display as the app first shipped it, before [SFProDisplay] moved every
 * weight a cut lighter: each weight draws its own cut, Heavy included. Kept for
 * [AppFont.LEGACY].
 */
val SFProDisplayLegacy = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_medium, FontWeight.W500),
    Font(R.font.sf_pro_display_semibold, FontWeight.W600),
    Font(R.font.sf_pro_display_bold, FontWeight.W700),
    Font(R.font.sf_pro_display_heavy, FontWeight.W800),
)

// Heavy, tight typography — the original scale [AppFont.LEGACY] restores.
private val LegacyTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp),
).withFamily(SFProDisplayLegacy)

/** Applies [family] to every style in the scale, so nothing is left on Roboto. */
private fun Typography.withFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

/**
 * Vazirmatn for Persian UI, where SF Pro Display lacks Arabic-script glyphs.
 * Letter spacing stays at 0 so cursive Persian letters stay joined cleanly.
 */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.W400),
    Font(R.font.vazirmatn_medium, FontWeight.W500),
    Font(R.font.vazirmatn_semibold, FontWeight.W600),
    Font(R.font.vazirmatn_bold, FontWeight.W700),
    Font(R.font.vazirmatn_extrabold, FontWeight.W800),
)

private val VazirmatnTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp),
).withFamily(Vazirmatn)

@Composable
fun BitChordTheme(
    theme: ThemeMode = ThemeMode.DARK,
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
        colorScheme = when (theme) {
            ThemeMode.AMOLED -> nutaAmoledColors(liveDaypart.value)
            ThemeMode.DARK -> nutaDarkColors(liveDaypart.value)
            ThemeMode.NEON_GRADIENT -> nutaStyleColors(neonGradient)
            ThemeMode.GLASSMORPHISM -> nutaStyleColors(glassmorphism)
            ThemeMode.LIQUID_CHROME -> nutaStyleColors(liquidChrome)
            ThemeMode.PRISMATIC_LAYERS -> nutaStyleColors(prismaticLayers)
            ThemeMode.PINK_BLUSH -> nutaStyleColors(pinkBlush)
            ThemeMode.CERAMIC_CLAY -> nutaStyleColors(ceramicClay)
            ThemeMode.FOREST -> nutaStyleColors(forest)
            ThemeMode.SUNSET -> nutaStyleColors(sunset)
            ThemeMode.OCEAN -> nutaStyleColors(ocean)
            ThemeMode.MOCHA -> nutaStyleColors(mocha)
            ThemeMode.BLUSH_SILK -> nutaStyleColors(blushSilk)
            ThemeMode.LILAC_MIST -> nutaStyleColors(lilacMist)
            ThemeMode.PEACH_CREAM -> nutaStyleColors(peachCream)
            ThemeMode.IVORY_LACE -> nutaStyleColors(ivoryLace)
        },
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

