package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val coins: Long = 0L,
    val highScore: Long = 0L,
    val gamesPlayed: Long = 0L,
    val linesCleared: Long = 0L,
    val bestCombo: Long = 0L,
    val dailyStreak: Long = 0L,
    @ServerTimestamp val lastDailyClaimAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val highScore: Long = 0L,
    val bestCombo: Long = 0L,
    val linesCleared: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val orderId: String = "",
    val purchaseTokenHash: String = "",
    val coinsGranted: Long = 0L,
    val priceTierUsd: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CoinPack(
    val productId: String,
    val title: String,
    val subtitle: String,
    val priceTierUsd: String,
    val coins: Long,
    val badge: String? = null
)

data class DailyRewardTier(
    val day: Int,
    val coins: Long,
    val label: String
)

object GameCatalog {
    val coinPacks: List<CoinPack> = listOf(
        CoinPack("prism_coins_100", "Starter Shard", "Entry crystal boost", "$1.00", 500L),
        CoinPack("prism_coins_101", "Spark Shard", "+4% bonus crystals", "$1.01", 520L, "+4%"),
        CoinPack("prism_coins_200", "Twin Prism", "Double power-up stash", "$2.00", 1_100L),
        CoinPack("prism_coins_201", "Twin Boost", "+5% bonus crystals", "$2.01", 1_150L, "+5%"),
        CoinPack("prism_coins_300", "Triad Crystal", "Arena tactical pack", "$3.00", 1_750L),
        CoinPack("prism_coins_301", "Triad Surge", "+6% bonus crystals", "$3.01", 1_850L, "+6%"),
        CoinPack("prism_coins_400", "Quad Core", "Combo master reserve", "$4.00", 2_500L),
        CoinPack("prism_coins_401", "Quad Overdrive", "+6% bonus crystals", "$4.01", 2_650L, "+6%"),
        CoinPack("prism_coins_421", "Lucky Vault", "Special prism bundle", "$4.21", 3_200L, "POPULAR"),
        CoinPack("prism_coins_1000", "Galaxy Chest", "Maximum crystal vault", "$10.00", 9_000L, "BEST VALUE")
    )

    val dailyRewards: List<DailyRewardTier> = listOf(
        DailyRewardTier(1, 100L, "Day 1"),
        DailyRewardTier(2, 150L, "Day 2"),
        DailyRewardTier(3, 220L, "Day 3"),
        DailyRewardTier(4, 300L, "Day 4"),
        DailyRewardTier(5, 420L, "Day 5"),
        DailyRewardTier(6, 600L, "Day 6"),
        DailyRewardTier(7, 1_000L, "Jackpot")
    )

    const val STARTER_COINS = 250L
    const val COST_REFRESH = 30L
    const val COST_BOMB = 60L
    const val COST_LASER = 80L
    const val COST_REVIVE = 100L
    const val DAILY_COOLDOWN_MS = 20L * 60L * 60L * 1000L
}
