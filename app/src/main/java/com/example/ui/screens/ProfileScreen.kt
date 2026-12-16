package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AuthManager
import com.example.data.model.PlayerProfile
import com.example.ui.components.GlassCard
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicVoid
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser

@Composable
fun ProfileScreen(
    firebaseUser: FirebaseUser,
    profile: PlayerProfile?,
    isBusy: Boolean,
    onUpdateIdentity: (username: String, email: String) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var supportNote by remember { mutableStateOf<String?>(null) }
    var usernameInput by remember { mutableStateOf(profile?.displayName ?: firebaseUser.displayName ?: "") }
    var emailInput by remember { mutableStateOf(profile?.email ?: firebaseUser.email ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile?.displayName, profile?.email) {
        if (!profile?.displayName.isNullOrBlank()) usernameInput = profile!!.displayName
        if (!profile?.email.isNullOrBlank()) emailInput = profile!!.email
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "PLAYER PROFILE",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )

            // Account Identity Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = PrismCyan.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(2.dp, PrismCyan, CircleShape)
                            .background(CosmicVoid),
                        contentAlignment = Alignment.Center
                    ) {
                        val photo = firebaseUser.photoUrl?.toString() ?: profile?.photoUrl
                        if (!photo.isNullOrBlank()) {
                            AsyncImage(
                                model = photo,
                                contentDescription = "Google Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Player Avatar",
                                tint = PrismCyan,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = profile?.displayName ?: firebaseUser.displayName ?: "Prism Player",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = PrismEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = profile?.email ?: firebaseUser.email ?: "Verified Google Account",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrismCyan
                            )
                        }
                        Text(
                            text = "UID: ${firebaseUser.uid.take(12)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Username & Email Registration / Update Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = PrismMagenta.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = PrismMagenta
                        )
                        Text(
                            text = "USERNAME & EMAIL PROFILE",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = {
                            usernameInput = it
                            validationError = null
                        },
                        label = { Text("Player Username") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrismCyan,
                            unfocusedBorderColor = CosmicCardBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = PrismCyan,
                            unfocusedLabelColor = TextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_username_input")
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = {
                            emailInput = it
                            validationError = null
                        },
                        label = { Text("Account / Contact Email") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrismCyan,
                            unfocusedBorderColor = CosmicCardBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = PrismCyan,
                            unfocusedLabelColor = TextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_email_input")
                    )
                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrismCoral
                        )
                    }
                    Button(
                        onClick = {
                            val cleanName = usernameInput.trim()
                            val cleanEmail = emailInput.trim()
                            when {
                                cleanName.length !in 1..50 -> {
                                    validationError = "Username must be 1 to 50 characters."
                                }
                                cleanEmail.length !in 3..120 || !cleanEmail.contains("@") -> {
                                    validationError = "Please enter a valid email address."
                                }
                                else -> {
                                    validationError = null
                                    onUpdateIdentity(cleanName, cleanEmail)
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismCyan,
                            contentColor = CosmicVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_username_email_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = CosmicVoid,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save Username & Email", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Lifetime Stats Grid
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "LIFETIME STATS",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrismGold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMetric("High Score", "%,d".format(profile?.highScore ?: 0L))
                        StatMetric("Coins", "%,d".format(profile?.coins ?: 0L))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMetric("Games Played", "%,d".format(profile?.gamesPlayed ?: 0L))
                        StatMetric("Lines Cleared", "%,d".format(profile?.linesCleared ?: 0L))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMetric("Best Combo", "x${profile?.bestCombo ?: 0L}")
                        StatMetric("Daily Streak", "${profile?.dailyStreak ?: 0L} / 7")
                    }
                }
            }

            // Security Architecture Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = PrismEmerald.copy(alpha = 0.5f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = PrismEmerald
                        )
                        Text(
                            text = "ACTIVE SECURITY PROTECTIONS",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "• Mandatory Google Sign-In OAuth gate via Jetpack Credential Manager\n" +
                            "• Strict zero-trust Firestore rules isolating your wallet & email\n" +
                            "• SHA-256 purchase token deduplication for Google Play Billing\n" +
                            "• Server-timestamp 20h daily reward lock & bounded match syncs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Email Support Action
            OutlinedButton(
                onClick = {
                    val supportEmail = context.getString(R.string.support_email)
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:$supportEmail")
                        putExtra(Intent.EXTRA_SUBJECT, "Prism Block Support - ${firebaseUser.email.orEmpty()}")
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Account UID: ${firebaseUser.uid}\nEmail: ${firebaseUser.email.orEmpty()}\n\nDescribe your issue:\n"
                        )
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        supportNote = "No email app found. Reach support at $supportEmail"
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_email_support_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = null,
                    tint = PrismMagenta,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stringResource(R.string.contact_email_support)} (${stringResource(R.string.support_email)})",
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (supportNote != null) {
                Text(
                    text = supportNote.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PrismGold
                )
            }

            Button(
                onClick = {
                    AuthManager.signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = onSignedOut
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrismCoral.copy(alpha = 0.2f),
                    contentColor = PrismCoral
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
    }
}
