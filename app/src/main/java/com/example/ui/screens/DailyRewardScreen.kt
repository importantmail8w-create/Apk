package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyRewardTier
import com.example.data.model.GameCatalog
import com.example.data.model.PlayerProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicSurfaceElevated
import com.example.ui.theme.CosmicVoid
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DailyRewardScreen(
    profile: PlayerProfile?,
    nowMs: Long,
    isBusy: Boolean,
    onClaimDailyReward: () -> Unit,
    onOpenShop: () -> Unit
) {
    val lastClaimMs = profile?.lastDailyClaimAt?.toDate()?.time
    val elapsedMs = if (lastClaimMs != null) (nowMs - lastClaimMs).coerceAtLeast(0L) else GameCatalog.DAILY_COOLDOWN_MS
    val remainingMs = (GameCatalog.DAILY_COOLDOWN_MS - elapsedMs).coerceAtLeast(0L)
    val canClaim = profile != null && remainingMs == 0L && !isBusy

    val currentStreak = (profile?.dailyStreak ?: 0L).toInt()
    val nextDay = if (currentStreak >= 7 || currentStreak <= 0) 1 else currentStreak + 1

    val days = GameCatalog.dailyRewards.take(6)
    val jackpotDay = GameCatalog.dailyRewards.last()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
        ) {
            item(span = { GridItemSpan(2) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "DAILY CRYSTAL VAULT",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Streak Day $currentStreak of 7",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrismCyan
                        )
                    }
                    CoinPill(
                        coins = profile?.coins ?: 0L,
                        onClick = onOpenShop
                    )
                }
            }

            item(span = { GridItemSpan(2) }) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (canClaim) PrismGold else PrismCyan.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (canClaim) Icons.Rounded.CardGiftcard else Icons.Rounded.LockClock,
                                contentDescription = null,
                                tint = if (canClaim) PrismGold else PrismCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (canClaim) "Day $nextDay Reward Ready!" else "Next Reward Cooldown",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (canClaim) {
                                        "Claim +${GameCatalog.dailyRewards.first { it.day == nextDay }.coins} Coins now"
                                    } else {
                                        "Unlocks in ${formatDuration(remainingMs)}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }

                        Button(
                            onClick = onClaimDailyReward,
                            enabled = canClaim,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrismGold,
                                contentColor = CosmicVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("claim_daily_reward_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = CosmicVoid,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = if (canClaim) "Claim Daily Reward" else "Locked (${formatDuration(remainingMs)})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = PrismEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Protected by server-side timestamp rules (20h cooldown).",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            items(days, key = { it.day }) { tier ->
                val isClaimed = tier.day <= currentStreak && !canClaim || (canClaim && tier.day < nextDay)
                val isNext = canClaim && tier.day == nextDay
                DailyDayCard(
                    tier = tier,
                    claimed = isClaimed,
                    isTarget = isNext
                )
            }

            item(span = { GridItemSpan(2) }) {
                val jackpotClaimed = currentStreak == 7 && !canClaim
                val jackpotTarget = canClaim && nextDay == 7
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (jackpotTarget) PrismGold else PrismMagenta.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        PrismMagenta.copy(alpha = 0.14f),
                                        PrismGold.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DAY 7 GRAND JACKPOT",
                                style = MaterialTheme.typography.labelLarge,
                                color = PrismGold
                            )
                            Text(
                                text = "+%,d Coins".format(jackpotDay.coins),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                        }
                        if (jackpotClaimed) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Claimed",
                                tint = PrismEmerald,
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(PrismGold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = "Jackpot",
                                    tint = PrismGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyDayCard(
    tier: DailyRewardTier,
    claimed: Boolean,
    isTarget: Boolean
) {
    val border = when {
        isTarget -> PrismGold
        claimed -> PrismEmerald.copy(alpha = 0.7f)
        else -> CosmicCardBorder
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CosmicSurfaceElevated.copy(alpha = 0.88f))
            .border(if (isTarget) 1.5.dp else 1.dp, border, RoundedCornerShape(18.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = tier.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (isTarget) PrismGold else TextSecondary
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (claimed) PrismEmerald.copy(alpha = 0.18f) else PrismGold.copy(alpha = 0.16f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (claimed) Icons.Rounded.CheckCircle else Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = if (claimed) PrismEmerald else PrismGold
            )
        }
        Text(
            text = "+${tier.coins}",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = when {
                claimed -> "Claimed"
                isTarget -> "Ready!"
                else -> "Coins"
            },
            style = MaterialTheme.typography.labelSmall,
            color = when {
                claimed -> PrismEmerald
                isTarget -> PrismGold
                else -> TextSecondary
            }
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return "%02d:%02d:%02d".format(hrs, mins, secs)
}
