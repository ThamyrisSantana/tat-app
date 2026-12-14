package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.theme.AppColors
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.AppTypography

// The tokens every component is built from (AppTheme.colors.*, AppTheme.type.*, AppIcons).
// The Storybook equivalent is a "Design tokens" page.

private fun AppColors.swatches(): List<Pair<String, Color>> = listOf(
    "canvas" to canvas,
    "card" to card,
    "ink" to ink,
    "inkSoft" to inkSoft,
    "muted" to muted,
    "faint" to faint,
    "track" to track,
    "inverseCard" to inverseCard,
    "darkCard" to darkCard,
    "onDarkCardMuted" to onDarkCardMuted,
    "brandDark" to brandDark,
    "gold" to gold,
    "peachLight" to peachLight,
    "dangerSolid" to dangerSolid,
    "dangerBg" to dangerBg,
    "warningBg" to warningBg,
    "warningText" to warningText,
    "successSolid" to successSolid,
    "successBg" to successBg,
    "successText" to successText,
    "infoBg" to infoBg,
    "neutralBg" to neutralBg,
)

private fun AppTypography.styles(): List<Pair<String, TextStyle>> = listOf(
    "screenTitle" to screenTitle,
    "pageTitle" to pageTitle,
    "sectionTitle" to sectionTitle,
    "heroAmount" to heroAmount,
    "periodTitle" to periodTitle,
    "amount" to amount,
    "amountStrong" to amountStrong,
    "overline" to overline,
    "message" to message,
    "legend" to legend,
    "legendAmount" to legendAmount,
)

private val icons = listOf(
    "Home" to AppIcons.Home,
    "Customers" to AppIcons.Customers,
    "Person" to AppIcons.Person,
    "Calendar" to AppIcons.Calendar,
    "CalendarCheck" to AppIcons.CalendarCheck,
    "BarChart" to AppIcons.BarChart,
    "Tag" to AppIcons.Tag,
    "Settings" to AppIcons.Settings,
    "Bell" to AppIcons.Bell,
    "Back" to AppIcons.Back,
    "ChevronRight" to AppIcons.ChevronRight,
    "ChevronLeft" to AppIcons.ChevronLeft,
    "ChevronDown" to AppIcons.ChevronDown,
    "ChevronUp" to AppIcons.ChevronUp,
    "Plus" to AppIcons.Plus,
    "Close" to AppIcons.Close,
    "Check" to AppIcons.Check,
    "Search" to AppIcons.Search,
    "Chat" to AppIcons.Chat,
    "Edit" to AppIcons.Edit,
    "Trash" to AppIcons.Trash,
    "Share" to AppIcons.Share,
    "Download" to AppIcons.Download,
    "Warning" to AppIcons.Warning,
    "WifiOff" to AppIcons.WifiOff,
    "Info" to AppIcons.Info,
    "SignOut" to AppIcons.SignOut,
    "Mail" to AppIcons.Mail,
    "Lock" to AppIcons.Lock,
    "Eye" to AppIcons.Eye,
    "EyeOff" to AppIcons.EyeOff,
    "Receipt" to AppIcons.Receipt,
    "Cash" to AppIcons.Cash,
    "Wallet" to AppIcons.Wallet,
)

@Composable
private fun ColorTokens() = Specimen {
    StateLabel("AppTheme.colors")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTheme.colors.swatches().forEach { (name, color) ->
            Column(Modifier.width(100.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier.size(100.dp, 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(color)
                        .border(1.dp, AppTheme.colors.fieldBorder, RoundedCornerShape(12.dp)),
                )
                Text(name, style = MaterialTheme.typography.labelMedium, color = AppTheme.colors.ink)
            }
        }
    }
}

@Composable
private fun TypeScale(fontScale: Float) = Specimen(fontScale) {
    StateLabel("AppTheme.type")
    AppTheme.type.styles().forEach { (name, style) ->
        Text("$name · R$ 1.234,56", style = style, color = AppTheme.colors.ink)
    }
    StateLabel("MaterialTheme.typography (mais usados)")
    Text("titleLarge · Apagar esta venda?", style = MaterialTheme.typography.titleLarge, color = AppTheme.colors.ink)
    Text("titleSmall · Ana Souza", style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
    Text("bodyMedium · Texto de apoio de um cartão.", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.ink)
    Text("bodySmall · 2 parcelas em aberto", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted)
    Text("labelLarge · Registrar pagamento", style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.ink)
}

@Composable
private fun IconSet() = Specimen {
    StateLabel("AppIcons")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        icons.forEach { (name, icon) ->
            Row(Modifier.width(100.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = AppTheme.colors.ink, modifier = Modifier.size(22.dp))
                Text(name, style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.muted, maxLines = 1)
            }
        }
    }
}

@Preview(name = "Cores", group = CatalogGroup.FOUNDATIONS, widthDp = PREVIEW_WIDTH)
@Composable
fun ColorsPreview() = ColorTokens()

@Preview(name = "Tipografia", group = CatalogGroup.FOUNDATIONS, widthDp = PREVIEW_WIDTH)
@Composable
fun TypographyPreview() = TypeScale(fontScale = 1f)

@Preview(name = "Tipografia · fonte 200%", group = CatalogGroup.FOUNDATIONS, widthDp = PREVIEW_WIDTH)
@Composable
fun TypographyLargeFontPreview() = TypeScale(fontScale = LARGE_FONT)

@Preview(name = "Ícones", group = CatalogGroup.FOUNDATIONS, widthDp = PREVIEW_WIDTH)
@Composable
fun IconsPreview() = IconSet()
