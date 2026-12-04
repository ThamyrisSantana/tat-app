package br.vendas.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import br.vendas.app.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopStatus
import br.vendas.app.data.SyncStatus
import br.vendas.app.di.AppConfig
import br.vendas.app.domain.SHOP_ZONE
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.LoadingBox
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.customers.CustomerDetailScreen
import br.vendas.app.ui.customers.CustomerFormScreen
import br.vendas.app.ui.customers.CustomerListScreen
import br.vendas.app.ui.dashboard.DashboardScreen
import br.vendas.app.ui.design.AddButton
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.login.LoginScreen
import br.vendas.app.ui.navigation.CustomerFormRoute
import br.vendas.app.ui.navigation.CustomerRoute
import br.vendas.app.ui.navigation.CustomersRoute
import br.vendas.app.ui.navigation.DashboardRoute
import br.vendas.app.ui.navigation.NewPurchaseRoute
import br.vendas.app.ui.navigation.ProductsRoute
import br.vendas.app.ui.navigation.PurchaseRoute
import br.vendas.app.ui.navigation.ReceiptRoute
import br.vendas.app.ui.navigation.ReceivablesRoute
import br.vendas.app.ui.navigation.ReportsRoute
import br.vendas.app.ui.navigation.SettingsRoute
import br.vendas.app.ui.products.ProductListScreen
import br.vendas.app.ui.products.ProductListViewModel
import br.vendas.app.ui.purchases.NewPurchaseScreen
import br.vendas.app.ui.purchases.PurchaseDetailScreen
import br.vendas.app.ui.receipt.ReceiptScreen
import br.vendas.app.ui.receivables.ReceivablesScreen
import br.vendas.app.ui.reports.ReportsScreen
import br.vendas.app.ui.settings.SettingsScreen
import br.vendas.app.ui.settings.ShopSetupScreen
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import kotlin.reflect.KClass

@HiltViewModel
class RootViewModel @Inject constructor(
    private val auth: AuthGateway,
    private val repository: SalesRepository,
    private val userMessages: UserMessages,
    private val settings: SettingsRepository,
    config: AppConfig,
) : ViewModel() {
    val isDemo = config.isDemo
    val authState = auth.state
    val shopStatus = settings.status
    val syncStatus = repository.syncStatus
    val messages = userMessages.messages

    init {
        // Each time someone signs in, bring her shop from the server.
        viewModelScope.launch {
            auth.state.collect { if (it == AuthState.SIGNED_IN) settings.refresh() }
        }
    }

    /** Runs the undo here, so it finishes even if the snackbar or the screen that sent it goes away. */
    fun undo(message: UserMessage) {
        val undo = message.undo ?: return
        viewModelScope.launch {
            val result = try {
                undo()
                message.undoneText
            } catch (e: Exception) {
                AppText.get(R.string.undo_failed, friendlyError(e))
            }
            result?.let { userMessages.show(UserMessage(it)) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            auth.signOut()
            // The saved copy belongs to the signed-in shop: do not leave it on the phone.
            repository.clearLocalData()
            settings.clear()
        }
    }

    /** Runs here, not in the settings screen, which goes away as soon as the account is gone. */
    fun deleteAccount(onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                auth.deleteAccount()
            } catch (e: Exception) {
                onError(friendlyError(e))
                return@launch
            }
            repository.clearLocalData()
            settings.clear()
        }
    }
}

private data class TopLevel(val route: Any, val routeClass: KClass<*>, @StringRes val label: Int, val icon: ImageVector)

private val TOP_LEVEL = listOf(
    TopLevel(DashboardRoute, DashboardRoute::class, R.string.nav_home, AppIcons.Home),
    TopLevel(CustomersRoute(), CustomersRoute::class, R.string.nav_customers, AppIcons.Customers),
    TopLevel(ReportsRoute, ReportsRoute::class, R.string.nav_reports, AppIcons.BarChart),
    TopLevel(ProductsRoute, ProductsRoute::class, R.string.nav_products, AppIcons.Tag),
)

@Composable
fun VendasApp(viewModel: RootViewModel = hiltViewModel()) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    when (authState) {
        AuthState.LOADING -> LoadingBox()
        AuthState.SIGNED_OUT -> LoginScreen()
        AuthState.SIGNED_IN -> {
            val shopStatus by viewModel.shopStatus.collectAsStateWithLifecycle()
            when (shopStatus) {
                ShopStatus.LOADING -> LoadingBox()
                // A new account names its shop before anything else.
                ShopStatus.MISSING -> ShopSetupScreen(onSignOut = viewModel::signOut)
                ShopStatus.READY -> MainNavigation(viewModel)
            }
        }
    }
}

@Composable
private fun MainNavigation(root: RootViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val syncStatus by root.syncStatus.collectAsStateWithLifecycle()
    val signOut: (() -> Unit)? = if (root.isDemo) null else root::signOut
    val snackbarHostState = remember { SnackbarHostState() }

    val undoLabel = stringResource(R.string.action_undo)
    LaunchedEffect(Unit) {
        // A new message replaces the one on screen.
        root.messages.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = if (message.undo != null) undoLabel else null,
                duration = if (message.undo != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) root.undo(message)
        }
    }

    Scaffold(
        containerColor = AppTheme.colors.canvas,
        topBar = { StatusBanners(isDemo = root.isDemo, syncStatus = syncStatus) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            NavHost(
                navController = navController,
                startDestination = DashboardRoute,
                modifier = Modifier.fillMaxSize(),
                // No animation between screens: the new one simply replaces the old one.
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                screen<DashboardRoute> {
                    DashboardScreen(
                        onOpenCustomer = { navController.navigate(CustomerRoute(it)) },
                        onOpenOverdueCustomers = { navController.navigate(CustomersRoute(overdueOnly = true)) },
                        onOpenReceivables = { navController.navigate(ReceivablesRoute) },
                        onOpenReports = { navController.navigateTopLevel(ReportsRoute) },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                    )
                }
                screen<CustomersRoute> { entry ->
                    val filtered = entry.toRoute<CustomersRoute>().overdueOnly
                    CustomerListScreen(
                        onOpenCustomer = { navController.navigate(CustomerRoute(it)) },
                        onBack = if (filtered) ({ navController.popBackStack() }) else null,
                    )
                }
                screen<ReceivablesRoute> {
                    ReceivablesScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCustomer = { navController.navigate(CustomerRoute(it)) },
                    )
                }
                screen<ReportsRoute> {
                    ReportsScreen(
                        onOpenCustomer = { navController.navigate(CustomerRoute(it)) },
                        onOpenReceivables = { navController.navigate(ReceivablesRoute) },
                    )
                }
                screen<ProductsRoute> { ProductListScreen() }
                screen<SettingsRoute> {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onSignOut = signOut,
                        onDeleteAccount = if (root.isDemo) null else root::deleteAccount,
                    )
                }
                screen<CustomerRoute> { entry ->
                    val customerId = entry.toRoute<CustomerRoute>().customerId
                    CustomerDetailScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(CustomerFormRoute(customerId)) },
                        onNewPurchase = { navController.navigate(NewPurchaseRoute(customerId)) },
                        onOpenPurchase = { navController.navigate(PurchaseRoute(it)) },
                    )
                }
                screen<CustomerFormRoute> { entry ->
                    val editing = entry.toRoute<CustomerFormRoute>().customerId != null
                    CustomerFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { savedId ->
                            if (editing) {
                                navController.popBackStack()
                            } else {
                                // New customer: replace the form with the customer's page.
                                navController.navigate(CustomerRoute(savedId)) {
                                    popUpTo<CustomerFormRoute> { inclusive = true }
                                }
                            }
                        },
                        onRemoved = { navController.popBackStack<CustomerRoute>(inclusive = true) },
                    )
                }
                screen<NewPurchaseRoute> {
                    NewPurchaseScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }
                screen<PurchaseRoute> {
                    PurchaseDetailScreen(
                        onBack = { navController.popBackStack() },
                        onOpenReceipt = { navController.navigate(ReceiptRoute(it)) },
                        onEdit = { navController.navigate(NewPurchaseRoute(purchaseId = it)) },
                        onDeleted = { navController.popBackStack<PurchaseRoute>(inclusive = true) },
                    )
                }
                screen<ReceiptRoute> { ReceiptScreen(onBack = { navController.popBackStack() }) }
            }

            val showNavBar = TOP_LEVEL.any { destination.isOn(it.routeClass) } &&
                !(destination.isOn(CustomersRoute::class) && backStack?.toRoute<CustomersRoute>()?.overdueOnly == true)
            // Bottom of the screen, from top to bottom: "Nova venda" (home only), messages, navigation bar.
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                // The products dialog lives in that screen's ViewModel, so the button reaches it there.
                val productsViewModel = backStack
                    ?.takeIf { destination.isOn(ProductsRoute::class) }
                    ?.let { hiltViewModel<ProductListViewModel>(it) }
                val addAction: Pair<Int, () -> Unit>? = when {
                    destination.isOn(DashboardRoute::class) -> R.string.add_sale to { navController.navigate(NewPurchaseRoute()) }
                    showNavBar && destination.isOn(CustomersRoute::class) -> R.string.add_customer to { navController.navigate(CustomerFormRoute()) }
                    productsViewModel != null -> R.string.add_product to productsViewModel::startNew
                    else -> null
                }
                addAction?.let { (text, onClick) ->
                    AddButton(stringResource(text), onClick, Modifier.align(Alignment.End).padding(end = 16.dp, bottom = 12.dp))
                }
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = AppTheme.colors.snackbar,
                        contentColor = AppTheme.colors.onSnackbar,
                        actionColor = AppTheme.colors.snackbarAction,
                    )
                }
                if (showNavBar) {
                    NavBar(
                        destination = destination,
                        onSelect = { navController.navigateTopLevel(it.route) },
                    )
                } else {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

/** A destination drawn on an opaque background, so screens never show through each other. */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        Box(Modifier.fillMaxSize().background(AppTheme.colors.canvas)) { content(entry) }
    }
}

private fun NavDestination?.isOn(route: KClass<*>): Boolean = this?.hasRoute(route) == true

/** Floating deep-navy pill with every section's icon and name; the current one sits on a white pill. */
@Composable
private fun NavBar(destination: NavDestination?, onSelect: (TopLevel) -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
            .fillMaxWidth()
            .height(68.dp)
            .shadow(16.dp, PillShape, ambientColor = colors.navBar, spotColor = colors.navBar)
            .clip(PillShape)
            .background(colors.navBar)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        TOP_LEVEL.forEach { item ->
            val selected = destination.isOn(item.routeClass)
            val label = stringResource(item.label)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(PillShape)
                    .background(if (selected) colors.card else Color.Transparent)
                    .clickable { onSelect(item) }
                    .clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Tab
                        this.selected = selected
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            ) {
                Icon(item.icon, contentDescription = null, tint = if (selected) colors.inverseCard else colors.navInactive, modifier = Modifier.size(22.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) colors.ink else colors.navInactive,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun StatusBanners(isDemo: Boolean, syncStatus: SyncStatus) {
    val colors = AppTheme.colors
    val message = when {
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
    } ?: return
    val (background, foreground) = if (isDemo) colors.warningBg to colors.warningText else colors.dangerSolid to colors.onDangerSolid
    Column(
        Modifier
            .fillMaxWidth()
            .background(background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Text(message, style = MaterialTheme.typography.labelMedium, color = foreground)
    }
}
