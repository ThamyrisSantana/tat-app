package br.vendas.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.R

/**
 * TAT brand colors: cream canvas, warm white cards, forest green ("Verde Mata")
 * as the main color, with corn yellow and burnt tomato as accents. Text is a
 * warm dark brown. Status tones pair a tinted background with a strong text.
 */
@Immutable
data class AppColors(
    val canvas: Color,
    val card: Color,
    val cardBorder: Color,
    /** Borders of text fields and outlined buttons: a step stronger than cards. */
    val fieldBorder: Color,
    /** Lines between rows inside a card. */
    val divider: Color,
    /** Recessed areas inside a card (segmented control, summaries). */
    val sunken: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val track: Color,
    /** The brand green: hero cards, main buttons, selected states. */
    val inverseCard: Color,
    val onInverseCard: Color,
    /** Secondary text on the green. */
    val onInverseMuted: Color,
    val brandDark: Color,
    val gold: Color,
    val tomato: Color,
    val dangerSolid: Color,
    val onDangerSolid: Color,
    val dangerBg: Color,
    val dangerText: Color,
    val warningBg: Color,
    val warningText: Color,
    val successBg: Color,
    val successText: Color,
    val infoBg: Color,
    val infoText: Color,
    val neutralBg: Color,
    val neutralText: Color,
    /** Avatar tone: soft terracotta. */
    val peachBg: Color,
    val peachText: Color,
    val snackbar: Color,
    val onSnackbar: Color,
    val snackbarAction: Color,
)

private val TatColors = AppColors(
    canvas = Color(0xFFF6F0E6),
    card = Color(0xFFFFFDF9),
    cardBorder = Color(0xFFE8DFD1),
    fieldBorder = Color(0xFFD8CCBA),
    divider = Color(0xFFEFE7DA),
    sunken = Color(0xFFF1E8D9),
    ink = Color(0xFF3B2C26),
    muted = Color(0xFF6B5A52),
    faint = Color(0xFF8C7B71),
    track = Color(0xFFE8DFD1),
    inverseCard = Color(0xFF294E43),
    onInverseCard = Color(0xFFFFFFFF),
    onInverseMuted = Color(0xFFD6E6DE),
    brandDark = Color(0xFF1E3B32),
    gold = Color(0xFFE3B44F),
    tomato = Color(0xFFD75B3E),
    dangerSolid = Color(0xFFB4472E),
    onDangerSolid = Color(0xFFFFFFFF),
    dangerBg = Color(0xFFF8DDD3),
    // Darker than the solid so it passes 4.5:1 on cards and on dangerBg.
    dangerText = Color(0xFFA3402A),
    warningBg = Color(0xFFF7E6BE),
    warningText = Color(0xFF4A3500),
    successBg = Color(0xFFCFE3D9),
    successText = Color(0xFF294E43),
    infoBg = Color(0xFFDCEAE3),
    infoText = Color(0xFF1E3B32),
    neutralBg = Color(0xFFF1E8D9),
    neutralText = Color(0xFF6B5A52),
    peachBg = Color(0xFFF8DDD3),
    peachText = Color(0xFF5A1E10),
    snackbar = Color(0xFF362A25),
    onSnackbar = Color(0xFFF4EBDD),
    snackbarAction = Color(0xFFA9CFC0),
)

val LocalAppColors = staticCompositionLocalOf { TatColors }

private fun manrope(weight: Int) =
    Font(R.font.manrope, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Body, numbers and controls. */
val Manrope = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

/** Titles: a soft serif with personality. Optical size set for headline sizes. */
val Fraunces = FontFamily(
    Font(
        R.font.fraunces,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400), FontVariation.Setting("opsz", 36f)),
    ),
)

/** The handwritten touch ("Feito com carinho..."). */
val Caveat = FontFamily(
    Font(R.font.caveat, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

/** Brand text styles beyond Material's scale. */
@Immutable
data class AppTypography(
    /** Screen titles, in green. */
    val screenTitle: TextStyle,
    /** Titles of screens opened from another (under the back arrow). */
    val pageTitle: TextStyle,
    /** Card and section titles. */
    val sectionTitle: TextStyle,
    /** Big amount on the green hero cards. */
    val heroAmount: TextStyle,
    /** Small upper-case labels over values. */
    val overline: TextStyle,
    val handwritten: TextStyle,
)

private val TatTypography = AppTypography(
    screenTitle = TextStyle(fontFamily = Fraunces, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    pageTitle = TextStyle(fontFamily = Fraunces, fontSize = 28.sp, lineHeight = 34.sp),
    sectionTitle = TextStyle(fontFamily = Fraunces, fontSize = 20.sp, lineHeight = 26.sp),
    heroAmount = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum",
    ),
    overline = TextStyle(
        fontFamily = Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp,
    ),
    handwritten = TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 24.sp),
)

val LocalAppTypography = staticCompositionLocalOf { TatTypography }

/** Shortcuts: `AppTheme.colors.ink`, `AppTheme.type.screenTitle`. */
object AppTheme {
    val colors: AppColors
        @Composable get() = LocalAppColors.current

    val type: AppTypography
        @Composable get() = LocalAppTypography.current
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Numbers line up in columns (tabular figures), as in the design. */
private fun style(weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
    fontFeatureSettings = "tnum",
)

private val AppTypographyScale = Typography(
    displayLarge = style(FontWeight.ExtraBold, 48, 56, -1.4),
    displayMedium = style(FontWeight.ExtraBold, 42, 50, -1.2),
    displaySmall = style(FontWeight.ExtraBold, 38, 46, -1.1),
    headlineLarge = TextStyle(fontFamily = Fraunces, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = Fraunces, fontSize = 28.sp, lineHeight = 34.sp),
    headlineSmall = style(FontWeight.ExtraBold, 26, 32, -0.6),
    titleLarge = style(FontWeight.Bold, 20, 26),
    titleMedium = style(FontWeight.Bold, 17, 24),
    titleSmall = style(FontWeight.Bold, 15, 20),
    bodyLarge = style(FontWeight.Medium, 16, 24),
    bodyMedium = style(FontWeight.Medium, 14, 20),
    bodySmall = style(FontWeight.Medium, 13, 18),
    labelLarge = style(FontWeight.Bold, 15, 20),
    labelMedium = style(FontWeight.Bold, 12, 16),
    labelSmall = style(FontWeight.Bold, 11, 14),
)

/** Always the light cream look of the brand, whatever the phone's dark mode. */
@Composable
fun VendasTheme(content: @Composable () -> Unit) {
    val app = TatColors
    val scheme = lightColorScheme(
        primary = app.inverseCard,
        onPrimary = app.onInverseCard,
        primaryContainer = app.infoBg,
        onPrimaryContainer = app.brandDark,
        secondary = app.inverseCard,
        secondaryContainer = app.infoBg,
        onSecondaryContainer = app.brandDark,
        tertiary = app.tomato,
        tertiaryContainer = app.warningBg,
        onTertiaryContainer = app.warningText,
        background = app.canvas,
        onBackground = app.ink,
        surface = app.card,
        onSurface = app.ink,
        surfaceVariant = app.sunken,
        onSurfaceVariant = app.muted,
        surfaceContainerLowest = app.card,
        surfaceContainerLow = app.card,
        surfaceContainer = app.card,
        surfaceContainerHigh = app.canvas,
        surfaceContainerHighest = app.sunken,
        outline = app.fieldBorder,
        outlineVariant = app.cardBorder,
        error = app.dangerSolid,
        onError = app.onDangerSolid,
        errorContainer = app.dangerBg,
        onErrorContainer = app.peachText,
        inverseSurface = app.snackbar,
        inverseOnSurface = app.onSnackbar,
        inversePrimary = app.snackbarAction,
        scrim = Color(0x993B2C26),
    )
    CompositionLocalProvider(LocalAppColors provides app, LocalAppTypography provides TatTypography) {
        MaterialTheme(colorScheme = scheme, shapes = AppShapes, typography = AppTypographyScale, content = content)
    }
}
