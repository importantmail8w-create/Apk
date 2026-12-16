package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Games
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AuthManager
import com.example.data.GameRepository
import com.example.data.PlayBillingManager
import com.example.data.model.UiState
import com.example.ui.MainViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DailyRewardScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicVoid
import com.example.ui.theme.PrismBlockTheme
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

const val ROUTE_PLAY = "play"
const val ROUTE_DAILY = "daily"
const val ROUTE_SHOP = "shop"
const val ROUTE_LEADERBOARD = "leaderboard"
const val ROUTE_PROFILE = "profile"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val appTabs = listOf(
    NavTab(ROUTE_PLAY, R.string.tab_play, Icons.Rounded.Games, Icons.Outlined.Games, "nav_play"),
    NavTab(ROUTE_DAILY, R.string.tab_daily, Icons.Rounded.CardGiftcard, Icons.Outlined.CardGiftcard, "nav_daily"),
    NavTab(ROUTE_SHOP, R.string.tab_shop, Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_shop"),
    NavTab(ROUTE_LEADERBOARD, R.string.tab_ranks, Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_ranks"),
    NavTab(ROUTE_PROFILE, R.string.tab_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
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
        enableEdgeToEdge()
        setContent {
            PrismBlockTheme {
                PrismAppRoot()
            }
        }
    }
}

@Composable
fun PrismAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var autoSignInAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && auth.currentUser == null) {
            autoSignInAttempted = true
            AuthManager.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAppShell(firebaseUser = user)
        }
    }
}

@Composable
private fun AuthenticatedAppShell(firebaseUser: FirebaseUser) {
    val uid = firebaseUser.uid
    val billingScope = rememberCoroutineScope()

    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = GameRepository(db)
                val billingManager = PlayBillingManager(
                    context = app,
                    scope = billingScope,
                    onVerifiedPurchase = { pack, orderId, token ->
                        repo.recordVerifiedPlayPurchase(uid, pack, orderId, token)
                    }
                )
                MainViewModel(
                    repository = repo,
                    billingManager = billingManager,
                    currentUserId = uid,
                    currentUser = firebaseUser
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val purchasesState by viewModel.purchasesState.collectAsStateWithLifecycle()
    val billingConnectionState by viewModel.billingConnectionState.collectAsStateWithLifecycle()
    val playProducts by viewModel.playProducts.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_PLAY

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissBanner()
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = CosmicVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = CosmicSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        appTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CosmicVoid,
                                    selectedTextColor = PrismCyan,
                                    indicatorColor = PrismCyan,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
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
                if (useRail) {
                    NavigationRail(
                        containerColor = CosmicSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        appTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CosmicVoid,
                                    selectedTextColor = PrismCyan,
                                    indicatorColor = PrismCyan,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextPrimary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_PLAY
                    ) {
                        composable(ROUTE_PLAY) {
                            GameScreen(
                                gameState = gameState,
                                profile = profile,
                                onPlacePiece = viewModel::placePiece,
                                onBoardCellTapped = viewModel::onBoardCellTapped,
                                onTogglePowerUp = viewModel::togglePowerUp,
                                onRefreshTray = viewModel::useRefreshPowerUp,
                                onRevive = viewModel::reviveCurrentRun,
                                onNewGame = viewModel::startNewGame,
                                onOpenShop = { navigateToTab(ROUTE_SHOP) }
                            )
                        }
                        composable(ROUTE_DAILY) {
                            DailyRewardScreen(
                                profile = profile,
                                nowMs = nowMs,
                                isBusy = isBusy,
                                onClaimDailyReward = viewModel::claimDailyReward,
                                onOpenShop = { navigateToTab(ROUTE_SHOP) }
                            )
                        }
                        composable(ROUTE_SHOP) {
                            ShopScreen(
                                profile = profile,
                                billingState = billingConnectionState,
                                playProducts = playProducts,
                                purchasesState = purchasesState,
                                onBuyPack = viewModel::launchCoinPackPurchase,
                                onRetryBilling = viewModel::refreshBillingCatalog
                            )
                        }
                        composable(ROUTE_LEADERBOARD) {
                            LeaderboardScreen(
                                leaderboardState = leaderboardState,
                                currentUserId = uid
                            )
                        }
                        composable(ROUTE_PROFILE) {
                            ProfileScreen(
                                firebaseUser = firebaseUser,
                                profile = profile,
                                isBusy = isBusy,
                                onUpdateIdentity = viewModel::updateUsernameAndEmail,
                                onSignedOut = {}
                            )
                        }
                    }
                }
            }
        }
    }
}
