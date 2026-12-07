package com.example.data.repository

import android.util.Log
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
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

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val bihanRepository: BihanRepository
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before messaging.")
    }

    fun conversationIdFor(uidA: String, uidB: String): String =
        if (uidA < uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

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

    fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "conversations")
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snap -> snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(uid, OperationType.GET, "conversations/$conversationId")
        )
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("messages")
                .whereEqualTo("conversationId", conversationId)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "messages")
        )
    }

    fun observeCalls(): Flow<List<CallRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(uid, OperationType.LIST, "calls")
        )
    }

    suspend fun getOrCreateConversation(me: UserProfile, peer: UserProfile): Result<String> = try {
        val uid = requireUserId()
        check(uid == me.userId)
        val convId = conversationIdFor(me.userId, peer.userId)
        val convRef = db.collection("conversations").document(convId)
        val snap = convRef.get().await()
        if (!snap.exists()) {
            val participants = listOf(me.userId, peer.userId).sorted()
            val names = mapOf(me.userId to me.displayName, peer.userId to peer.displayName)
            val avatars = buildMap {
                me.avatarUrl?.let { put(me.userId, it) }
                peer.avatarUrl?.let { put(peer.userId, it) }
            }
            convRef.set(
                mapOf(
                    "participantIds" to participants,
                    "participantNames" to names,
                    "participantAvatars" to avatars,
                    "lastMessageText" to "",
                    "lastMessageType" to MessageType.TEXT.name,
                    "lastMessageSenderId" to uid,
                    "typingUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(convId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "conversations")
        Result.failure(e)
    }

    suspend fun sendMessage(
        me: UserProfile,
        peer: UserProfile,
        messageType: MessageType,
        text: String,
        mediaUrl: String? = null,
        audioDurationSec: Long? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val convId = conversationIdFor(me.userId, peer.userId)
        val convRef = db.collection("conversations").document(convId)
        val convSnap = convRef.get().await()
        val participants = listOf(me.userId, peer.userId).sorted()
        val cleanText = text.trim().take(2000)
        val previewText = when (messageType) {
            MessageType.TEXT -> cleanText
            MessageType.PHOTO -> "Photo"
            MessageType.VIDEO -> "Video"
            MessageType.AUDIO -> "Audio clip"
            MessageType.VOICE -> "Voice message (${audioDurationSec ?: 0}s)"
        }.take(500)

        if (!convSnap.exists()) {
            val names = mapOf(me.userId to me.displayName, peer.userId to peer.displayName)
            val avatars = buildMap {
                me.avatarUrl?.let { put(me.userId, it) }
                peer.avatarUrl?.let { put(peer.userId, it) }
            }
            convRef.set(
                mapOf(
                    "participantIds" to participants,
                    "participantNames" to names,
                    "participantAvatars" to avatars,
                    "lastMessageText" to previewText,
                    "lastMessageType" to messageType.name,
                    "lastMessageSenderId" to uid,
                    "typingUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            convRef.update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to messageType.name,
                    "lastMessageSenderId" to uid,
                    "typingUids" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val msgRef = db.collection("messages").document()
        val msgPayload = mutableMapOf<String, Any?>(
            "conversationId" to convId,
            "participantIds" to participants,
            "senderId" to uid,
            "receiverId" to peer.userId,
            "messageType" to messageType.name,
            "text" to cleanText,
            "mediaUrl" to mediaUrl?.take(350000),
            "audioDurationSec" to audioDurationSec?.coerceIn(0L, 600L),
            "deliveryStatus" to DeliveryStatus.SENT.name,
            "deleted" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        msgRef.set(msgPayload).await()

        bihanRepository.sendNotificationInternal(
            recipientId = peer.userId,
            actor = me,
            type = "MESSAGE",
            title = "New message from ${me.displayName}",
            body = previewText,
            targetId = convId
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "messages")
        Result.failure(e)
    }

    suspend fun setTyping(conversationId: String, isTyping: Boolean) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val updateVal = if (isTyping) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
            db.collection("conversations").document(conversationId)
                .update(mapOf("typingUids" to updateVal, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MessagingRepo", "Typing update ignored: ${e.message}")
        }
    }

    suspend fun markMessagesRead(messages: List<ChatMessage>) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val unread = messages.filter { it.receiverId == uid && it.deliveryStatus != DeliveryStatus.READ.name && !it.deleted }
            if (unread.isEmpty()) return
            val batch = db.batch()
            unread.take(100).forEach { msg ->
                batch.update(
                    db.collection("messages").document(msg.id),
                    mapOf("deliveryStatus" to DeliveryStatus.READ.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MessagingRepo", "Read receipt skipped: ${e.message}")
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("messages").document(messageId)
            .update(
                mapOf(
                    "deleted" to true,
                    "text" to "Message deleted",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
        Result.failure(e)
    }

    // --- CALL SIGNALING (WebRTC SDP + Firebase Signaling) ---

    suspend fun startCall(caller: UserProfile, callee: UserProfile, callType: CallType): Result<String> = try {
        val uid = requireUserId()
        check(uid == caller.userId)
        val callRef = db.collection("calls").document()
        val offerSdp = "v=0\r\no=bihan-${callRef.id} 1 1 IN IP4 0.0.0.0\r\ns=BIHAN-${callType.name}\r\nt=0 0"
        val payload = mutableMapOf<String, Any?>(
            "callerId" to uid,
            "callerName" to caller.displayName.take(80),
            "callerAvatarUrl" to caller.avatarUrl?.take(350000),
            "calleeId" to callee.userId,
            "calleeName" to callee.displayName.take(80),
            "calleeAvatarUrl" to callee.avatarUrl?.take(350000),
            "participantIds" to listOf(uid, callee.userId).sorted(),
            "callType" to callType.name,
            "status" to CallStatus.RINGING.name,
            "offerSdp" to offerSdp,
            "durationSeconds" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        callRef.set(payload).await()

        bihanRepository.sendNotificationInternal(
            recipientId = callee.userId,
            actor = caller,
            type = "CALL",
            title = "Incoming ${callType.name.lowercase()} call",
            body = "${caller.displayName} is calling you on BIHAN",
            targetId = callRef.id
        )
        Result.success(callRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "calls")
        Result.failure(e)
    }

    suspend fun acceptCall(callId: String): Result<Unit> = try {
        requireUserId()
        val answerSdp = "v=0\r\no=bihan-answer-$callId 1 1 IN IP4 0.0.0.0\r\ns=BIHAN-ACCEPTED\r\nt=0 0"
        db.collection("calls").document(callId)
            .update(
                mapOf(
                    "status" to CallStatus.ACCEPTED.name,
                    "answerSdp" to answerSdp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun rejectCall(callId: String): Result<Unit> = try {
        requireUserId()
        db.collection("calls").document(callId)
            .update(
                mapOf(
                    "status" to CallStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun endCall(callId: String, durationSeconds: Long): Result<Unit> = try {
        requireUserId()
        db.collection("calls").document(callId)
            .update(
                mapOf(
                    "status" to CallStatus.ENDED.name,
                    "durationSeconds" to durationSeconds.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }
}
