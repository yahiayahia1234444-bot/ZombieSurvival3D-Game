package com.example.data

import android.content.Context
import com.example.R
import com.example.game.model.OnlineRoom
import com.example.game.model.RoomEvent
import com.example.game.model.RoomPlayerState
import com.example.game.model.ZoneId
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OnlineRoomRepository(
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
            ?: throw IllegalStateException("Google Sign-In required for online multiplayer.")

    fun observeWaitingRooms(): Flow<List<OnlineRoom>> =
        db.collection("rooms")
            .whereEqualTo("status", "WAITING")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    OnlineRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "rooms")
                }
                throw error
            }

    fun observeRoom(roomId: String): Flow<OnlineRoom?> =
        db.collection("rooms").document(roomId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(
                    OnlineRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "rooms/$roomId")
                }
                throw error
            }

    fun observeRoomStates(roomId: String, uid: String): Flow<List<RoomPlayerState>> =
        db.collection("rooms").document(roomId).collection("states")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    RoomPlayerState::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "rooms/$roomId/states")
                }
                throw error
            }

    fun observeRoomEvents(roomId: String, uid: String): Flow<List<RoomEvent>> =
        db.collection("rooms").document(roomId).collection("events")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    RoomEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "rooms/$roomId/events")
                }
                throw error
            }

    suspend fun createRoom(
        hostName: String,
        mode: String,
        pvpFormat: String,
        stageNumber: Int,
        zone: ZoneId,
        maxPlayers: Int
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document()
            docPath = ref.path
            val safeName = hostName.trim().ifBlank { "Survivor" }.take(40)
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to safeName,
                "mode" to if (mode == "PVP") "PVP" else "COOP",
                "pvpFormat" to if (pvpFormat == "TEAM") "TEAM" else "SOLO",
                "stageNumber" to stageNumber.coerceIn(1, 100).toLong(),
                "zoneId" to zone.name,
                "status" to "WAITING",
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to safeName),
                "maxPlayers" to maxPlayers.coerceIn(2, 4).toLong(),
                "waveNumber" to 1L,
                "sharedScore" to 0L,
                "winnerUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(room: OnlineRoom, displayName: String): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            if (room.memberUids.contains(uid)) return Result.success(Unit)
            val safeName = displayName.trim().ifBlank { "Survivor" }.take(40)
            val nextMembers = (room.memberUids + uid).distinct().take(4)
            val nextNames = room.memberNames.toMutableMap().apply { put(uid, safeName) }
            db.collection("rooms").document(room.id)
                .update(
                    mapOf(
                        "memberUids" to nextMembers,
                        "memberNames" to nextNames,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(room: OnlineRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            if (room.memberUids.size <= 1 && room.hostId == uid) {
                db.collection("rooms").document(room.id).delete().await()
            } else {
                val nextMembers = room.memberUids.filterNot { it == uid }
                val nextNames = room.memberNames.filterKeys { it != uid }
                db.collection("rooms").document(room.id)
                    .update(
                        mapOf(
                            "memberUids" to nextMembers,
                            "memberNames" to nextNames,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startRoomMatch(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId)
                .update(
                    mapOf(
                        "status" to "PLAYING",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishRoomMatch(roomId: String, winnerUid: String, sharedScore: Long): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId)
                .update(
                    mapOf(
                        "status" to "FINISHED",
                        "winnerUid" to winnerUid.take(128),
                        "sharedScore" to sharedScore.coerceIn(0L, 10000000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPlayerState(room: OnlineRoom, state: RoomPlayerState): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "rooms/${room.id}/states/$uid"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "memberUids" to room.memberUids.take(4),
                "displayName" to state.displayName.take(40).ifBlank { "Survivor" },
                "gender" to state.gender,
                "selectedCharacter" to state.selectedCharacter.ifBlank {
                    if (state.gender == "GIRL") "SALMA_SURVIVOR" else "FARES_TACTICAL"
                },
                "equippedWeapon" to state.equippedWeapon,
                "team" to if (state.team == "B") "B" else "A",
                "x" to state.x.coerceIn(-490.0, 490.0),
                "y" to state.y.coerceIn(-40.0, 140.0),
                "z" to state.z.coerceIn(-490.0, 490.0),
                "yaw" to state.yaw.coerceIn(-700.0, 700.0),
                "hp" to state.hp.coerceIn(0L, 1000L),
                "maxHp" to state.maxHp.coerceIn(1L, 1000L),
                "score" to state.score.coerceIn(0L, 10000000L),
                "kills" to state.kills.coerceIn(0L, 100000L),
                "alive" to state.alive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(room.id)
                .collection("states").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendRoomEvent(room: OnlineRoom, kind: String, targetId: String, amount: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val ref = db.collection("rooms").document(room.id).collection("events").document()
        return try {
            val payload = mapOf(
                "senderId" to uid,
                "memberUids" to room.memberUids.take(4),
                "kind" to kind,
                "targetId" to targetId.take(128),
                "amount" to amount.coerceIn(0, 100000).toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }
}
