package br.vendas.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthState
import br.vendas.app.data.ShopStatus
import br.vendas.app.ui.common.LoadingBox
import br.vendas.app.ui.customers.CustomerDetailScreen
import br.vendas.app.ui.customers.CustomerFormScreen
import br.vendas.app.ui.customers.CustomerListScreen
import br.vendas.app.ui.dashboard.DashboardScreen
import br.vendas.app.ui.design.AddButton
import br.vendas.app.ui.login.LoginScreen
import br.vendas.app.ui.navigation.CustomerFormRoute
import br.vendas.app.ui.navigation.CustomerRoute
import br.vendas.app.ui.navigation.CustomersRoute
import br.vendas.app.ui.navigation.DashboardRoute
import br.vendas.app.ui.navigation.NewPurchaseRoute
import br.vendas.app.ui.navigation.NoticesRoute
import br.vendas.app.ui.navigation.ProductsRoute
import br.vendas.app.ui.navigation.PurchaseRoute
import br.vendas.app.ui.navigation.ReceiptRoute
import br.vendas.app.ui.navigation.ReceivablesRoute
import br.vendas.app.ui.navigation.ReportsRoute
import br.vendas.app.ui.navigation.SettingsRoute
import br.vendas.app.ui.notices.NoticesScreen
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
import br.vendas.app.updates.AppUpdateViewModel
import br.vendas.app.updates.rememberAppUpdates
import kotlinx.coroutines.flow.collectLatest
import kotlin.reflect.KClass

@Composable
fun VendasApp(openInbox: Boolean = false, onInboxOpened: () -> Unit = {}, viewModel: RootViewModel = hiltViewModel()) {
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
                ShopStatus.READY -> MainNavigation(viewModel, openInbox, onInboxOpened)
            }
        }
    }
}

@Composable
private fun MainNavigation(root: RootViewModel, openInbox: Boolean, onInboxOpened: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val syncStatus by root.syncStatus.collectAsStateWithLifecycle()
    val pendingWrites by root.pendingWrites.collectAsStateWithLifecycle()
    val dialogs = remember { PendingWriteDialogState() }
    val signOut: (() -> Unit)? = if (root.isDemo) null else ({ dialogs.signOut(pendingWrites, root::signOut) })
    val snackbarHostState = remember { SnackbarHostState() }
    val updates = rememberAppUpdates(hiltViewModel<AppUpdateViewModel>())

    // A tap on the daily reminder: show "Avisos" over whatever was open.
    LaunchedEffect(openInbox) {
        if (openInbox) {
            navController.navigate(NoticesRoute) { launchSingleTop = true }
            onInboxOpened()
        }
    }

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
        topBar = { StatusBanners(root.isDemo, syncStatus, pendingWrites, onOpenRefused = { dialogs.showRefused = true }, updates = updates) },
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
                        onOpenNotices = { navController.navigate(NoticesRoute) },
                        onCharge = { navController.navigate(ReceiptRoute(it, charge = true)) },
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
                screen<NoticesRoute> {
                    NoticesScreen(
                        onBack = { navController.popBackStack() },
                        onOpenReceivables = { navController.navigate(ReceivablesRoute) },
                    )
                }
                screen<CustomerRoute> { entry ->
                    val customerId = entry.toRoute<CustomerRoute>().customerId
                    CustomerDetailScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(CustomerFormRoute(customerId)) },
                        onNewPurchase = { navController.navigate(NewPurchaseRoute(customerId)) },
                        onOpenPurchase = { navController.navigate(PurchaseRoute(it)) },
                        onCharge = { navController.navigate(ReceiptRoute(it, charge = true)) },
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
            // Bottom of the screen, from top to bottom: the add button (Clientes, Catálogo), messages, navigation bar with "Nova venda".
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                // The products dialog lives in that screen's ViewModel, so the button reaches it there.
                val productsViewModel = backStack
                    ?.takeIf { destination.isOn(ProductsRoute::class) }
                    ?.let { hiltViewModel<ProductListViewModel>(it) }
                val addAction: Pair<Int, () -> Unit>? = when {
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
                        onAdd = { navController.navigate(NewPurchaseRoute()) },
                    )
                } else {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }

    PendingWriteDialogs(dialogs, pendingWrites, onDiscard = root::discardPendingWrite, onSignOut = root::signOut)
}

/** A destination drawn on an opaque background, so screens never show through each other. */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    noinline content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable<T> { entry ->
        Box(Modifier.fillMaxSize().background(AppTheme.colors.canvas)) { content(entry) }
    }
}

internal fun NavDestination?.isOn(route: KClass<*>): Boolean = this?.hasRoute(route) == true

private fun NavHostController.navigateTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
