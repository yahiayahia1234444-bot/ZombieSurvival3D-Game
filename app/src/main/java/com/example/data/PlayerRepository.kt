package com.example.data

import android.content.Context
import com.example.R
import com.example.game.model.PlayerProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PlayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val path = "players/$userId"
        emitAll(
            db.collection("players").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        PlayerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(userId: String, defaultName: String): Result<PlayerProfile> {
        val path = "players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val ref = db.collection("players").document(userId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    PlayerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val safeName = defaultName.trim().ifBlank { "Survivor" }.take(40)
            val starter = PlayerProfile(
                userId = uid,
                displayName = safeName
            )
            val payload = toCreatePayload(starter)
            ref.set(payload).await()
            Result.success(starter.copy(id = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(profile: PlayerProfile): Result<Unit> {
        val path = "players/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Refusing cross-user profile write" }
            val ref = db.collection("players").document(uid)
            val payload = toUpdatePayload(profile)
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun toCreatePayload(p: PlayerProfile): Map<String, Any> = mapOf(
        "userId" to p.userId,
        "displayName" to p.displayName.take(40).ifBlank { "Survivor" },
        "selectedGender" to p.selectedGender,
        "selectedCharacter" to p.selectedCharacter,
        "cash" to p.cash.coerceIn(0L, 99999999L),
        "gems" to p.gems.coerceIn(0L, 9999999L),
        "highestStage" to p.highestStage.coerceIn(1L, 100L),
        "clearedStages" to p.clearedStages.distinct().take(100),
        "bossDefeatedStages" to p.bossDefeatedStages.distinct().take(25),
        "ownedWeapons" to p.ownedWeapons.distinct().take(12).ifEmpty { listOf("RED9") },
        "equippedWeapon" to p.equippedWeapon,
        "weaponUpgrades" to p.weaponUpgrades,
        "backpackTier" to p.backpackTier.coerceIn(1L, 4L),
        "medkits" to p.medkits.coerceIn(0L, 500L),
        "grenades" to p.grenades.coerceIn(0L, 500L),
        "ammoReserve" to p.ammoReserve,
        "scrap" to p.scrap.coerceIn(0L, 9999L),
        "gunpowder" to p.gunpowder.coerceIn(0L, 9999L),
        "herbs" to p.herbs.coerceIn(0L, 9999L),
        "electronics" to p.electronics.coerceIn(0L, 9999L),
        "rareParts" to p.rareParts.coerceIn(0L, 9999L),
        "treasures" to p.treasures,
        "achievements" to p.achievements.distinct().take(50),
        "dailyStreak" to p.dailyStreak.coerceIn(0L, 3650L),
        "lastDailyClaimDay" to p.lastDailyClaimDay.coerceAtLeast(0L),
        "totalKills" to p.totalKills.coerceIn(0L, 10000000L),
        "bossesDefeated" to p.bossesDefeated.coerceIn(0L, 100000L),
        "pvpWins" to p.pvpWins.coerceIn(0L, 100000L),
        "pvpScore" to p.pvpScore.coerceIn(0L, 10000000L),
        "graphicsQuality" to p.graphicsQuality,
        "soundEnabled" to p.soundEnabled,
        "vibrationEnabled" to p.vibrationEnabled,
        "language" to p.language,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun toUpdatePayload(p: PlayerProfile): Map<String, Any> = mapOf(
        "displayName" to p.displayName.take(40).ifBlank { "Survivor" },
        "selectedGender" to p.selectedGender,
        "selectedCharacter" to p.selectedCharacter,
        "cash" to p.cash.coerceIn(0L, 99999999L),
        "gems" to p.gems.coerceIn(0L, 9999999L),
        "highestStage" to p.highestStage.coerceIn(1L, 100L),
        "clearedStages" to p.clearedStages.distinct().take(100),
        "bossDefeatedStages" to p.bossDefeatedStages.distinct().take(25),
        "ownedWeapons" to p.ownedWeapons.distinct().take(12).ifEmpty { listOf("RED9") },
        "equippedWeapon" to p.equippedWeapon,
        "weaponUpgrades" to p.weaponUpgrades,
        "backpackTier" to p.backpackTier.coerceIn(1L, 4L),
        "medkits" to p.medkits.coerceIn(0L, 500L),
        "grenades" to p.grenades.coerceIn(0L, 500L),
        "ammoReserve" to p.ammoReserve,
        "scrap" to p.scrap.coerceIn(0L, 9999L),
        "gunpowder" to p.gunpowder.coerceIn(0L, 9999L),
        "herbs" to p.herbs.coerceIn(0L, 9999L),
        "electronics" to p.electronics.coerceIn(0L, 9999L),
        "rareParts" to p.rareParts.coerceIn(0L, 9999L),
        "treasures" to p.treasures,
        "achievements" to p.achievements.distinct().take(50),
        "dailyStreak" to p.dailyStreak.coerceIn(0L, 3650L),
        "lastDailyClaimDay" to p.lastDailyClaimDay.coerceAtLeast(0L),
        "totalKills" to p.totalKills.coerceIn(0L, 10000000L),
        "bossesDefeated" to p.bossesDefeated.coerceIn(0L, 100000L),
        "pvpWins" to p.pvpWins.coerceIn(0L, 100000L),
        "pvpScore" to p.pvpScore.coerceIn(0L, 10000000L),
        "graphicsQuality" to p.graphicsQuality,
        "soundEnabled" to p.soundEnabled,
        "vibrationEnabled" to p.vibrationEnabled,
        "language" to p.language,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
