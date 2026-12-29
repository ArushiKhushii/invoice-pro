package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.theme.InvoiceProTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.invoicepro.data.firebase.performSignOut
import com.invoicepro.data.model.UiState
import com.invoicepro.data.repository.InvoiceRepository
import com.invoicepro.data.repository.SettingsPreferencesRepository
import com.invoicepro.ui.auth.AuthScreen
import com.invoicepro.ui.auth.SplashScreen
import com.invoicepro.ui.dashboard.DashboardScreen
import com.invoicepro.ui.history.InvoiceHistoryScreen
import com.invoicepro.ui.invoice.CreateEditInvoiceScreen
import com.invoicepro.ui.invoice.InvoiceDetailScreen
import com.invoicepro.ui.invoice.InvoicePreviewScreen
import com.invoicepro.ui.profile.BusinessProfileScreen
import com.invoicepro.ui.settings.SettingsScreen
import com.invoicepro.viewmodel.HistoryViewModel
import com.invoicepro.viewmodel.InvoiceProViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object Routes {
    const val HOME = "home"
    const val INVOICES = "invoices"
    const val CREATE = "create"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{invoiceId}"
    const val EDIT = "edit/{invoiceId}"
    const val PREVIEW = "preview/{invoiceId}"

    fun detail(id: String) = "detail/$id"
    fun edit(id: String) = "edit/$id"
    fun preview(id: String) = "preview/$id"
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val bottomTabs = listOf(
    BottomNavTab(Routes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(Routes.INVOICES, R.string.nav_invoices, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_invoices"),
    BottomNavTab(Routes.CREATE, R.string.nav_create, Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
    BottomNavTab(Routes.PROFILE, R.string.nav_profile, Icons.Rounded.Business, Icons.Outlined.Business, "nav_profile"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsRepo = remember { SettingsPreferencesRepository(context.applicationContext) }
            val themeMode by prefsRepo.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val personalizedAds by prefsRepo.personalizedAds.collectAsStateWithLifecycle(initialValue = false)

            InvoiceProTheme(themeMode = themeMode) {
                InvoiceProRoot(
                    themeMode = themeMode,
                    personalizedAds = personalizedAds,
                    prefsRepo = prefsRepo,
                )
            }
        }
    }
}

@Composable
private fun InvoiceProRoot(
    themeMode: ThemeMode,
    personalizedAds: Boolean,
    prefsRepo: SettingsPreferencesRepository,
) {
    val context = LocalContext.current
    val isFirebaseReady = remember(context) {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty() ||
            runCatching { FirebaseApp.initializeApp(context.applicationContext) != null }.getOrDefault(false)
    }
    var checkingSplash by remember { mutableStateOf(true) }
    var currentUser by remember(isFirebaseReady) {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            return@DisposableEffect onDispose { }
        }
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    when {
        checkingSplash -> {
            SplashScreen(onFinishedChecking = { checkingSplash = false })
        }
        currentUser == null -> {
            AuthScreen(
                onAuthSuccess = {
                    if (isFirebaseReady) currentUser = Firebase.auth.currentUser
                }
            )
        }
        else -> {
            val user = currentUser!!
            key(user.uid) {
                AuthenticatedInvoiceProApp(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName.orEmpty(),
                    userEmail = user.email.orEmpty(),
                    userPhotoUrl = user.photoUrl?.toString(),
                    isEmailVerified = user.isEmailVerified,
                    themeMode = themeMode,
                    personalizedAds = personalizedAds,
                    prefsRepo = prefsRepo,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedInvoiceProApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String?,
    isEmailVerified: Boolean,
    themeMode: ThemeMode,
    personalizedAds: Boolean,
    prefsRepo: SettingsPreferencesRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val mainViewModel: InvoiceProViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                InvoiceProViewModel(InvoiceRepository(db), currentUserId)
            }
        },
    )

    val historyViewModel: HistoryViewModel = viewModel(
        key = "history_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HistoryViewModel(InvoiceRepository(db), currentUserId)
            }
        },
    )

    val profileState by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val invoicesState by mainViewModel.allInvoicesState.collectAsStateWithLifecycle()
    val stats by mainViewModel.dashboardStats.collectAsStateWithLifecycle()
    val bootstrapError by mainViewModel.bootstrapError.collectAsStateWithLifecycle()
    val historyState by historyViewModel.state.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showChrome = currentRoute in bottomTabs.map { it.route }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("${tab.testTag}_rail"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                    ) {
                        composable(Routes.HOME) {
                            DashboardScreen(
                                userDisplayName = userDisplayName,
                                profileState = profileState,
                                invoicesState = invoicesState,
                                stats = stats,
                                bootstrapError = bootstrapError,
                                personalizedAds = personalizedAds,
                                onCreateInvoice = { navigateTab(Routes.CREATE) },
                                onViewAllInvoices = { navigateTab(Routes.INVOICES) },
                                onOpenBusinessProfile = { navigateTab(Routes.PROFILE) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onOpenInvoiceDetail = { id -> navController.navigate(Routes.detail(id)) },
                                onRetry = { mainViewModel.ensureProfileInitialized() },
                            )
                        }

                        composable(Routes.INVOICES) {
                            BackHandler { navigateTab(Routes.HOME) }
                            InvoiceHistoryScreen(
                                state = historyState,
                                personalizedAds = personalizedAds,
                                onSearchChanged = historyViewModel::onSearchQueryChanged,
                                onStatusFilterChanged = historyViewModel::onStatusFilterChanged,
                                onDateFilterChanged = historyViewModel::onDateFilterChanged,
                                onToggleSort = historyViewModel::toggleSortOrder,
                                onRefresh = historyViewModel::refresh,
                                onLoadMore = historyViewModel::loadMore,
                                onOpenInvoiceDetail = { id -> navController.navigate(Routes.detail(id)) },
                                onCreateInvoice = { navigateTab(Routes.CREATE) },
                            )
                        }

                        composable(Routes.CREATE) {
                            BackHandler { navigateTab(Routes.HOME) }
                            CreateEditInvoiceScreen(
                                existingInvoice = null,
                                userProfile = profile,
                                showBackButton = false,
                                onBack = { navigateTab(Routes.HOME) },
                                onSaveNew = mainViewModel::createInvoice,
                                onUpdateExisting = mainViewModel::updateInvoice,
                                onSavedNavigateToDetail = { createdId ->
                                    historyViewModel.refresh()
                                    showMessage("Invoice created successfully!")
                                    navController.navigate(Routes.detail(createdId))
                                },
                            )
                        }

                        composable(Routes.PROFILE) {
                            BackHandler { navigateTab(Routes.HOME) }
                            BusinessProfileScreen(
                                profileState = profileState,
                                onSaveProfile = mainViewModel::saveBusinessProfile,
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onShowMessage = showMessage,
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                userName = profile?.ownerName?.ifBlank { null } ?: profile?.name?.ifBlank { null } ?: userDisplayName,
                                userEmail = profile?.email?.ifBlank { null } ?: userEmail,
                                photoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() } ?: userPhotoUrl,
                                isEmailVerified = isEmailVerified,
                                memberSince = profile?.createdAt?.toDate(),
                                themeMode = themeMode,
                                personalizedAds = personalizedAds,
                                onBack = { navController.popBackStack() },
                                onOpenBusinessProfile = {
                                    navController.popBackStack()
                                    navigateTab(Routes.PROFILE)
                                },
                                onThemeChanged = { mode ->
                                    scope.launch { prefsRepo.setThemeMode(mode) }
                                },
                                onAdConsentChanged = { personalized ->
                                    scope.launch { prefsRepo.setAdConsent(personalized) }
                                },
                                onLogout = {
                                    performSignOut(credentialManager, scope)
                                },
                                onDeleteAccount = { onDone ->
                                    mainViewModel.deleteAllUserData { dataRes ->
                                        if (dataRes.isFailure) {
                                            onDone(dataRes)
                                            return@deleteAllUserData
                                        }
                                        scope.launch {
                                            withContext(NonCancellable) {
                                                val authRes = runCatching {
                                                    Firebase.auth.currentUser?.delete()?.await()
                                                    Unit
                                                }
                                                val friendlyRes = authRes.recoverCatching { err ->
                                                    if (err is FirebaseAuthRecentLoginRequiredException) {
                                                        throw IllegalStateException("Your invoices were removed. Please sign in again to finish deleting your account.")
                                                    }
                                                    throw err
                                                }
                                                runCatching {
                                                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                                                }
                                                Firebase.auth.signOut()
                                                onDone(friendlyRes)
                                            }
                                        }
                                    }
                                },
                                onShowMessage = showMessage,
                            )
                        }

                        composable(
                            route = Routes.DETAIL,
                            arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
                        ) { entry ->
                            val invoiceId = entry.arguments?.getString("invoiceId").orEmpty()
                            val singleState by remember(invoiceId) {
                                mainViewModel.observeSingleInvoice(invoiceId)
                            }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

                            InvoiceDetailScreen(
                                invoiceState = singleState,
                                logoBase64 = profile?.logoBase64,
                                onBack = { navController.popBackStack() },
                                onEdit = { inv -> navController.navigate(Routes.edit(inv.id)) },
                                onPreviewPdf = { inv -> navController.navigate(Routes.preview(inv.id)) },
                                onUpdateStatus = { id, status, cb ->
                                    mainViewModel.updatePaymentStatus(id, status) { res ->
                                        if (res.isSuccess) historyViewModel.onInvoiceStatusUpdatedLocally(id, status)
                                        cb(res)
                                    }
                                },
                                onDelete = { id, cb ->
                                    mainViewModel.deleteInvoice(id) { res ->
                                        if (res.isSuccess) historyViewModel.onInvoiceRemovedLocally(id)
                                        cb(res)
                                    }
                                },
                                onShowMessage = showMessage,
                            )
                        }

                        composable(
                            route = Routes.EDIT,
                            arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
                        ) { entry ->
                            val invoiceId = entry.arguments?.getString("invoiceId").orEmpty()
                            val singleState by remember(invoiceId) {
                                mainViewModel.observeSingleInvoice(invoiceId)
                            }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
                            val existing = (singleState as? UiState.Success)?.data

                            if (existing != null) {
                                CreateEditInvoiceScreen(
                                    existingInvoice = existing,
                                    userProfile = profile,
                                    showBackButton = true,
                                    onBack = { navController.popBackStack() },
                                    onSaveNew = mainViewModel::createInvoice,
                                    onUpdateExisting = mainViewModel::updateInvoice,
                                    onSavedNavigateToDetail = { _ ->
                                        historyViewModel.refresh()
                                        showMessage("Invoice updated!")
                                        navController.popBackStack()
                                    },
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize())
                            }
                        }

                        composable(
                            route = Routes.PREVIEW,
                            arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
                        ) { entry ->
                            val invoiceId = entry.arguments?.getString("invoiceId").orEmpty()
                            val singleState by remember(invoiceId) {
                                mainViewModel.observeSingleInvoice(invoiceId)
                            }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
                            val inv = (singleState as? UiState.Success)?.data

                            if (inv != null) {
                                InvoicePreviewScreen(
                                    invoice = inv,
                                    logoBase64 = profile?.logoBase64,
                                    onBack = { navController.popBackStack() },
                                    onShowMessage = showMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
