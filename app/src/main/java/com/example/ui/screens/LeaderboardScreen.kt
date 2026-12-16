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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.LeaderboardEntry
import com.example.data.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicSurfaceElevated
import com.example.ui.theme.CosmicVoid
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LeaderboardScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        when (leaderboardState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrismCyan)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(borderColor = PrismCoral) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Leaderboard Unavailable",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = leaderboardState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            is UiState.Success -> {
                val entries = leaderboardState.data
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "GLOBAL LEADERBOARD",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Top 50 Verified Crystal Masters",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PrismCyan
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Leaderboard Trophy",
                                tint = PrismGold,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    if (entries.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = PrismGold,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = "No scores posted yet",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Finish a match on the Play tab to claim #1 on the global board!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        if (entries.size >= 3) {
                            item {
                                TopThreePodium(entries.take(3))
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        itemsIndexed(entries, key = { _, item -> item.userId }) { index, entry ->
                            val rank = index + 1
                            val isMe = entry.userId == currentUserId
                            LeaderboardRow(
                                rank = rank,
                                entry = entry,
                                isMe = isMe
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopThreePodium(top3: List<LeaderboardEntry>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        PodiumSlot(
            rank = 2,
            entry = top3[1],
            accent = Color(0xFFD0D8E8),
            modifier = Modifier.weight(1f)
        )
        PodiumSlot(
            rank = 1,
            entry = top3[0],
            accent = PrismGold,
            modifier = Modifier.weight(1.1f),
            elevated = true
        )
        PodiumSlot(
            rank = 3,
            entry = top3[2],
            accent = Color(0xFFE08D55),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PodiumSlot(
    rank: Int,
    entry: LeaderboardEntry,
    accent: Color,
    modifier: Modifier = Modifier,
    elevated: Boolean = false
) {
    GlassCard(
        modifier = modifier,
        borderColor = accent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (elevated) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (elevated) 52.dp else 44.dp)
                    .clip(CircleShape)
                    .border(2.dp, accent, CircleShape)
                    .background(CosmicSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (!entry.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = entry.photoUrl,
                        contentDescription = entry.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = entry.displayName,
                        tint = accent
                    )
                }
            }
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "%,d".format(entry.highScore),
                style = MaterialTheme.typography.labelMedium,
                color = PrismCyan
            )
        }
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    isMe: Boolean
) {
    val rankColor = when (rank) {
        1 -> PrismGold
        2 -> Color(0xFFD0D8E8)
        3 -> Color(0xFFE08D55)
        else -> TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isMe) PrismCyan.copy(alpha = 0.14f) else CosmicSurfaceElevated.copy(alpha = 0.85f)
            )
            .border(
                width = if (isMe) 1.5.dp else 1.dp,
                color = if (isMe) PrismCyan else CosmicCardBorder.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.titleMedium,
                color = rankColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(34.dp)
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CosmicVoid),
                contentAlignment = Alignment.Center
            ) {
                if (!entry.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = entry.photoUrl,
                        contentDescription = entry.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = entry.displayName,
                        tint = PrismMagenta
                    )
                }
            }
            Column {
                Text(
                    text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Lines: ${entry.linesCleared}  •  Max Combo: x${entry.bestCombo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
        Text(
            text = "%,d".format(entry.highScore),
            style = MaterialTheme.typography.titleLarge,
            color = PrismGold
        )
    }
}
