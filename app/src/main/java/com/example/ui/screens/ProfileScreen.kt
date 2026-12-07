package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firestore.MediaCodecUtils
import com.example.data.model.CallType
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.BihanMediaImage
import com.example.ui.components.BihanPostCard
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.theme.BihanBlue
import com.example.ui.viewmodel.BihanViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: BihanViewModel,
    profileUserId: String,
    strings: BihanStrings,
    isAdmin: Boolean,
    likedPostIds: Set<String>,
    savedPostIds: List<String>,
    followingIds: Set<String>,
    blockedUids: List<String>,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (conversationId: String, peerId: String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit
) {
    val isMe = profileUserId == viewModel.currentUserId
    val profile by viewModel.observeProfile(profileUserId).collectAsStateWithLifecycle(initialValue = null)
    val userPosts by viewModel.observeProfilePosts(profileUserId).collectAsStateWithLifecycle(initialValue = emptyList())
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val incomingRequests by viewModel.incomingFriendRequests.collectAsStateWithLifecycle()
    val outgoingRequests by viewModel.outgoingFriendRequests.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var commentingPost by remember { mutableStateOf<Post?>(null) }

    val savedPosts = remember(feedState, savedPostIds) {
        val all = (feedState as? UiState.Success)?.data.orEmpty()
        all.filter { it.id in savedPostIds }
    }

    val isFollowing = profileUserId in followingIds
    val isBlocked = profileUserId in blockedUids
    val incomingFromPeer = incomingRequests.firstOrNull { it.senderId == profileUserId }
    val outgoingToPeer = outgoingRequests.firstOrNull { it.receiverId == profileUserId }
    val areFriends = incomingFromPeer?.status == "ACCEPTED" || outgoingToPeer?.status == "ACCEPTED"
    val requestSent = outgoingToPeer?.status == "PENDING"

    Scaffold(
        topBar = {
            if (showBackButton || isMe) {
                TopAppBar(
                    title = { Text(profile?.displayName ?: strings.profileTab) },
                    navigationIcon = {
                        if (showBackButton) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        if (isMe) {
                            if (isAdmin) {
                                IconButton(
                                    onClick = onOpenAdmin,
                                    modifier = Modifier.testTag("profile_admin_button")
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = strings.adminDashboard, tint = BihanBlue)
                                }
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("profile_settings_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = strings.settings)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        }
    ) { padding ->
        val p = profile
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "profile_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Cover photo
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .background(Brush.linearGradient(listOf(BihanBlue, Color(0xFF38BDF8))))
                    ) {
                        p?.coverUrl?.takeIf { it.isNotBlank() }?.let { cover ->
                            BihanMediaImage(
                                mediaUrl = cover,
                                contentDescription = "Cover photo",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(modifier = Modifier.offset(y = (-34).dp)) {
                            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = Color.White, border = BorderStroke(3.dp, Color.White)) {
                                BihanAvatar(
                                    imageUrl = p?.avatarUrl,
                                    displayName = p?.displayName ?: "B",
                                    size = 78.dp,
                                    showOnlineDot = true,
                                    isOnline = p?.online == true
                                )
                            }
                        }

                        if (isMe && p != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showEditDialog = true },
                                    modifier = Modifier.testTag("edit_profile_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.editProfile)
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .offset(y = (-18).dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(p?.displayName ?: "Loading...", style = MaterialTheme.typography.headlineSmall)
                            if (p?.verified == true) {
                                VerifiedBlueBadge(p.official, 20.dp)
                            }
                            if (p?.official == true) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = strings.officialAccount,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BihanBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (p?.privateAccount == true) {
                                Icon(Icons.Default.Lock, contentDescription = strings.privateAccount, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Text(
                            text = "@${p?.username ?: "user"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        p?.bio?.takeIf { it.isNotBlank() }?.let { bioText ->
                            Text(bioText, style = MaterialTheme.typography.bodyLarge)
                        }
                        p?.location?.takeIf { it.isNotBlank() }?.let { locText ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(locText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        // Stats Card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatColumn("${p?.postsCount ?: userPosts.size}", "Posts")
                                StatColumn("${p?.followersCount ?: 0}", strings.followers)
                                StatColumn("${p?.followingCount ?: 0}", strings.following)
                            }
                        }

                        if (isMe && p != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!p.verified) {
                                    OutlinedButton(
                                        onClick = onOpenVerification,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("apply_verification_button")
                                    ) {
                                        Icon(Icons.Default.Verified, contentDescription = null, tint = BihanBlue, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.requestBlueBadge)
                                    }
                                }
                                if (isAdmin) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Admin Panel")
                                    }
                                }
                            }
                        } else if (p != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isFollowing) {
                                    OutlinedButton(onClick = { viewModel.toggleFollow(p) }, modifier = Modifier.weight(1f)) {
                                        Text(strings.following)
                                    }
                                } else {
                                    Button(onClick = { viewModel.toggleFollow(p) }, modifier = Modifier.weight(1f)) {
                                        Text(strings.follow)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (!areFriends && !requestSent) {
                                            viewModel.sendFriendRequest(p)
                                        }
                                    },
                                    enabled = !areFriends && !requestSent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        when {
                                            areFriends -> strings.friends
                                            requestSent -> strings.friendRequested
                                            else -> strings.addFriend
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.openOrCreateConversation(p) { convId ->
                                            onOpenChat(convId, p.userId)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.messageUser)
                                }
                                IconButton(onClick = { onStartCall(p, CallType.AUDIO) }) {
                                    Icon(Icons.Default.Call, contentDescription = strings.audioCall, tint = BihanBlue)
                                }
                                IconButton(onClick = { onStartCall(p, CallType.VIDEO) }) {
                                    Icon(Icons.Default.Videocam, contentDescription = strings.videoCall, tint = BihanBlue)
                                }
                                IconButton(onClick = { viewModel.toggleBlockUser(p.userId) }) {
                                    Icon(
                                        Icons.Default.Block,
                                        contentDescription = strings.blockUser,
                                        tint = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { showReportDialog = true }) {
                                    Icon(Icons.Default.Flag, contentDescription = strings.reportContent)
                                }
                            }
                        }
                    }

                    if (isMe) {
                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Posts (${userPosts.size})") })
                            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Saved (${savedPosts.size})") })
                        }
                    }
                }
            }

            if (p != null && p.privateAccount && !isMe && !isFollowing && !areFriends) {
                item(key = "private_account_notice") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = BihanBlue, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(strings.privateAccount, style = MaterialTheme.typography.titleMedium)
                            Text("Follow or connect as friends to see private updates.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                val displayed = if (isMe && selectedTab == 1) savedPosts else userPosts
                items(displayed, key = { it.id }) { post ->
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        BihanPostCard(
                            post = post,
                            currentUserId = viewModel.currentUserId,
                            isLiked = post.id in likedPostIds,
                            isSaved = post.id in savedPostIds,
                            strings = strings,
                            onAuthorClick = onOpenProfile,
                            onLikeClick = { viewModel.toggleLike(post) },
                            onCommentClick = { commentingPost = post },
                            onShareClick = { viewModel.sharePost(post.id) },
                            onSaveClick = { viewModel.toggleSavePost(post.id) },
                            onHashtagClick = {},
                            onReportClick = { viewModel.submitReport("POST", post.id, "Reported post", null) },
                            onDeleteClick = { viewModel.deleteOwnPost(post.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile!!,
            strings = strings,
            onDismiss = { showEditDialog = false },
            onSave = { name, username, bio, location, avatar, cover, priv ->
                viewModel.updateProfile(name, username, bio, location, avatar, cover, priv) { ok ->
                    if (ok) showEditDialog = false
                }
            }
        )
    }

    if (showReportDialog && profile != null) {
        ReportContentDialog(
            strings = strings,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                viewModel.submitReport("USER", profile!!.userId, reason, details)
                showReportDialog = false
            }
        )
    }

    commentingPost?.let { post ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { commentingPost = null }, sheetState = sheetState) {
            CommentsSheetContent(
                viewModel = viewModel,
                post = post,
                onAuthorClick = { uid ->
                    commentingPost = null
                    onOpenProfile(uid)
                }
            )
        }
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    strings: BihanStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String?, String?, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(profile.displayName) }
    var username by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    var location by remember { mutableStateOf(profile.location) }
    var avatarUrl by remember { mutableStateOf(profile.avatarUrl) }
    var coverUrl by remember { mutableStateOf(profile.coverUrl) }
    var privateAccount by remember { mutableStateOf(profile.privateAccount) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { avatarUrl = MediaCodecUtils.encodeImageUriToDataUri(context, uri) }
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { coverUrl = MediaCodecUtils.encodeImageUriToDataUri(context, uri) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editProfile) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Change Photo") }
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Change Cover") }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.privateAccount, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = privateAccount, onCheckedChange = { privateAccount = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(displayName, username, bio, location, avatarUrl, coverUrl, privateAccount)
                },
                enabled = displayName.isNotBlank() && username.trim().length >= 2
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
