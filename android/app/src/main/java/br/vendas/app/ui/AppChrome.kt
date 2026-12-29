package br.vendas.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import br.vendas.app.core.ui.R
import br.vendas.app.data.PendingWriteInfo
import br.vendas.app.data.SyncStatus
import br.vendas.app.domain.PlanNotice
import br.vendas.app.domain.SHOP_ZONE
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.navigation.CustomersRoute
import br.vendas.app.ui.navigation.DashboardRoute
import br.vendas.app.ui.navigation.ProductsRoute
import br.vendas.app.ui.navigation.ReportsRoute
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import br.vendas.app.updates.AppUpdates
import br.vendas.app.updates.UpdateBanner
import br.vendas.app.updates.UpdateState
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.reflect.KClass

internal data class TopLevel(val route: Any, val routeClass: KClass<*>, @StringRes val label: Int, val icon: ImageVector)

internal val TOP_LEVEL = listOf(
    TopLevel(DashboardRoute, DashboardRoute::class, R.string.nav_home, AppIcons.Home),
    TopLevel(CustomersRoute(), CustomersRoute::class, R.string.nav_customers, AppIcons.Customers),
    TopLevel(ReportsRoute, ReportsRoute::class, R.string.nav_reports, AppIcons.BarChart),
    TopLevel(ProductsRoute, ProductsRoute::class, R.string.nav_products, AppIcons.Tag),
)

/**
 * Floating deep-navy pill with one icon per section and the violet "Nova venda" button in the
 * middle. The icons have no labels on screen; TalkBack reads each section's name.
 */
@Composable
internal fun NavBar(destination: NavDestination?, onSelect: (TopLevel) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val addLabel = stringResource(R.string.add_sale)
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp)
            .fillMaxWidth()
            .height(60.dp)
            .shadow(16.dp, PillShape, ambientColor = colors.navBar, spotColor = colors.navBar)
            .clip(PillShape)
            .background(colors.navBar)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TOP_LEVEL.forEachIndexed { index, item ->
            if (index == TOP_LEVEL.size / 2) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.inverseCard)
                        .clickable(role = Role.Button, onClickLabel = addLabel, onClick = onAdd)
                        .clearAndSetSemantics {
                            contentDescription = addLabel
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Plus, contentDescription = null, tint = colors.onInverseCard, modifier = Modifier.size(22.dp))
                }
            }
            val selected = destination.isOn(item.routeClass)
            val label = stringResource(item.label)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.onInverseCard.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(item) }
                    .clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Tab
                        this.selected = selected
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(item.icon, contentDescription = null, tint = if (selected) colors.onInverseCard else colors.navInactive, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
internal fun StatusBanners(
    isDemo: Boolean,
    syncStatus: SyncStatus,
    pendingWrites: List<PendingWriteInfo> = emptyList(),
    onOpenRefused: () -> Unit = {},
    updates: AppUpdates? = null,
    planNotice: PlanNotice? = null,
    onOpenPro: () -> Unit = {},
) {
    val colors = AppTheme.colors
    val connection = when {
        isDemo -> stringResource(R.string.banner_demo)
        syncStatus.offline ->
            syncStatus.lastSyncedAt
                ?.atZone(SHOP_ZONE)
                ?.let {
                    stringResource(
                        R.string.banner_offline_since,
                        it.toLocalDate().formatShort(),
                        it.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
                    )
                }
                ?: stringResource(R.string.banner_offline)
        else -> null
    }
    val refused = pendingWrites.any { it.refusal != null }
    val waiting = pendingWrites.count { it.refusal == null }
    val update = updates?.takeIf { it.state != UpdateState.Hidden }
    val nothingPending = !refused && waiting == 0
    if (listOfNotNull(connection, update, planNotice).isEmpty() && nothingPending) return
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        if (connection != null) {
            val (background, foreground) = if (isDemo) colors.warningBg to colors.warningText else colors.dangerSolid to colors.onDangerSolid
            BannerLine(connection, background, foreground)
        }
        if (refused) {
            BannerLine(
                stringResource(R.string.banner_refused),
                colors.dangerSolid,
                colors.onDangerSolid,
                Modifier.clickable(role = Role.Button, onClick = onOpenRefused),
                // A full touch target (48dp), since this line is a button.
                verticalPadding = 16.dp,
            )
        } else if (waiting > 0) {
            BannerLine(pluralStringResource(R.plurals.banner_pending, waiting, waiting), colors.warningBg, colors.warningText)
        }
        if (planNotice != null) PlanBanner(planNotice, onOpenPro)
        if (update != null) UpdateBanner(update)
    }
}

/** The trial is ending or the card was refused; the whole line opens TAT Pro. */
@Composable
private fun PlanBanner(notice: PlanNotice, onClick: () -> Unit) {
    val text = when (notice) {
        is PlanNotice.TrialEnding -> stringResource(R.string.banner_trial_ending, notice.lastDay.formatShort())
        PlanNotice.PaymentProblem -> stringResource(R.string.banner_payment_problem)
    }
    val colors = AppTheme.colors
    BannerLine(text, colors.warningBg, colors.warningText, Modifier.clickable(role = Role.Button, onClick = onClick), verticalPadding = 16.dp)
}

@Composable
private fun BannerLine(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 6.dp,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = foreground,
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .padding(horizontal = 20.dp, vertical = verticalPadding),
    )
}

@Preview(name = "Aviso: modo demonstração", showBackground = true)
@Composable
private fun DemoBannerPreview() {
    VendasTheme { StatusBanners(isDemo = true, syncStatus = SyncStatus()) }
}

@Preview(name = "Aviso: sem internet", showBackground = true)
@Composable
private fun OfflineBannerPreview() {
    VendasTheme { StatusBanners(isDemo = false, syncStatus = SyncStatus(offline = true, lastSyncedAt = Instant.parse("2026-12-06T13:30:00Z"))) }
}

@Preview(name = "Aviso: registros aguardando envio", showBackground = true)
@Composable
private fun PendingBannerPreview() {
    val waiting = PendingWriteInfo("1", isPayment = true, customerName = "Ana Lima", amount = null, refusal = null)
    VendasTheme {
        StatusBanners(isDemo = false, syncStatus = SyncStatus(offline = true, lastSyncedAt = null), pendingWrites = listOf(waiting, waiting.copy(id = "2")))
    }
}

@Preview(name = "Aviso: atualização disponível", showBackground = true)
@Composable
private fun UpdateBannerPreview() {
    VendasTheme { StatusBanners(isDemo = false, syncStatus = SyncStatus(), updates = AppUpdates(UpdateState.Available, {}, {}, {})) }
}

@Preview(name = "Barra de navegação", showBackground = true)
@Composable
private fun NavBarPreview() {
    VendasTheme { NavBar(destination = null, onSelect = {}, onAdd = {}) }
}
