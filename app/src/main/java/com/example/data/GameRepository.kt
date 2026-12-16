package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.CoinPack
import com.example.data.model.GameCatalog
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PlayerProfile
import com.example.data.model.PurchaseRecord
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PlayerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("highScore", 0L)
                .orderBy("highScore", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePurchases(userId: String): Flow<List<PurchaseRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user purchase observation" }
        val path = "users/$uid/purchases"
        emitAll(
            db.collection("users").document(uid).collection("purchases")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PurchaseRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensurePlayerProfile(user: FirebaseUser): Result<Unit> {
        val docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated user mismatch" }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()

            val safeName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Prism Player").take(50)
            val safeEmail = (user.email?.takeIf { it.length >= 3 }
                ?: "user_$uid@google.user").take(120)
            val safePhoto = user.photoUrl?.toString()?.take(500)

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "coins" to GameCatalog.STARTER_COINS,
                    "highScore" to 0L,
                    "gamesPlayed" to 0L,
                    "linesCleared" to 0L,
                    "bestCombo" to 0L,
                    "dailyStreak" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(payload).await()
            } else {
                val existingName = snap.getString("displayName")
                val existingEmail = snap.getString("email")
                val updatePayload = mapOf(
                    "displayName" to (existingName?.takeIf { it.isNotBlank() } ?: safeName),
                    "email" to (existingEmail?.takeIf { it.length >= 3 } ?: safeEmail),
                    "photoUrl" to safePhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileIdentity(
        userId: String,
        username: String,
        email: String
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile update" }

            val cleanName = username.trim()
            val cleanEmail = email.trim()
            require(cleanName.length in 1..50) { "Username must be between 1 and 50 characters." }
            require(cleanEmail.length in 3..120 && cleanEmail.contains("@")) {
                "Please enter a valid email address."
            }

            val userRef = db.collection("users").document(uid)
            val leaderRef = db.collection("leaderboard").document(uid)

            db.runTransaction { tx ->
                val leaderSnap = tx.get(leaderRef)
                tx.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (leaderSnap.exists()) {
                    tx.update(
                        leaderRef,
                        mapOf(
                            "displayName" to cleanName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncGameProgress(
        userId: String,
        runScore: Long,
        linesClearedDelta: Long,
        maxComboInRun: Long,
        coinsEarned: Long
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user progress sync" }

            val boundedCoins = coinsEarned.coerceIn(0L, 500L)
            val safeScore = runScore.coerceIn(0L, 100_000_000L)
            val safeLines = linesClearedDelta.coerceIn(0L, 10_000L)
            val safeCombo = maxComboInRun.coerceIn(0L, 1_000L)

            val userRef = db.collection("users").document(uid)
            val leaderRef = db.collection("leaderboard").document(uid)

            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val leaderSnap = tx.get(leaderRef)

                val prevHigh = userSnap.getLong("highScore") ?: 0L
                val prevGames = userSnap.getLong("gamesPlayed") ?: 0L
                val prevLines = userSnap.getLong("linesCleared") ?: 0L
                val prevBestCombo = userSnap.getLong("bestCombo") ?: 0L
                val prevCoins = userSnap.getLong("coins") ?: 0L

                val newHigh = maxOf(prevHigh, safeScore)
                val newLines = prevLines + safeLines
                val newBestCombo = maxOf(prevBestCombo, safeCombo)
                val newCoins = (prevCoins + boundedCoins).coerceAtMost(10_000_000L)

                tx.update(
                    userRef,
                    mapOf(
                        "highScore" to newHigh,
                        "gamesPlayed" to (prevGames + 1L),
                        "linesCleared" to newLines,
                        "bestCombo" to newBestCombo,
                        "coins" to newCoins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val displayName = (userSnap.getString("displayName") ?: "Prism Player").take(50)
                val photoUrl = userSnap.getString("photoUrl")?.take(500)

                if (!leaderSnap.exists()) {
                    val leaderPayload = mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "photoUrl" to photoUrl,
                        "highScore" to newHigh,
                        "bestCombo" to newBestCombo,
                        "linesCleared" to newLines,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    tx.set(leaderRef, leaderPayload)
                } else {
                    val existingLeaderHigh = leaderSnap.getLong("highScore") ?: 0L
                    val existingLeaderCombo = leaderSnap.getLong("bestCombo") ?: 0L
                    val existingLeaderLines = leaderSnap.getLong("linesCleared") ?: 0L

                    val leaderUpdate = mapOf(
                        "displayName" to displayName,
                        "photoUrl" to photoUrl,
                        "highScore" to maxOf(existingLeaderHigh, newHigh),
                        "bestCombo" to maxOf(existingLeaderCombo, newBestCombo),
                        "linesCleared" to maxOf(existingLeaderLines, newLines),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    tx.update(leaderRef, leaderUpdate)
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun spendCoins(userId: String, amount: Long): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user spend" }
            require(amount > 0L) { "Spend amount must be positive" }

            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentCoins = snap.getLong("coins") ?: 0L
                if (currentCoins < amount) {
                    throw IllegalStateException("Not enough coins ($currentCoins < $amount)")
                }
                tx.update(
                    userRef,
                    mapOf(
                        "coins" to (currentCoins - amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimDailyReward(userId: String): Result<Long> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user daily claim" }

            val userRef = db.collection("users").document(uid)
            val grantedCoins = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val lastClaim = snap.getTimestamp("lastDailyClaimAt")
                if (lastClaim != null) {
                    val elapsedMs = Timestamp.now().toDate().time - lastClaim.toDate().time
                    if (elapsedMs < GameCatalog.DAILY_COOLDOWN_MS) {
                        val remainingHrs = ((GameCatalog.DAILY_COOLDOWN_MS - elapsedMs) / 3_600_000L) + 1L
                        throw IllegalStateException("Next daily reward unlocks in ~${remainingHrs}h")
                    }
                }
                val currentStreak = (snap.getLong("dailyStreak") ?: 0L).toInt()
                val nextDay = if (currentStreak >= 7 || currentStreak <= 0) 1 else currentStreak + 1
                val rewardCoins = GameCatalog.dailyRewards
                    .firstOrNull { it.day == nextDay }?.coins ?: 100L
                val currentCoins = snap.getLong("coins") ?: 0L

                tx.update(
                    userRef,
                    mapOf(
                        "coins" to (currentCoins + rewardCoins).coerceAtMost(10_000_000L),
                        "dailyStreak" to nextDay.toLong(),
                        "lastDailyClaimAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                rewardCoins
            }.await()

            Result.success(grantedCoins)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordVerifiedPlayPurchase(
        userId: String,
        pack: CoinPack,
        orderId: String,
        purchaseToken: String
    ): Result<Boolean> {
        val tokenHash = sha256Hex(purchaseToken)
        val purchaseDocId = "tok_${tokenHash.take(40)}"
        val docPath = "users/$userId/purchases/$purchaseDocId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user purchase credit" }

            val userRef = db.collection("users").document(uid)
            val purchaseRef = userRef.collection("purchases").document(purchaseDocId)

            val newlyCredited = db.runTransaction { tx ->
                val existingPurchase = tx.get(purchaseRef)
                if (existingPurchase.exists()) {
                    false
                } else {
                    val userSnap = tx.get(userRef)
                    val currentCoins = userSnap.getLong("coins") ?: 0L
                    tx.set(
                        purchaseRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to pack.productId,
                            "orderId" to orderId.ifBlank { "PLAY_ORDER" }.take(128),
                            "purchaseTokenHash" to tokenHash,
                            "coinsGranted" to pack.coins,
                            "priceTierUsd" to pack.priceTierUsd,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        userRef,
                        mapOf(
                            "coins" to (currentCoins + pack.coins).coerceAtMost(10_000_000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                }
            }.await()

            Result.success(newlyCredited)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
