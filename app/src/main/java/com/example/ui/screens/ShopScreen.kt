package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.ProductDetails
import com.example.data.BillingConnectionState
import com.example.data.findActivity
import com.example.data.model.CoinPack
import com.example.data.model.GameCatalog
import com.example.data.model.PlayerProfile
import com.example.data.model.PurchaseRecord
import com.example.data.model.UiState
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
fun ShopScreen(
    profile: PlayerProfile?,
    billingState: BillingConnectionState,
    playProducts: Map<String, ProductDetails>,
    purchasesState: UiState<List<PurchaseRecord>>,
    onBuyPack: (Activity, CoinPack) -> Unit,
    onRetryBilling: () -> Unit
) {
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            text = "CRYSTAL SHOP",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Google Play In-App Billing",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrismCyan
                        )
                    }
                    CoinPill(
                        coins = profile?.coins ?: 0L,
                        onClick = {}
                    )
                }
            }

            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = when (billingState) {
                        BillingConnectionState.Connected -> PrismEmerald.copy(alpha = 0.6f)
                        BillingConnectionState.Connecting -> PrismCyan.copy(alpha = 0.5f)
                        is BillingConnectionState.Unavailable -> PrismGold.copy(alpha = 0.6f)
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = PrismEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = when (billingState) {
                                    BillingConnectionState.Connected -> {
                                        if (playProducts.isNotEmpty()) {
                                            "Google Play Billing Connected (${playProducts.size}/10 live)"
                                        } else {
                                            "Play Billing Connected • Configure 10 SKUs in Play Console"
                                        }
                                    }
                                    BillingConnectionState.Connecting -> "Connecting to Google Play Billing..."
                                    is BillingConnectionState.Unavailable -> "Google Play Store Unavailable"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "Every transaction is bound to your Google UID and stored as a SHA-256 token-hashed receipt to prevent replay attacks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        if (billingState is BillingConnectionState.Unavailable || playProducts.isEmpty()) {
                            OutlinedButton(
                                onClick = onRetryBilling,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("retry_billing_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = PrismCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh Play Catalog", color = PrismCyan)
                            }
                        }
                    }
                }
            }

            items(GameCatalog.coinPacks, key = { it.productId }) { pack ->
                val liveDetails = playProducts[pack.productId]
                val livePrice = liveDetails?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                    ?: liveDetails?.oneTimePurchaseOfferDetails?.formattedPrice
                val displayPrice = livePrice ?: pack.priceTierUsd
                val isPopularOrBest = pack.badge == "POPULAR" || pack.badge == "BEST VALUE"

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isPopularOrBest) PrismGold else CosmicCardBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(PrismGold.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = pack.title,
                                    tint = PrismGold,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "%,d Coins".format(pack.coins),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary
                                    )
                                    if (pack.badge != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isPopularOrBest) PrismMagenta.copy(alpha = 0.25f)
                                                    else PrismCyan.copy(alpha = 0.2f)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = pack.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPopularOrBest) PrismMagenta else PrismCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${pack.title} • ${pack.subtitle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "SKU: ${pack.productId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary.copy(alpha = 0.7f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Button(
                            onClick = {
                                val activity = context.findActivity()
                                if (activity != null) {
                                    onBuyPack(activity, pack)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPopularOrBest) PrismGold else PrismCyan,
                                contentColor = CosmicVoid
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("buy_pack_${pack.productId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingBag,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = displayPrice,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = PrismCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "VERIFIED PURCHASE LEDGER",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
            }

            when (purchasesState) {
                is UiState.Loading -> {
                    item {
                        Text(
                            text = "Loading purchase ledger...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = purchasesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                is UiState.Success -> {
                    if (purchasesState.data.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CosmicSurfaceElevated.copy(alpha = 0.6f))
                                    .border(1.dp, CosmicCardBorder, RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "No verified Google Play purchases yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        items(purchasesState.data, key = { it.id }) { record ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CosmicSurfaceElevated)
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = PrismEmerald
                                    )
                                    Column {
                                        Text(
                                            text = "+%,d Coins (${record.priceTierUsd})".format(record.coinsGranted),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Order: ${record.orderId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
