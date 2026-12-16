package com.example.ui

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.billingclient.api.ProductDetails
import com.example.data.BillingConnectionState
import com.example.data.BillingEvent
import com.example.data.GameRepository
import com.example.data.PlayBillingManager
import com.example.data.model.CoinPack
import com.example.data.model.GameCatalog
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PlayerProfile
import com.example.data.model.PurchaseRecord
import com.example.data.model.UiState
import com.example.game.BlockGameEngine
import com.example.game.BlockGameState
import com.example.game.PowerUpMode
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: GameRepository,
    private val billingManager: PlayBillingManager,
    private val currentUserId: String,
    currentUser: FirebaseUser
) : ViewModel() {

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load player wallet"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing leaderboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load leaderboard"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val purchasesState: StateFlow<UiState<List<PurchaseRecord>>> = repository.observePurchases(currentUserId)
        .map<List<PurchaseRecord>, UiState<List<PurchaseRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing purchases", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load purchase history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val billingConnectionState: StateFlow<BillingConnectionState> = billingManager.connectionState
    val playProducts: StateFlow<Map<String, ProductDetails>> = billingManager.productDetails

    private val _gameState = MutableStateFlow(BlockGameEngine.createNewGame())
    val gameState: StateFlow<BlockGameState> = _gameState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensurePlayerProfile(currentUser)
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Could not initialize cloud profile"
                }
        }
        billingManager.startConnection()
        viewModelScope.launch {
            billingManager.events.collect { event ->
                when (event) {
                    is BillingEvent.PurchaseCredited -> {
                        _bannerMessage.value = "+${event.coinsAdded} Coins credited from ${event.pack.title}!"
                    }
                    is BillingEvent.PurchasePending -> {
                        _bannerMessage.value = "${event.packTitle} purchase is pending Google Play confirmation."
                    }
                    is BillingEvent.PurchaseError -> {
                        _bannerMessage.value = event.message
                    }
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _nowMs.value = System.currentTimeMillis()
            }
        }
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun placePiece(trayIndex: Int, anchorRow: Int, anchorCol: Int): Boolean {
        val current = _gameState.value
        if (current.gameOver) return false
        val next = BlockGameEngine.placePiece(current, trayIndex, anchorRow, anchorCol)
        if (next == current) return false
        _gameState.value = next
        if (next.gameOver && !next.syncedGameOver) {
            syncCompletedRun(next)
        }
        return true
    }

    fun togglePowerUp(mode: PowerUpMode) {
        _gameState.update { state ->
            val nextMode = if (state.activePowerUp == mode) PowerUpMode.NONE else mode
            state.copy(activePowerUp = nextMode)
        }
    }

    fun onBoardCellTapped(row: Int, col: Int) {
        val current = _gameState.value
        if (current.gameOver || current.activePowerUp == PowerUpMode.NONE) return
        val cost = when (current.activePowerUp) {
            PowerUpMode.BOMB -> GameCatalog.COST_BOMB
            PowerUpMode.LASER -> GameCatalog.COST_LASER
            PowerUpMode.NONE -> return
        }
        val availableCoins = (profileState.value as? UiState.Success)?.data?.coins ?: 0L
        if (availableCoins < cost) {
            _bannerMessage.value = "Need $cost Coins for this power-up. Visit Shop or Daily Rewards!"
            _gameState.update { it.copy(activePowerUp = PowerUpMode.NONE) }
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.spendCoins(currentUserId, cost)
            _isBusy.value = false
            result.onSuccess {
                _gameState.update { latest ->
                    val updated = when (current.activePowerUp) {
                        PowerUpMode.BOMB -> BlockGameEngine.applyBombPowerUp(latest, row, col)
                        PowerUpMode.LASER -> BlockGameEngine.applyLaserPowerUp(latest, row, col)
                        PowerUpMode.NONE -> latest
                    }
                    if (updated.gameOver && !updated.syncedGameOver) {
                        syncCompletedRun(updated)
                    }
                    updated
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Could not spend coins"
                _gameState.update { it.copy(activePowerUp = PowerUpMode.NONE) }
            }
        }
    }

    fun useRefreshPowerUp() {
        val current = _gameState.value
        if (current.gameOver) return
        val availableCoins = (profileState.value as? UiState.Success)?.data?.coins ?: 0L
        if (availableCoins < GameCatalog.COST_REFRESH) {
            _bannerMessage.value = "Need ${GameCatalog.COST_REFRESH} Coins to refresh pieces."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.spendCoins(currentUserId, GameCatalog.COST_REFRESH)
            _isBusy.value = false
            res.onSuccess {
                _gameState.update { BlockGameEngine.refreshTray(it) }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to refresh tray"
            }
        }
    }

    fun reviveCurrentRun() {
        val current = _gameState.value
        if (!current.gameOver) return
        val availableCoins = (profileState.value as? UiState.Success)?.data?.coins ?: 0L
        if (availableCoins < GameCatalog.COST_REVIVE) {
            _bannerMessage.value = "Need ${GameCatalog.COST_REVIVE} Coins to revive!"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.spendCoins(currentUserId, GameCatalog.COST_REVIVE)
            _isBusy.value = false
            res.onSuccess {
                _gameState.update { BlockGameEngine.reviveGame(it) }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Revive failed"
            }
        }
    }

    fun startNewGame() {
        val prev = _gameState.value
        if (!prev.syncedGameOver && prev.score > 0L) {
            syncCompletedRun(prev)
        }
        _gameState.value = BlockGameEngine.createNewGame()
    }

    private fun syncCompletedRun(state: BlockGameState) {
        _gameState.update { it.copy(syncedGameOver = true) }
        viewModelScope.launch {
            repository.syncGameProgress(
                userId = currentUserId,
                runScore = state.score,
                linesClearedDelta = state.linesClearedInRun.toLong(),
                maxComboInRun = state.maxComboInRun.toLong(),
                coinsEarned = state.coinsEarnedInRun
            ).onSuccess {
                if (state.coinsEarnedInRun > 0L) {
                    _bannerMessage.value = "Run saved! +${state.coinsEarnedInRun} Coins added to your cloud wallet."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to sync score to cloud"
            }
        }
    }

    fun claimDailyReward() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.claimDailyReward(currentUserId)
            _isBusy.value = false
            res.onSuccess { coins ->
                _bannerMessage.value = "Daily Reward Claimed! +$coins Coins added."
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Daily reward not available yet"
            }
        }
    }

    fun updateUsernameAndEmail(username: String, email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProfileIdentity(currentUserId, username, email)
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Username & email saved to your cloud profile!"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to update username/email"
            }
        }
    }

    fun launchCoinPackPurchase(activity: Activity, pack: CoinPack) {
        billingManager.launchPurchase(activity, pack, currentUserId)
    }

    fun refreshBillingCatalog() {
        billingManager.startConnection()
    }

    override fun onCleared() {
        super.onCleared()
        billingManager.endConnection()
    }

    private companion object {
        const val TAG = "MainVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
