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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R

/**
 * TAT brand colors: violet as the main color, orange as the accent, a deep
 * navy for text and dark buttons, on a neutral light-gray canvas (no lilac tint) with white cards.
 * Status tones pair a tinted background with a strong text.
 */
@Immutable
data class AppColors(
    val canvas: Color,
    val card: Color,
    /** Card outlines; the same as the card, since cards stand out on the canvas by color alone. */
    val cardBorder: Color,
    /** Borders of text fields and outlined chips. */
    val fieldBorder: Color,
    /** Lines between rows inside a card. */
    val divider: Color,
    /** Recessed areas (segmented control track, small boxes inside cards). */
    val sunken: Color,
    val ink: Color,
    /** Strong secondary text. */
    val inkSoft: Color,
    val muted: Color,
    val faint: Color,
    val track: Color,
    /** The brand violet: hero cards, main buttons, selected states. */
    val inverseCard: Color,
    val onInverseCard: Color,
    /** Secondary text on the violet. */
    val onInverseMuted: Color,
    /** Empty or upcoming segments of progress bars on the violet. */
    val onInverseTrack: Color,
    /** Deep navy for summary cards (the "Resumo do dia" look); text on it uses onInverseCard. */
    val darkCard: Color,
    /** Secondary text on the navy card: soft lavender. */
    val onDarkCardMuted: Color,
    val brandDark: Color,
    /** Orange accent. */
    val gold: Color,
    val tomato: Color,
    /** Soft orange-pink for highlights on violet. */
    val peachLight: Color,
    val dangerSolid: Color,
    val onDangerSolid: Color,
    val dangerBg: Color,
    val dangerText: Color,
    val warningBg: Color,
    val warningText: Color,
    val successBg: Color,
    val successText: Color,
    val successSolid: Color,
    val infoBg: Color,
    val infoText: Color,
    val neutralBg: Color,
    val neutralText: Color,
    val peachBg: Color,
    val peachText: Color,
    val snackbar: Color,
    val onSnackbar: Color,
    val snackbarAction: Color,
    /** Navigation bar: deep navy pill; unselected items in lavender. */
    val navBar: Color,
    val navInactive: Color,
)

private val TatColors = AppColors(
    canvas = Color(0xFFF5F5F5),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFFFFFFF),
    fieldBorder = Color(0xFFE5E5E5),
    divider = Color(0xFFEEEEEE),
    sunken = Color(0xFFF5F5F5),
    ink = Color(0xFF15112B),
    inkSoft = Color(0xFF4A4560),
    muted = Color(0xFF6B6680),
    faint = Color(0xFF8E89A3),
    track = Color(0xFFE5E5E5),
    inverseCard = Color(0xFF6A3CF5),
    onInverseCard = Color(0xFFFFFFFF),
    onInverseMuted = Color(0xFFEBE6FF),
    onInverseTrack = Color(0x59FFFFFF),
    darkCard = Color(0xFF15112B),
    onDarkCardMuted = Color(0xFFC9C3E3),
    brandDark = Color(0xFF4F2BD9),
    gold = Color(0xFFFF7A2F),
    tomato = Color(0xFFFF7A2F),
    peachLight = Color(0xFFFFD3B8),
    dangerSolid = Color(0xFFB42318),
    onDangerSolid = Color(0xFFFFFFFF),
    dangerBg = Color(0xFFFDECEA),
    dangerText = Color(0xFFB42318),
    warningBg = Color(0xFFFFF0E5),
    warningText = Color(0xFF9A3F07),
    successBg = Color(0xFFE3F7EF),
    successText = Color(0xFF0B7A55),
    successSolid = Color(0xFF12B886),
    infoBg = Color(0xFFECE8FF),
    infoText = Color(0xFF4F2BD9),
    neutralBg = Color(0xFFF0F0F0),
    neutralText = Color(0xFF4A4560),
    peachBg = Color(0xFFFDECEA),
    peachText = Color(0xFFB42318),
    snackbar = Color(0xFF15112B),
    onSnackbar = Color(0xFFFFFFFF),
    snackbarAction = Color(0xFFC9B8FF),
    navBar = Color(0xFF15112B),
    navInactive = Color(0xFFC9C3E3),
)

val LocalAppColors = staticCompositionLocalOf { TatColors }

private fun variable(resource: Int, weight: Int) =
    Font(resource, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Body text, labels and controls. */
val Inter = FontFamily(variable(R.font.inter, 400), variable(R.font.inter, 500), variable(R.font.inter, 600), variable(R.font.inter, 700))

/** Titles and amounts. */
val Sora = FontFamily(variable(R.font.sora, 600), variable(R.font.sora, 700))

/** Brand text styles beyond Material's scale. */
@Immutable
data class AppTypography(
    /** Main screen titles ("Clientes"). */
    val screenTitle: TextStyle,
    /** Centered title of pages opened from another, between the round buttons. */
    val pageTitle: TextStyle,
    /** Section titles ("Parcelas atrasadas"). */
    val sectionTitle: TextStyle,
    /** Big amount on the violet hero card. */
    val heroAmount: TextStyle,
    /** Amounts in lists and cards. */
    val amount: TextStyle,
    /** Small label over a value ("Total devido"). */
    val overline: TextStyle,
    /** An error or notice under a field or form ("Informe o nome"). */
    val message: TextStyle,
    /** A period being looked at ("dezembro de 2026"), and a rank number in a list. */
    val periodTitle: TextStyle,
    /** A chart legend or bar label ("Parcelado · 70%", "dez"). */
    val legend: TextStyle,
    /** The amount beside a legend or bar. */
    val legendAmount: TextStyle,
    /** An amount that leads a list row ("R$ 420,00" for a top customer). */
    val amountStrong: TextStyle,
)

private val TatTypography = AppTypography(
    screenTitle = TextStyle(fontFamily = Sora, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.02).em),
    pageTitle = TextStyle(fontFamily = Sora, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    sectionTitle = TextStyle(fontFamily = Sora, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    heroAmount = TextStyle(
        fontFamily = Sora,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    ),
    amount = TextStyle(fontFamily = Sora, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
    overline = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    message = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    periodTitle = TextStyle(fontFamily = Sora, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    legend = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum"),
    legendAmount = TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum"),
    amountStrong = TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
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
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Numbers line up in columns (tabular figures). */
private fun style(family: FontFamily, weight: FontWeight, size: Number, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.toFloat().sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
    fontFeatureSettings = "tnum",
)

private val AppTypographyScale = Typography(
    displayLarge = style(Sora, FontWeight.SemiBold, 40, 46, -0.8),
    displayMedium = style(Sora, FontWeight.SemiBold, 36, 42, -0.6),
    displaySmall = style(Sora, FontWeight.SemiBold, 32, 38, -0.6),
    headlineLarge = style(Sora, FontWeight.SemiBold, 26, 32, -0.4),
    headlineMedium = style(Sora, FontWeight.SemiBold, 22, 28, -0.3),
    headlineSmall = style(Sora, FontWeight.SemiBold, 20, 26, -0.2),
    titleLarge = style(Sora, FontWeight.SemiBold, 17, 22),
    titleMedium = style(Inter, FontWeight.SemiBold, 15, 22),
    titleSmall = style(Inter, FontWeight.SemiBold, 14, 20),
    bodyLarge = style(Inter, FontWeight.Normal, 15, 22),
    bodyMedium = style(Inter, FontWeight.Normal, 13, 18),
    bodySmall = style(Inter, FontWeight.Normal, 12, 16),
    labelLarge = style(Inter, FontWeight.SemiBold, 14, 20),
    labelMedium = style(Inter, FontWeight.SemiBold, 11, 14),
    labelSmall = style(Inter, FontWeight.Medium, 10.5, 14),
)

/** Always the light look of the brand, whatever the phone's dark mode. */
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
        tertiary = app.gold,
        tertiaryContainer = app.warningBg,
        onTertiaryContainer = app.warningText,
        background = app.canvas,
        onBackground = app.ink,
        surface = app.card,
        onSurface = app.ink,
        surfaceVariant = app.neutralBg,
        onSurfaceVariant = app.muted,
        surfaceContainerLowest = app.card,
        surfaceContainerLow = app.card,
        surfaceContainer = app.card,
        surfaceContainerHigh = app.card,
        surfaceContainerHighest = app.neutralBg,
        outline = app.fieldBorder,
        outlineVariant = app.divider,
        error = app.dangerSolid,
        onError = app.onDangerSolid,
        errorContainer = app.dangerBg,
        onErrorContainer = app.dangerText,
        inverseSurface = app.snackbar,
        inverseOnSurface = app.onSnackbar,
        inversePrimary = app.snackbarAction,
        scrim = Color(0x9915112B),
    )
    CompositionLocalProvider(LocalAppColors provides app, LocalAppTypography provides TatTypography) {
        MaterialTheme(colorScheme = scheme, shapes = AppShapes, typography = AppTypographyScale, content = content)
    }
}
