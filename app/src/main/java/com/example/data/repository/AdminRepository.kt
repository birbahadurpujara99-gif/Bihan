package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AdminSettings
import com.example.data.model.Post
import com.example.data.model.ReportItem
import com.example.data.model.UserProfile
import com.example.data.model.VerificationRequest
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        const val SUPER_ADMIN_EMAIL = "birbahadurpujara99@gmail.com"
        const val OFFICIAL_BIHAN_UID = "bihan_official"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Authentication required")
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private fun <T> Flow<T>.wrapErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    fun observePlatformSettings(): Flow<AdminSettings?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("adminSettings").document("platform")
                .snapshots()
                .map { it.toObject(AdminSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(uid, OperationType.GET, "adminSettings/platform")
        )
    }

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "users")
        )
    }

    fun observeAllPostsAdmin(): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "posts")
        )
    }

    fun observeAllReportsAdmin(): Flow<List<ReportItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReportItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "reports")
        )
    }

    fun observeAllVerificationRequestsAdmin(): Flow<List<VerificationRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("verificationRequests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "verificationRequests")
        )
    }

    suspend fun reviewVerificationRequest(
        targetUserId: String,
        approve: Boolean,
        reviewNote: String
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val batch = db.batch()
        batch.update(
            db.collection("verificationRequests").document(targetUserId),
            mapOf(
                "status" to if (approve) "APPROVED" else "REJECTED",
                "reviewedBy" to adminUid,
                "reviewNote" to reviewNote.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("users").document(targetUserId),
            mapOf(
                "verified" to approve,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val notifRef = db.collection("notifications").document()
        batch.set(
            notifRef,
            mapOf(
                "recipientId" to targetUserId,
                "actorId" to adminUid,
                "actorName" to "BIHAN Verification",
                "type" to "VERIFICATION",
                "title" to if (approve) "Blue Badge Approved!" else "Verification Update",
                "body" to if (approve) "Congratulations! Your BIHAN profile is now verified." else "Verification not approved: ${reviewNote.ifBlank { "Please review guidelines" }}",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "verificationRequests/$targetUserId")
        Result.failure(e)
    }

    suspend fun setUserSuspended(targetUserId: String, suspended: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("users").document(targetUserId)
            .update(mapOf("suspended" to suspended, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
        Result.failure(e)
    }

    suspend fun setUserVerifiedBadge(targetUserId: String, verified: Boolean, official: Boolean? = null): Result<Unit> = try {
        requireUserId()
        val updates = mutableMapOf<String, Any?>(
            "verified" to verified,
            "official" to official,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        db.collection("users").document(targetUserId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
        Result.failure(e)
    }

    suspend fun setPostRemoved(postId: String, removed: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(postId)
            .update(mapOf("removed" to removed, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun resolveReport(reportId: String, status: String): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("reports").document(reportId)
            .update(
                mapOf(
                    "status" to status,
                    "reviewedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
        Result.failure(e)
    }

    suspend fun ensureOfficialBihanAccount(): Result<Unit> = try {
        requireUserId()
        val officialRef = db.collection("users").document(OFFICIAL_BIHAN_UID)
        val snap = officialRef.get().await()
        if (!snap.exists()) {
            officialRef.set(
                mapOf(
                    "userId" to OFFICIAL_BIHAN_UID,
                    "displayName" to "BIHAN Official",
                    "username" to "bihan",
                    "bio" to "Official BIHAN (बिहान) account — Connecting People, Connecting the World. Created by BIR PUJARA.",
                    "location" to "Global HQ",
                    "verified" to true,
                    "official" to true,
                    "privateAccount" to false,
                    "suspended" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            officialRef.update(
                mapOf(
                    "verified" to true,
                    "official" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$OFFICIAL_BIHAN_UID")
        Result.failure(e)
    }

    suspend fun savePlatformSettings(
        platformName: String,
        tagline: String,
        maintenanceMode: Boolean,
        allowNewRegistrations: Boolean,
        allowMediaUploads: Boolean,
        featuredNotice: String?
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val payload = mutableMapOf<String, Any?>(
            "platformName" to platformName.trim().ifBlank { "BIHAN" }.take(60),
            "tagline" to tagline.trim().take(200),
            "maintenanceMode" to maintenanceMode,
            "allowNewRegistrations" to allowNewRegistrations,
            "allowMediaUploads" to allowMediaUploads,
            "featuredNotice" to featuredNotice?.trim()?.take(400)?.ifBlank { null },
            "officialAccountUid" to OFFICIAL_BIHAN_UID,
            "updatedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("adminSettings").document("platform").set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "adminSettings/platform")
        Result.failure(e)
    }
}
