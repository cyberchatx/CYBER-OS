package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class UpdateReleaseModel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val version: String = "",
    val title: String = "",
    val summary: String = "",
    val cycleIndex: Long = 1L,
    val newAppsCount: Long = 0L,
    val patchesCount: Long = 0L,
    val applied: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityScanModel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val riskLevel: String = "NIEDRIG",
    val score: Long = 0L,
    val headline: String = "",
    val reportText: String = "",
    val findingsCount: Long = 0L,
    val patched: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InboxMessageModel(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderPublicKeyBase64: String = "",
    val senderFingerprint: String = "",
    val cipherTextBase64: String = "",
    val ivBase64: String = "",
    val algorithm: String = "ECDH-P256 + AES-256-GCM",
    val burnAfterSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

class FirebaseUpdatesRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Bitte zuerst mit Google anmelden, um Firebase-Updates zu synchronisieren.")
    }

    fun observeReleases(): Flow<List<UpdateReleaseModel>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/update_releases"
        emitAll(
            db.collection("users").document(uid).collection("update_releases")
                .orderBy("cycleIndex", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UpdateReleaseModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSecurityScans(): Flow<List<SecurityScanModel>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/security_scans"
        emitAll(
            db.collection("users").document(uid).collection("security_scans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SecurityScanModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveRelease(
        version: String,
        title: String,
        summary: String,
        cycleIndex: Int,
        newAppsCount: Int,
        patchesCount: Int,
        applied: Boolean = false
    ): Result<String> {
        val docId = "rel_${cycleIndex}_${UUID.randomUUID().toString().take(6)}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/update_releases/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("update_releases").document(docId)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "version" to version.take(32).ifBlank { "4.3.0" },
                "title" to title.take(120).ifBlank { "Cyber OS 30-Tage-Update" },
                "summary" to summary.take(1500).ifBlank { "Neue Sicherheits-Patches und Apps." },
                "cycleIndex" to cycleIndex.coerceIn(1, 1000).toLong(),
                "newAppsCount" to newAppsCount.coerceIn(0, 100).toLong(),
                "patchesCount" to patchesCount.coerceIn(0, 200).toLong(),
                "applied" to applied,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markReleaseApplied(releaseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/update_releases/$releaseId"
        return try {
            val uid = requireUserId()
            require(releaseId.isNotBlank()) { "Release ID darf nicht leer sein." }
            val ref = db.collection("users").document(uid).collection("update_releases").document(releaseId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "applied" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSecurityScan(
        riskLevel: String,
        score: Int,
        headline: String,
        reportText: String,
        findingsCount: Int
    ): Result<String> {
        val docId = "scan_${UUID.randomUUID().toString().take(8)}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/security_scans/$docId"
        return try {
            val uid = requireUserId()
            val validRisk = when (riskLevel.uppercase()) {
                "KRITISCH", "HOCH", "MITTEL", "NIEDRIG" -> riskLevel.uppercase()
                else -> "MITTEL"
            }
            val ref = db.collection("users").document(uid).collection("security_scans").document(docId)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "riskLevel" to validRisk,
                "score" to score.coerceIn(0, 100).toLong(),
                "headline" to headline.take(140).ifBlank { "KI-Sicherheitsprüfung" },
                "reportText" to reportText.take(4000).ifBlank { "Systemkonfiguration analysiert." },
                "findingsCount" to findingsCount.coerceIn(0, 100).toLong(),
                "patched" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markScanPatched(scanId: String, newScore: Int): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/security_scans/$scanId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("security_scans").document(scanId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "patched" to true,
                    "score" to newScore.coerceIn(0, 100).toLong(),
                    "riskLevel" to "NIEDRIG",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Real End-to-End Encrypted Cloud Inbox Relay ---

    fun observeInboxMessages(): Flow<List<InboxMessageModel>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/inbox"
        emitAll(
            db.collection("users").document(uid).collection("inbox")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        InboxMessageModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendEncryptedInboxMessage(
        recipientUid: String,
        senderName: String,
        senderPublicKeyBase64: String,
        senderFingerprint: String,
        cipherTextBase64: String,
        ivBase64: String,
        algorithm: String,
        burnAfterSeconds: Int
    ): Result<String> {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docPath = "users/$recipientUid/inbox/$msgId"
        return try {
            val uid = requireUserId()
            require(recipientUid.isNotBlank()) { "Empfänger-UID fehlt." }
            val ref = db.collection("users").document(recipientUid).collection("inbox").document(msgId)
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.take(80).ifBlank { "Cyber-Kontakt" },
                "senderPublicKeyBase64" to senderPublicKeyBase64,
                "senderFingerprint" to senderFingerprint.take(64),
                "cipherTextBase64" to cipherTextBase64,
                "ivBase64" to ivBase64,
                "algorithm" to algorithm.take(64),
                "burnAfterSeconds" to burnAfterSeconds.coerceIn(0, 86_400).toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInboxMessage(msgId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inbox/$msgId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("inbox").document(msgId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
