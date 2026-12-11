package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.VaultRepository
import com.example.firebase.configureAppCheck
import com.example.model.CompanyStage
import com.example.model.FrontierCompany
import com.example.model.GrowthSector
import com.example.ui.AlphaScoutViewModel
import com.example.ui.FundamentalAuditState
import com.example.ui.VaultUiState
import com.example.ui.screens.CompanyDetailScreen
import com.example.ui.screens.FundamentalAuditSheetContent
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.ScoutCustomCompanyDialog
import com.example.ui.screens.ScreenerScreen
import com.example.ui.screens.SentimentLabScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AlphaScoutTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

const val ROUTE_RADAR = "radar"
const val ROUTE_SCREENER = "screener"
const val ROUTE_SENTIMENT_LAB = "sentiment_lab"
const val ROUTE_VAULT = "vault"
const val ROUTE_COMPANY_DETAIL = "company_detail/{companyId}"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_TABS = listOf(
    NavTab(ROUTE_RADAR, "Radar", Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_radar"),
    NavTab(ROUTE_SCREENER, "Screener", Icons.Rounded.FilterAlt, Icons.Outlined.FilterAlt, "nav_screener"),
    NavTab(ROUTE_SENTIMENT_LAB, "Sentiment", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_sentiment"),
    NavTab(ROUTE_VAULT, "Vault", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks, "nav_vault")
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            AlphaScoutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        key(user.uid) {
            AlphaScoutMainShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphaScoutMainShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AlphaScoutViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AlphaScoutViewModel(
                    vaultRepository = VaultRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevelRoute = NAV_TABS.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    val watchlistState by viewModel.watchlistState.collectAsStateWithLifecycle()
    val analysesState by viewModel.analysesState.collectAsStateWithLifecycle()
    val screenerFilters by viewModel.screenerFilters.collectAsStateWithLifecycle()
    val screenedCompanies by viewModel.screenedCompanies.collectAsStateWithLifecycle()
    val sentimentState by viewModel.sentimentState.collectAsStateWithLifecycle()
    val fundamentalState by viewModel.fundamentalState.collectAsStateWithLifecycle()
    val sentimentQuery by viewModel.sentimentQueryInput.collectAsStateWithLifecycle()
    val sentimentCompany by viewModel.sentimentCompanyInput.collectAsStateWithLifecycle()
    val sentimentTicker by viewModel.sentimentTickerInput.collectAsStateWithLifecycle()
    val sentimentSector by viewModel.sentimentSectorInput.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showCustomScoutDialog by remember { mutableStateOf(false) }
    var showGlobalFundamentalSheet by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val watchlistItems = (watchlistState as? VaultUiState.Success)?.data ?: emptyList()

    fun navigateToTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchSentimentForCompany(company: FrontierCompany) {
        viewModel.selectCompanyForSentiment(company)
        viewModel.runSentimentScan(
            query = company.searchQuery,
            companyName = company.name,
            ticker = company.ticker,
            sector = company.sector,
            includeNews = true,
            includeResearch = true,
            includeSocial = true
        )
        navigateToTopTab(ROUTE_SENTIMENT_LAB)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && isTopLevelRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && isTopLevelRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_RADAR
                    ) {
                        composable(ROUTE_RADAR) {
                            RadarScreen(
                                companies = viewModel.allCompanies,
                                watchlist = watchlistItems,
                                onCompanyClick = { company ->
                                    viewModel.clearFundamentalState()
                                    navController.navigate("company_detail/${company.id}")
                                },
                                onRunSentimentScan = { company ->
                                    launchSentimentForCompany(company)
                                },
                                onBookmarkCompany = { company ->
                                    val existing = watchlistItems.firstOrNull {
                                        it.companyName.equals(company.name, ignoreCase = true)
                                    }
                                    if (existing != null) {
                                        viewModel.deleteWatchlistItem(existing.id)
                                    } else {
                                        viewModel.upsertWatchlistItem(
                                            docId = null,
                                            ticker = company.ticker,
                                            companyName = company.name,
                                            sector = company.sector,
                                            stage = company.stage,
                                            convictionScore = company.compositeScreeningScore,
                                            latestExcitementScore = 0,
                                            latestSentimentLabel = "Unscanned",
                                            thesisNote = company.keyCatalyst
                                        )
                                    }
                                },
                                onOpenScreenerForSector = { sector ->
                                    viewModel.updateScreenerFilter { it.copy(sector = sector) }
                                    navigateToTopTab(ROUTE_SCREENER)
                                },
                                onScoutCustomClick = { showCustomScoutDialog = true }
                            )
                        }

                        composable(ROUTE_SCREENER) {
                            ScreenerScreen(
                                filters = screenerFilters,
                                screenedCompanies = screenedCompanies,
                                fundamentalState = fundamentalState,
                                onUpdateFilter = viewModel::updateScreenerFilter,
                                onResetFilters = viewModel::resetScreenerFilters,
                                onRunFundamentalAudit = viewModel::runFundamentalAuditForCompany,
                                onSaveFundamentalReport = viewModel::saveFundamentalToVault,
                                onDismissFundamentalAudit = viewModel::clearFundamentalState,
                                onOpenCompanyDetail = { company ->
                                    viewModel.clearFundamentalState()
                                    navController.navigate("company_detail/${company.id}")
                                },
                                onOpenCustomScoutDialog = { showCustomScoutDialog = true }
                            )
                        }

                        composable(ROUTE_SENTIMENT_LAB) {
                            SentimentLabScreen(
                                companies = viewModel.allCompanies,
                                initialQuery = sentimentQuery,
                                initialCompanyName = sentimentCompany,
                                initialTicker = sentimentTicker,
                                initialSector = sentimentSector,
                                sentimentState = sentimentState,
                                onRunScan = viewModel::runSentimentScan,
                                onSaveReport = viewModel::saveSentimentToVault
                            )
                        }

                        composable(ROUTE_VAULT) {
                            VaultScreen(
                                userEmail = userEmail,
                                watchlistState = watchlistState,
                                analysesState = analysesState,
                                onScanSentimentForPick = { item ->
                                    val sector = GrowthSector.fromRaw(item.sector)
                                    val query = if (item.ticker == "PRE-IPO" || item.ticker == "CUSTOM") {
                                        "${item.companyName} ${sector.shortLabel}"
                                    } else {
                                        "${item.companyName} ${item.ticker}"
                                    }
                                    viewModel.setCustomSentimentInputs(query, item.ticker, item.companyName, sector)
                                    viewModel.runSentimentScan(
                                        query = query,
                                        companyName = item.companyName,
                                        ticker = item.ticker,
                                        sector = sector,
                                        includeNews = true,
                                        includeResearch = true,
                                        includeSocial = true
                                    )
                                    navigateToTopTab(ROUTE_SENTIMENT_LAB)
                                },
                                onRunFundamentalForPick = { item ->
                                    val matched = viewModel.allCompanies.firstOrNull {
                                        it.name.equals(item.companyName, ignoreCase = true)
                                    }
                                    showGlobalFundamentalSheet = true
                                    if (matched != null) {
                                        viewModel.runFundamentalAuditForCompany(matched)
                                    } else {
                                        viewModel.runFundamentalAuditCustom(
                                            companyName = item.companyName,
                                            ticker = item.ticker,
                                            sector = GrowthSector.fromRaw(item.sector),
                                            stage = CompanyStage.fromRaw(item.stage)
                                        )
                                    }
                                },
                                onDeleteWatchlistItem = viewModel::deleteWatchlistItem,
                                onDeleteSavedAnalysis = viewModel::deleteSavedAnalysis,
                                onOpenCustomScoutDialog = { showCustomScoutDialog = true },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }

                        composable(
                            route = ROUTE_COMPANY_DETAIL,
                            arguments = listOf(navArgument("companyId") { type = NavType.StringType })
                        ) { entry ->
                            val companyId = entry.arguments?.getString("companyId").orEmpty()
                            val company = viewModel.allCompanies.firstOrNull { it.id == companyId }
                                ?: viewModel.allCompanies.first()
                            val existingItem = watchlistItems.firstOrNull {
                                it.companyName.equals(company.name, ignoreCase = true)
                            }
                            CompanyDetailScreen(
                                company = company,
                                existingWatchlistItem = existingItem,
                                fundamentalState = fundamentalState,
                                onBack = { navController.popBackStack() },
                                onRunFundamentalAudit = { viewModel.runFundamentalAuditForCompany(company) },
                                onSaveFundamentalReport = viewModel::saveFundamentalToVault,
                                onOpenSentimentScan = { launchSentimentForCompany(company) },
                                onSaveThesisToVault = { conviction, note ->
                                    viewModel.upsertWatchlistItem(
                                        docId = existingItem?.id,
                                        ticker = company.ticker,
                                        companyName = company.name,
                                        sector = company.sector,
                                        stage = company.stage,
                                        convictionScore = conviction,
                                        latestExcitementScore = existingItem?.latestExcitementScore?.toInt() ?: 0,
                                        latestSentimentLabel = existingItem?.latestSentimentLabel ?: "Unscanned",
                                        thesisNote = note
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomScoutDialog) {
        ScoutCustomCompanyDialog(
            onDismiss = { showCustomScoutDialog = false },
            onSaveAndScanSentiment = { ticker, name, sector, stage, conviction, note ->
                showCustomScoutDialog = false
                viewModel.upsertWatchlistItem(
                    docId = null,
                    ticker = ticker,
                    companyName = name,
                    sector = sector,
                    stage = stage,
                    convictionScore = conviction,
                    latestExcitementScore = 0,
                    latestSentimentLabel = "Scanning...",
                    thesisNote = note
                )
                val q = if (ticker == "PRE-IPO" || ticker == "CUSTOM") "$name ${sector.shortLabel}" else "$name $ticker"
                viewModel.setCustomSentimentInputs(q, ticker, name, sector)
                viewModel.runSentimentScan(
                    query = q,
                    companyName = name,
                    ticker = ticker,
                    sector = sector,
                    includeNews = true,
                    includeResearch = true,
                    includeSocial = true
                )
                navigateToTopTab(ROUTE_SENTIMENT_LAB)
            },
            onSaveAndRunFundamentals = { ticker, name, sector, stage, conviction, note ->
                showCustomScoutDialog = false
                viewModel.upsertWatchlistItem(
                    docId = null,
                    ticker = ticker,
                    companyName = name,
                    sector = sector,
                    stage = stage,
                    convictionScore = conviction,
                    latestExcitementScore = 0,
                    latestSentimentLabel = "Unscanned",
                    thesisNote = note
                )
                showGlobalFundamentalSheet = true
                viewModel.runFundamentalAuditCustom(
                    companyName = name,
                    ticker = ticker,
                    sector = sector,
                    stage = stage
                )
            }
        )
    }

    if (showGlobalFundamentalSheet && fundamentalState !is FundamentalAuditState.Idle) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showGlobalFundamentalSheet = false
                viewModel.clearFundamentalState()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            FundamentalAuditSheetContent(
                state = fundamentalState,
                onSaveReport = viewModel::saveFundamentalToVault,
                onClose = {
                    showGlobalFundamentalSheet = false
                    viewModel.clearFundamentalState()
                }
            )
        }
    }
}
