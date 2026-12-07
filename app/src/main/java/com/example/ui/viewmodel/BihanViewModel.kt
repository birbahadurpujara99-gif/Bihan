package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.PreferencesRepository
import com.example.data.firestore.unwrapFirestoreError
import com.example.data.model.AdminSettings
import com.example.data.model.CallRecord
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.Conversation
import com.example.data.model.FriendRequest
import com.example.data.model.MessageType
import com.example.data.model.NotificationItem
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.PostVisibility
import com.example.data.model.ReportItem
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.VerificationRequest
import com.example.data.repository.AdminRepository
import com.example.data.repository.BihanRepository
import com.example.data.repository.MessagingRepository
import com.example.localization.AppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class BihanViewModel(
    private val bihanRepo: BihanRepository,
    private val messagingRepo: MessagingRepository,
    private val adminRepo: AdminRepository,
    private val prefsRepo: PreferencesRepository,
    val currentUserId: String,
    currentDisplayName: String,
    currentEmail: String?,
    currentPhotoUrl: String?
) : ViewModel() {

    private companion object {
        const val TAG = "BihanVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            bihanRepo.ensureUserInitialized(
                uid = currentUserId,
                displayName = currentDisplayName,
                email = currentEmail,
                avatarUrl = currentPhotoUrl
            ).onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Profile sync issue")
            }
            prefsRepo.recordAccount(
                uid = currentUserId,
                email = currentEmail ?: "",
                displayName = currentDisplayName
            )
            _isAdmin.value = adminRepo.checkIsAdmin()
        }
    }

    private fun <T> Flow<T>.toSafeStateFlow(initial: T, label: String): StateFlow<T> =
        this.catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Stream error ($label)", root)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    val myProfile: StateFlow<UserProfile?> =
        bihanRepo.observeUserProfile(currentUserId)
            .toSafeStateFlow(null, "myProfile")

    val myPrivateInfo: StateFlow<UserPrivateInfo?> =
        bihanRepo.observePrivateInfo(currentUserId)
            .toSafeStateFlow(null, "myPrivateInfo")

    val platformSettings: StateFlow<AdminSettings?> =
        adminRepo.observePlatformSettings()
            .toSafeStateFlow(null, "platformSettings")

    val feedState: StateFlow<UiState<List<Post>>> =
        bihanRepo.observePublicFeed()
            .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Feed error", root)
                emit(UiState.Error(root.message ?: "Failed to load feed"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val stories: StateFlow<List<Story>> =
        bihanRepo.observeActiveStories()
            .toSafeStateFlow(emptyList(), "stories")

    val activeUsers: StateFlow<List<UserProfile>> =
        bihanRepo.observeActiveUsers()
            .toSafeStateFlow(emptyList(), "activeUsers")

    val likedPostIds: StateFlow<Set<String>> =
        bihanRepo.observeMyLikedPostIds()
            .toSafeStateFlow(emptySet(), "likedPostIds")

    val followingIds: StateFlow<Set<String>> =
        bihanRepo.observeFollowingIds(currentUserId)
            .toSafeStateFlow(emptySet(), "followingIds")

    val followerIds: StateFlow<Set<String>> =
        bihanRepo.observeFollowerIds(currentUserId)
            .toSafeStateFlow(emptySet(), "followerIds")

    val incomingFriendRequests: StateFlow<List<FriendRequest>> =
        bihanRepo.observeIncomingFriendRequests()
            .toSafeStateFlow(emptyList(), "incomingFriendRequests")

    val outgoingFriendRequests: StateFlow<List<FriendRequest>> =
        bihanRepo.observeOutgoingFriendRequests()
            .toSafeStateFlow(emptyList(), "outgoingFriendRequests")

    val notifications: StateFlow<List<NotificationItem>> =
        bihanRepo.observeNotifications()
            .toSafeStateFlow(emptyList(), "notifications")

    val conversations: StateFlow<List<Conversation>> =
        messagingRepo.observeConversations()
            .toSafeStateFlow(emptyList(), "conversations")

    val calls: StateFlow<List<CallRecord>> =
        messagingRepo.observeCalls()
            .toSafeStateFlow(emptyList(), "calls")

    val myVerificationRequest: StateFlow<VerificationRequest?> =
        bihanRepo.observeMyVerificationRequest()
            .toSafeStateFlow(null, "myVerificationRequest")

    // Admin-gated streams: only attach listeners when isAdmin == true
    val adminUsers: StateFlow<List<UserProfile>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) adminRepo.observeAllUsersAdmin() else flowOf(emptyList())
        }.toSafeStateFlow(emptyList(), "adminUsers")

    val adminPosts: StateFlow<List<Post>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) adminRepo.observeAllPostsAdmin() else flowOf(emptyList())
        }.toSafeStateFlow(emptyList(), "adminPosts")

    val adminReports: StateFlow<List<ReportItem>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) adminRepo.observeAllReportsAdmin() else flowOf(emptyList())
        }.toSafeStateFlow(emptyList(), "adminReports")

    val adminVerifications: StateFlow<List<VerificationRequest>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) adminRepo.observeAllVerificationRequestsAdmin() else flowOf(emptyList())
        }.toSafeStateFlow(emptyList(), "adminVerifications")

    fun observeProfile(userId: String): Flow<UserProfile?> =
        bihanRepo.observeUserProfile(userId).catch { emit(null) }

    fun observeProfilePosts(userId: String): Flow<List<Post>> =
        bihanRepo.observeUserPosts(userId, userId == currentUserId).catch { emit(emptyList()) }

    fun observeComments(postId: String): Flow<List<Comment>> =
        bihanRepo.observeComments(postId).catch { emit(emptyList()) }

    fun observeConversation(conversationId: String): Flow<Conversation?> =
        messagingRepo.observeConversation(conversationId).catch { emit(null) }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        messagingRepo.observeMessages(conversationId).catch { emit(emptyList()) }

    fun createPost(
        postType: PostType,
        content: String,
        mediaUrl: String?,
        mediaDurationSec: Long?,
        visibility: PostVisibility,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            val res = bihanRepo.createPost(me, postType, content, mediaUrl, mediaDurationSec, visibility)
            res.onSuccess {
                _toastEvents.tryEmit("Published on BIHAN!")
                onComplete(true)
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to publish post")
                onComplete(false)
            }
        }
    }

    fun deleteOwnPost(postId: String) {
        viewModelScope.launch {
            bihanRepo.deleteOwnPost(postId)
                .onSuccess { _toastEvents.tryEmit("Post deleted") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun toggleLike(post: Post) {
        val me = myProfile.value ?: return
        val currentlyLiked = post.id in likedPostIds.value
        viewModelScope.launch {
            bihanRepo.toggleLike(post, me, currentlyLiked)
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Like update failed") }
        }
    }

    fun addComment(post: Post, text: String, parentCommentId: String? = null, onDone: () -> Unit = {}) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            bihanRepo.addComment(post, me, text, parentCommentId)
                .onSuccess { onDone() }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Comment failed") }
        }
    }

    fun sharePost(postId: String) {
        viewModelScope.launch {
            bihanRepo.incrementShareCount(postId)
        }
    }

    fun recordPostView(postId: String) {
        viewModelScope.launch {
            bihanRepo.incrementViewCount(postId)
        }
    }

    fun toggleSavePost(postId: String) {
        val saved = myPrivateInfo.value?.savedPostIds ?: emptyList()
        viewModelScope.launch {
            bihanRepo.toggleSavePost(postId, saved)
                .onSuccess {
                    val nowSaved = postId !in saved
                    _toastEvents.tryEmit(if (nowSaved) "Saved to bookmarks" else "Removed from saved")
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Save failed") }
        }
    }

    fun createStory(caption: String, mediaUrl: String?, backgroundColorHex: String, onDone: (Boolean) -> Unit) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            bihanRepo.createStory(me, caption, mediaUrl, backgroundColorHex)
                .onSuccess {
                    _toastEvents.tryEmit("Story shared!")
                    onDone(true)
                }
                .onFailure {
                    _toastEvents.tryEmit(it.localizedMessage ?: "Story failed")
                    onDone(false)
                }
        }
    }

    fun markStoryViewed(storyId: String) {
        viewModelScope.launch {
            bihanRepo.incrementStoryView(storyId)
        }
    }

    fun toggleFollow(targetUser: UserProfile) {
        val me = myProfile.value ?: return
        val currentlyFollowing = targetUser.userId in followingIds.value
        viewModelScope.launch {
            bihanRepo.toggleFollow(me, targetUser, currentlyFollowing)
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Follow action failed") }
        }
    }

    fun sendFriendRequest(targetUser: UserProfile) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            bihanRepo.sendFriendRequest(me, targetUser)
                .onSuccess { _toastEvents.tryEmit("Friend request sent") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Friend request failed") }
        }
    }

    fun respondFriendRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            bihanRepo.respondFriendRequest(requestId, accept)
                .onSuccess { _toastEvents.tryEmit(if (accept) "Friend request accepted" else "Request declined") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Action failed") }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        location: String,
        avatarUrl: String?,
        coverUrl: String?,
        privateAccount: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            bihanRepo.updateProfile(displayName, username, bio, location, avatarUrl, coverUrl, privateAccount)
                .onSuccess {
                    _toastEvents.tryEmit("Profile updated")
                    onDone(true)
                }
                .onFailure {
                    _toastEvents.tryEmit(it.localizedMessage ?: "Update failed")
                    onDone(false)
                }
        }
    }

    fun toggleBlockUser(targetUid: String) {
        val blocked = myPrivateInfo.value?.blockedUids ?: emptyList()
        viewModelScope.launch {
            bihanRepo.toggleBlockUser(targetUid, blocked)
                .onSuccess {
                    val nowBlocked = targetUid !in blocked
                    _toastEvents.tryEmit(if (nowBlocked) "User blocked" else "User unblocked")
                }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Block failed") }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(language)
            bihanRepo.updatePrivateSettings(language = language.code)
        }
    }

    fun updateNotificationPrefs(
        pushEnabled: Boolean,
        notifyLikes: Boolean,
        notifyComments: Boolean,
        notifyFollows: Boolean,
        notifyMessages: Boolean,
        notifyCalls: Boolean
    ) {
        viewModelScope.launch {
            bihanRepo.updatePrivateSettings(
                pushEnabled = pushEnabled,
                notifyLikes = notifyLikes,
                notifyComments = notifyComments,
                notifyFollows = notifyFollows,
                notifyMessages = notifyMessages,
                notifyCalls = notifyCalls
            ).onSuccess {
                _toastEvents.tryEmit("Notification preferences saved")
            }
        }
    }

    fun markAllNotificationsRead() {
        val unread = notifications.value.filter { !it.readStatus }.map { it.id }
        viewModelScope.launch {
            bihanRepo.markAllNotificationsRead(unread)
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String?) {
        viewModelScope.launch {
            bihanRepo.submitReport(targetType, targetId, reason, details)
                .onSuccess { _toastEvents.tryEmit("Report submitted for admin review") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Report failed") }
        }
    }

    fun submitVerification(fullName: String, category: String, reason: String, documentNote: String?) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            bihanRepo.submitVerificationRequest(me, fullName, category, reason, documentNote)
                .onSuccess { _toastEvents.tryEmit("Verification application submitted!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Submission failed") }
        }
    }

    fun openOrCreateConversation(peer: UserProfile, onOpened: (String) -> Unit) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            messagingRepo.getOrCreateConversation(me, peer)
                .onSuccess { convId -> onOpened(convId) }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not open chat") }
        }
    }

    fun sendMessage(
        peer: UserProfile,
        messageType: MessageType,
        text: String,
        mediaUrl: String? = null,
        audioDurationSec: Long? = null
    ) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            messagingRepo.sendMessage(me, peer, messageType, text, mediaUrl, audioDurationSec)
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Message failed") }
        }
    }

    fun setTyping(conversationId: String, typing: Boolean) {
        viewModelScope.launch {
            messagingRepo.setTyping(conversationId, typing)
        }
    }

    fun markMessagesRead(messages: List<ChatMessage>) {
        viewModelScope.launch {
            messagingRepo.markMessagesRead(messages)
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            messagingRepo.deleteMessage(messageId)
        }
    }

    fun startCall(peer: UserProfile, callType: CallType, onCallCreated: (String) -> Unit) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            messagingRepo.startCall(me, peer, callType)
                .onSuccess { callId -> onCallCreated(callId) }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Could not initiate call") }
        }
    }

    fun acceptCall(callId: String) {
        viewModelScope.launch { messagingRepo.acceptCall(callId) }
    }

    fun rejectCall(callId: String) {
        viewModelScope.launch { messagingRepo.rejectCall(callId) }
    }

    fun endCall(callId: String, durationSeconds: Long) {
        viewModelScope.launch { messagingRepo.endCall(callId, durationSeconds) }
    }

    // --- ADMIN ACTIONS ---

    fun adminReviewVerification(userId: String, approve: Boolean, note: String) {
        viewModelScope.launch {
            adminRepo.reviewVerificationRequest(userId, approve, note)
                .onSuccess { _toastEvents.tryEmit(if (approve) "User verified with blue badge!" else "Application rejected") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Admin action failed") }
        }
    }

    fun adminSetUserSuspended(userId: String, suspended: Boolean) {
        viewModelScope.launch {
            adminRepo.setUserSuspended(userId, suspended)
                .onSuccess { _toastEvents.tryEmit(if (suspended) "Account suspended" else "Account restored") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Admin action failed") }
        }
    }

    fun adminSetVerified(userId: String, verified: Boolean) {
        viewModelScope.launch {
            adminRepo.setUserVerifiedBadge(userId, verified)
                .onSuccess { _toastEvents.tryEmit(if (verified) "Verified badge granted" else "Badge removed") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Admin action failed") }
        }
    }

    fun adminSetPostRemoved(postId: String, removed: Boolean) {
        viewModelScope.launch {
            adminRepo.setPostRemoved(postId, removed)
                .onSuccess { _toastEvents.tryEmit(if (removed) "Post removed" else "Post restored") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Admin action failed") }
        }
    }

    fun adminResolveReport(reportId: String, status: String) {
        viewModelScope.launch {
            adminRepo.resolveReport(reportId, status)
                .onSuccess { _toastEvents.tryEmit("Report marked $status") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Report update failed") }
        }
    }

    fun adminEnsureOfficialAccount() {
        viewModelScope.launch {
            adminRepo.ensureOfficialBihanAccount()
                .onSuccess { _toastEvents.tryEmit("Official BIHAN verified account ready!") }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Official account setup failed") }
        }
    }

    fun adminSaveSettings(
        platformName: String,
        tagline: String,
        maintenanceMode: Boolean,
        allowNewRegistrations: Boolean,
        allowMediaUploads: Boolean,
        featuredNotice: String?
    ) {
        viewModelScope.launch {
            adminRepo.savePlatformSettings(
                platformName, tagline, maintenanceMode, allowNewRegistrations, allowMediaUploads, featuredNotice
            ).onSuccess {
                _toastEvents.tryEmit("Platform settings saved")
            }.onFailure {
                _toastEvents.tryEmit(it.localizedMessage ?: "Failed to save settings")
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            bihanRepo.deleteAccountData()
                .onSuccess { onDeleted() }
                .onFailure { _toastEvents.tryEmit(it.localizedMessage ?: "Account deletion failed") }
        }
    }

    override fun onCleared() {
        super.onCleared()
    }
}
