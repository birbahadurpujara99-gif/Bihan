package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PostType {
    TEXT, PHOTO, VIDEO, AUDIO, REEL;

    companion object {
        fun safeValueOf(raw: String?): PostType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class PostVisibility {
    PUBLIC, FOLLOWERS;

    companion object {
        fun safeValueOf(raw: String?): PostVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class MessageType {
    TEXT, PHOTO, VIDEO, AUDIO, VOICE;

    companion object {
        fun safeValueOf(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class DeliveryStatus {
    SENT, DELIVERED, READ;

    companion object {
        fun safeValueOf(raw: String?): DeliveryStatus =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

enum class CallType {
    AUDIO, VIDEO;

    companion object {
        fun safeValueOf(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CallStatus {
    RINGING, ACCEPTED, REJECTED, ENDED, MISSED;

    companion object {
        fun safeValueOf(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val location: String = "",
    val avatarUrl: String? = null,
    val coverUrl: String? = null,
    val verified: Boolean = false,
    val official: Boolean = false,
    val privateAccount: Boolean = false,
    val suspended: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val online: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val language: String = "en",
    val pushEnabled: Boolean = true,
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFollows: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyCalls: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    val savedPostIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarUrl: String? = null,
    val authorVerified: Boolean = false,
    val postType: String = PostType.TEXT.name,
    val content: String = "",
    val mediaUrl: String? = null,
    val mediaDurationSec: Long? = null,
    val hashtags: List<String> = emptyList(),
    val visibility: String = PostVisibility.PUBLIC.name,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val removed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): PostType = PostType.safeValueOf(postType)
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarUrl: String? = null,
    val authorVerified: Boolean = false,
    val parentCommentId: String? = null,
    val text: String = "",
    val removed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikeRecord(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRecord(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followingId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String? = null,
    val receiverId: String = "",
    val receiverName: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderId: String = "",
    val typingUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val receiverId: String = "",
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaUrl: String? = null,
    val audioDurationSec: Long? = null,
    val deliveryStatus: String = DeliveryStatus.SENT.name,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): MessageType = MessageType.safeValueOf(messageType)
    fun statusEnum(): DeliveryStatus = DeliveryStatus.safeValueOf(deliveryStatus)
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorAvatarUrl: String? = null,
    val type: String = "LIKE",
    val title: String = "",
    val body: String = "",
    val targetId: String? = null,
    val readStatus: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String? = null,
    val authorVerified: Boolean = false,
    val storyType: String = "TEXT",
    val caption: String = "",
    val mediaUrl: String? = null,
    val backgroundColorHex: String = "#1565C0",
    val viewsCount: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarUrl: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatarUrl: String? = null,
    val participantIds: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun callTypeEnum(): CallType = CallType.safeValueOf(callType)
    fun statusEnum(): CallStatus = CallStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "POST",
    val targetId: String = "",
    val reason: String = "",
    val details: String? = null,
    val status: String = "OPEN",
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerificationRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val username: String = "",
    val category: String = "",
    val reason: String = "",
    val documentNote: String? = null,
    val status: String = "PENDING",
    val reviewedBy: String? = null,
    val reviewNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSettings(
    @DocumentId val id: String = "",
    val platformName: String = "BIHAN",
    val tagline: String = "Connecting People, Connecting the World.",
    val maintenanceMode: Boolean = false,
    val allowNewRegistrations: Boolean = true,
    val allowMediaUploads: Boolean = true,
    val featuredNotice: String? = null,
    val officialAccountUid: String = "bihan_official",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
