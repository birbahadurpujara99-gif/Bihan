package com.example.data.repository

import android.util.Log
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Comment
import com.example.data.model.FollowRecord
import com.example.data.model.FriendRequest
import com.example.data.model.LikeRecord
import com.example.data.model.NotificationItem
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.PostVisibility
import com.example.data.model.Story
import com.example.data.model.UserPrivateInfo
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BihanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing BIHAN.")
    }

    private fun <T> Flow<T>.wrapFirestoreFlowErrors(uid: String, op: OperationType, path: String): Flow<T> =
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

    suspend fun ensureUserInitialized(
        uid: String,
        displayName: String,
        email: String?,
        avatarUrl: String?
    ): Result<Unit> = try {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Authenticated user mismatch" }

        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        if (!userSnap.exists()) {
            val cleanName = displayName.trim().ifBlank { "BIHAN Explorer" }.take(80)
            val baseHandle = (email?.substringBefore('@') ?: cleanName)
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .ifBlank { "user" }
                .take(24)
            val suffix = uid.takeLast(4).lowercase()
            val username = "${baseHandle}_$suffix"

            val profileMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to cleanName,
                "username" to username,
                "bio" to "Connecting on BIHAN",
                "location" to "Global",
                "avatarUrl" to avatarUrl?.take(350000),
                "verified" to false,
                "official" to false,
                "privateAccount" to false,
                "suspended" to false,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "online" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            userRef.set(profileMap).await()
        } else {
            runCatching {
                userRef.update(mapOf("online" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
        }

        val privateRef = userRef.collection("private").document("info")
        val privateSnap = privateRef.get().await()
        if (!privateSnap.exists()) {
            val privateMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "email" to email?.take(160),
                "language" to "en",
                "pushEnabled" to true,
                "notifyLikes" to true,
                "notifyComments" to true,
                "notifyFollows" to true,
                "notifyMessages" to true,
                "notifyCalls" to true,
                "blockedUids" to emptyList<String>(),
                "savedPostIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            privateRef.set(privateMap).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        Result.failure(e)
    }

    suspend fun setOnlineStatus(uid: String, online: Boolean) {
        try {
            if (auth.currentUser?.uid != uid) return
            db.collection("users").document(uid)
                .update(mapOf("online" to online, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BihanRepo", "Could not update online status: ${e.message}")
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapFirestoreFlowErrors(uid, OperationType.GET, "users/$userId")
        )
    }

    fun observeActiveUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .whereEqualTo("suspended", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "users")
        )
    }

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cannot observe another user's private info" }
        emitAll(
            db.collection("users").document(userId).collection("private").document("info")
                .snapshots()
                .map { snap -> snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapFirestoreFlowErrors(uid, OperationType.GET, "users/$userId/private/info")
        )
    }

    fun observePublicFeed(): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("removed", false)
                .whereEqualTo("visibility", PostVisibility.PUBLIC.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "posts")
        )
    }

    fun observeUserPosts(profileUserId: String, isOwnProfile: Boolean): Flow<List<Post>> = flow {
        val uid = requireUserId()
        val query = if (isOwnProfile) {
            db.collection("posts")
                .whereEqualTo("removed", false)
                .whereEqualTo("authorId", profileUserId)
        } else {
            db.collection("posts")
                .whereEqualTo("removed", false)
                .whereEqualTo("visibility", PostVisibility.PUBLIC.name)
                .whereEqualTo("authorId", profileUserId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "posts")
        )
    }

    fun observeMyLikedPostIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("likes")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LikeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.postId }
                        .toSet()
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "likes")
        )
    }

    fun observeComments(postId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("comments")
                .whereEqualTo("removed", false)
                .whereEqualTo("postId", postId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "comments")
        )
    }

    fun observeActiveStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "stories")
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("followers")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowRecord::class.java).map { it.followingId }.toSet()
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "followers")
        )
    }

    fun observeFollowerIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("followers")
                .whereEqualTo("followingId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowRecord::class.java).map { it.followerId }.toSet()
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "followers")
        )
    }

    fun observeIncomingFriendRequests(): Flow<List<FriendRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("friendRequests")
                .whereEqualTo("receiverId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "friendRequests")
        )
    }

    fun observeOutgoingFriendRequests(): Flow<List<FriendRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("friendRequests")
                .whereEqualTo("senderId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "friendRequests")
        )
    }

    fun observeNotifications(): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlowErrors(uid, OperationType.LIST, "notifications")
        )
    }

    fun observeMyVerificationRequest(): Flow<VerificationRequest?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("verificationRequests").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapFirestoreFlowErrors(uid, OperationType.GET, "verificationRequests/$uid")
        )
    }

    // --- MUTATIONS ---

    suspend fun createPost(
        author: UserProfile,
        postType: PostType,
        content: String,
        mediaUrl: String?,
        mediaDurationSec: Long?,
        visibility: PostVisibility
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == author.userId)
        val cleanContent = content.trim().take(3000)
        require(cleanContent.isNotEmpty() || !mediaUrl.isNullOrBlank()) {
            "Post must have text or media."
        }
        val hashtags = Regex("#([A-Za-z0-9_]+)")
            .findAll(cleanContent)
            .map { it.groupValues[1].lowercase() }
            .distinct()
            .take(10)
            .toList()

        val docRef = db.collection("posts").document()
        val payload = mutableMapOf<String, Any?>(
            "authorId" to uid,
            "authorName" to author.displayName.ifBlank { "BIHAN User" }.take(80),
            "authorUsername" to author.username.ifBlank { "user" }.take(40),
            "authorAvatarUrl" to author.avatarUrl?.take(350000),
            "authorVerified" to author.verified,
            "postType" to postType.name,
            "content" to cleanContent,
            "mediaUrl" to mediaUrl?.take(350000),
            "mediaDurationSec" to mediaDurationSec?.coerceIn(0L, 3600L),
            "hashtags" to hashtags,
            "visibility" to visibility.name,
            "likesCount" to 0L,
            "commentsCount" to 0L,
            "sharesCount" to 0L,
            "viewsCount" to 0L,
            "removed" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        val batch = db.batch()
        batch.set(docRef, payload)
        batch.update(
            db.collection("users").document(uid),
            mapOf("postsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "posts")
        Result.failure(e)
    }

    suspend fun deleteOwnPost(postId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("posts").document(postId)
            .update(mapOf("removed" to true, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun toggleLike(post: Post, actor: UserProfile, currentlyLiked: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        val likeDocId = "${post.id}_$uid"
        val likeRef = db.collection("likes").document(likeDocId)
        val postRef = db.collection("posts").document(post.id)

        val batch = db.batch()
        if (currentlyLiked) {
            batch.delete(likeRef)
            batch.update(
                postRef,
                mapOf("likesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
            )
        } else {
            batch.set(
                likeRef,
                mapOf(
                    "postId" to post.id,
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf("likesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        batch.commit().await()

        if (!currentlyLiked && post.authorId != uid) {
            sendNotificationInternal(
                recipientId = post.authorId,
                actor = actor,
                type = "LIKE",
                title = "${actor.displayName} liked your post",
                body = post.content.take(80).ifBlank { "Liked your ${post.postType.lowercase()} post" },
                targetId = post.id
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "likes/${post.id}")
        Result.failure(e)
    }

    suspend fun addComment(
        post: Post,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Comment cannot be empty" }

        val commentRef = db.collection("comments").document()
        val payload = mutableMapOf<String, Any?>(
            "postId" to post.id,
            "authorId" to uid,
            "authorName" to author.displayName.ifBlank { "BIHAN User" }.take(80),
            "authorUsername" to author.username.ifBlank { "user" }.take(40),
            "authorAvatarUrl" to author.avatarUrl?.take(350000),
            "authorVerified" to author.verified,
            "parentCommentId" to parentCommentId,
            "text" to cleanText,
            "removed" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        val batch = db.batch()
        batch.set(commentRef, payload)
        batch.update(
            db.collection("posts").document(post.id),
            mapOf("commentsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()

        if (post.authorId != uid) {
            sendNotificationInternal(
                recipientId = post.authorId,
                actor = author,
                type = "COMMENT",
                title = "${author.displayName} commented",
                body = cleanText.take(100),
                targetId = post.id
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "comments")
        Result.failure(e)
    }

    suspend fun incrementShareCount(postId: String): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(postId)
            .update(mapOf("sharesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun incrementViewCount(postId: String): Result<Unit> = try {
        requireUserId()
        db.collection("posts").document(postId)
            .update(mapOf("viewsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
        Result.failure(e)
    }

    suspend fun createStory(
        author: UserProfile,
        caption: String,
        mediaUrl: String?,
        backgroundColorHex: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val storyRef = db.collection("stories").document()
        val storyType = if (mediaUrl.isNullOrBlank()) "TEXT" else "PHOTO"
        val cleanCaption = caption.trim().take(500)
        require(cleanCaption.isNotEmpty() || !mediaUrl.isNullOrBlank()) { "Story needs caption or photo" }

        val payload = mutableMapOf<String, Any?>(
            "authorId" to uid,
            "authorName" to author.displayName.ifBlank { "BIHAN User" }.take(80),
            "authorAvatarUrl" to author.avatarUrl?.take(350000),
            "authorVerified" to author.verified,
            "storyType" to storyType,
            "caption" to cleanCaption,
            "mediaUrl" to mediaUrl?.take(350000),
            "backgroundColorHex" to backgroundColorHex.take(16),
            "viewsCount" to 0L,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        storyRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "stories")
        Result.failure(e)
    }

    suspend fun incrementStoryView(storyId: String) {
        try {
            requireUserId()
            db.collection("stories").document(storyId)
                .update(mapOf("viewsCount" to FieldValue.increment(1L)))
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BihanRepo", "Story view increment skipped: ${e.message}")
        }
    }

    suspend fun toggleFollow(
        actor: UserProfile,
        targetUser: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(uid != targetUser.userId) { "Cannot follow yourself" }
        val followDocId = "${uid}_${targetUser.userId}"
        val followRef = db.collection("followers").document(followDocId)
        val targetRef = db.collection("users").document(targetUser.userId)
        val actorRef = db.collection("users").document(uid)

        val batch = db.batch()
        if (currentlyFollowing) {
            batch.delete(followRef)
            batch.update(
                targetRef,
                mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                actorRef,
                mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
            )
        } else {
            batch.set(
                followRef,
                mapOf(
                    "followerId" to uid,
                    "followingId" to targetUser.userId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                targetRef,
                mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                actorRef,
                mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        batch.commit().await()

        if (!currentlyFollowing) {
            sendNotificationInternal(
                recipientId = targetUser.userId,
                actor = actor,
                type = "FOLLOW",
                title = "${actor.displayName} started following you",
                body = "@${actor.username} followed your profile",
                targetId = actor.userId
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "followers")
        Result.failure(e)
    }

    suspend fun sendFriendRequest(actor: UserProfile, targetUser: UserProfile): Result<Unit> = try {
        val uid = requireUserId()
        require(uid != targetUser.userId)
        val reqId = "${uid}_${targetUser.userId}"
        val payload = mutableMapOf<String, Any?>(
            "senderId" to uid,
            "senderName" to actor.displayName.take(80),
            "senderUsername" to actor.username.take(40),
            "senderAvatarUrl" to actor.avatarUrl?.take(350000),
            "receiverId" to targetUser.userId,
            "receiverName" to targetUser.displayName.take(80),
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("friendRequests").document(reqId).set(payload).await()
        sendNotificationInternal(
            recipientId = targetUser.userId,
            actor = actor,
            type = "FRIEND_REQUEST",
            title = "New Friend Request",
            body = "${actor.displayName} sent you a friend request",
            targetId = actor.userId
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "friendRequests")
        Result.failure(e)
    }

    suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Unit> = try {
        requireUserId()
        val newStatus = if (accept) "ACCEPTED" else "DECLINED"
        db.collection("friendRequests").document(requestId)
            .update(mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "friendRequests/$requestId")
        Result.failure(e)
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        location: String,
        avatarUrl: String?,
        coverUrl: String?,
        privateAccount: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanDisplay = displayName.trim().take(80)
        val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "").take(40)
        require(cleanDisplay.isNotEmpty() && cleanUser.length >= 2) {
            "Name and valid username (2+ chars) are required."
        }
        val updates = mutableMapOf<String, Any?>(
            "displayName" to cleanDisplay,
            "username" to cleanUser,
            "bio" to bio.trim().take(300),
            "location" to location.trim().take(100),
            "avatarUrl" to avatarUrl?.take(350000),
            "coverUrl" to coverUrl?.take(350000),
            "privateAccount" to privateAccount,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("users").document(uid).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users")
        Result.failure(e)
    }

    suspend fun toggleSavePost(postId: String, currentSavedIds: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val updated = if (postId in currentSavedIds) {
            currentSavedIds - postId
        } else {
            (listOf(postId) + currentSavedIds).distinct().take(200)
        }
        db.collection("users").document(uid).collection("private").document("info")
            .update(mapOf("savedPostIds" to updated, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
        Result.failure(e)
    }

    suspend fun toggleBlockUser(targetUid: String, currentBlockedIds: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val updated = if (targetUid in currentBlockedIds) {
            currentBlockedIds - targetUid
        } else {
            (currentBlockedIds + targetUid).distinct().take(100)
        }
        db.collection("users").document(uid).collection("private").document("info")
            .update(mapOf("blockedUids" to updated, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
        Result.failure(e)
    }

    suspend fun updatePrivateSettings(
        language: String? = null,
        pushEnabled: Boolean? = null,
        notifyLikes: Boolean? = null,
        notifyComments: Boolean? = null,
        notifyFollows: Boolean? = null,
        notifyMessages: Boolean? = null,
        notifyCalls: Boolean? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val updates = mutableMapOf<String, Any?>(
            "language" to language,
            "pushEnabled" to pushEnabled,
            "notifyLikes" to notifyLikes,
            "notifyComments" to notifyComments,
            "notifyFollows" to notifyFollows,
            "notifyMessages" to notifyMessages,
            "notifyCalls" to notifyCalls,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        db.collection("users").document(uid).collection("private").document("info")
            .update(updates)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
        Result.failure(e)
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> = try {
        requireUserId()
        if (unreadIds.isEmpty()) return Result.success(Unit)
        val batch = db.batch()
        unreadIds.take(400).forEach { id ->
            batch.update(db.collection("notifications").document(id), mapOf("readStatus" to true))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications")
        Result.failure(e)
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String?
    ): Result<Unit> = try {
        val uid = requireUserId()
        val docRef = db.collection("reports").document()
        val payload = mutableMapOf<String, Any?>(
            "reporterId" to uid,
            "targetType" to targetType,
            "targetId" to targetId,
            "reason" to reason.trim().take(120),
            "details" to details?.trim()?.take(1000)?.ifBlank { null },
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }

    suspend fun submitVerificationRequest(
        user: UserProfile,
        fullName: String,
        category: String,
        reason: String,
        documentNote: String?
    ): Result<Unit> = try {
        val uid = requireUserId()
        val docRef = db.collection("verificationRequests").document(uid)
        val snap = docRef.get().await()
        val payload = mutableMapOf<String, Any?>(
            "userId" to uid,
            "fullName" to fullName.trim().take(80),
            "username" to user.username.take(40),
            "category" to category.trim().take(60),
            "reason" to reason.trim().take(800),
            "documentNote" to documentNote?.trim()?.take(500)?.ifBlank { null },
            "status" to "PENDING",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!snap.exists()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(payload.filterValues { it != null } as Map<String, Any>).await()
        } else {
            docRef.update(payload.filterValues { it != null } as Map<String, Any>).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "verificationRequests")
        Result.failure(e)
    }

    suspend fun deleteAccountData(): Result<Unit> = try {
        val uid = requireUserId()
        val batch = db.batch()
        batch.delete(db.collection("users").document(uid).collection("private").document("info"))
        batch.delete(db.collection("users").document(uid))
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users")
        Result.failure(e)
    }

    suspend fun sendNotificationInternal(
        recipientId: String,
        actor: UserProfile,
        type: String,
        title: String,
        body: String,
        targetId: String?
    ) {
        try {
            val uid = auth.currentUser?.uid ?: return
            if (recipientId == uid) return
            val docRef = db.collection("notifications").document()
            val payload = mutableMapOf<String, Any?>(
                "recipientId" to recipientId,
                "actorId" to uid,
                "actorName" to actor.displayName.ifBlank { "BIHAN User" }.take(80),
                "actorAvatarUrl" to actor.avatarUrl?.take(350000),
                "type" to type,
                "title" to title.take(120),
                "body" to body.take(300),
                "targetId" to targetId?.take(128),
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BihanRepo", "Notification creation skipped: ${e.message}")
        }
    }
}
