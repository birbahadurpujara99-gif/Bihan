package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firestore.MediaCodecUtils
import com.example.data.model.AdminSettings
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.PostVisibility
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.BihanMediaImage
import com.example.ui.components.BihanPostCard
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.BihanBlue
import com.example.ui.viewmodel.BihanViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    myProfile: UserProfile?,
    blockedUids: List<String>,
    savedPostIds: List<String>,
    likedPostIds: Set<String>,
    platformSettings: AdminSettings?,
    onOpenProfile: (String) -> Unit,
    onSearchHashtag: (String) -> Unit,
    showComposerInitially: Boolean = false,
    onComposerDismissed: () -> Unit = {}
) {
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()

    var showComposer by remember(showComposerInitially) { mutableStateOf(showComposerInitially) }
    var showCreateStory by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<Story?>(null) }
    var commentingPost by remember { mutableStateOf<Post?>(null) }
    var reportingPost by remember { mutableStateOf<Post?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (val state = feedState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val visiblePosts = remember(state.data, blockedUids) {
                    state.data.filter { it.authorId !in blockedUids }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Platform notice banner if configured by Admin
                    val notice = platformSettings?.featuredNotice
                    if (!notice.isNullOrBlank()) {
                        item(key = "platform_notice") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Stories Row
                    item(key = "stories_row") {
                        StoriesBar(
                            myProfile = myProfile,
                            stories = stories.filter { it.authorId !in blockedUids },
                            strings = strings,
                            onAddStory = { showCreateStory = true },
                            onViewStory = { story ->
                                viewingStory = story
                                viewModel.markStoryViewed(story.id)
                            }
                        )
                    }

                    // Quick Post Trigger Card
                    item(key = "quick_compose_card") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showComposer = true }
                                .testTag("quick_compose_card"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BihanAvatar(
                                    imageUrl = myProfile?.avatarUrl,
                                    displayName = myProfile?.displayName ?: "B",
                                    size = 40.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = strings.whatsOnYourMind,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = "Add media",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (visiblePosts.isEmpty()) {
                        item(key = "empty_feed") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_bihan_banner),
                                        contentDescription = "BIHAN welcome illustration",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text(strings.emptyFeedTitle, style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        strings.emptyFeedBody,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Button(
                                        onClick = { showComposer = true },
                                        modifier = Modifier.testTag("empty_create_post_btn")
                                    ) {
                                        Text(strings.createPost)
                                    }
                                }
                            }
                        }
                    } else {
                        items(visiblePosts, key = { it.id }) { post ->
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
                                onHashtagClick = onSearchHashtag,
                                onReportClick = { reportingPost = post },
                                onDeleteClick = { viewModel.deleteOwnPost(post.id) },
                                onPostVisible = { viewModel.recordPostView(post.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        PostComposerDialog(
            strings = strings,
            allowMediaUploads = platformSettings?.allowMediaUploads != false,
            onDismiss = {
                showComposer = false
                onComposerDismissed()
            },
            onPublish = { type, content, mediaUrl, durationSec, visibility ->
                viewModel.createPost(type, content, mediaUrl, durationSec, visibility) { ok ->
                    if (ok) {
                        showComposer = false
                        onComposerDismissed()
                    }
                }
            }
        )
    }

    if (showCreateStory) {
        CreateStoryDialog(
            strings = strings,
            onDismiss = { showCreateStory = false },
            onPublish = { caption, mediaUrl, hex ->
                viewModel.createStory(caption, mediaUrl, hex) { ok ->
                    if (ok) showCreateStory = false
                }
            }
        )
    }

    viewingStory?.let { story ->
        StoryViewerDialog(
            story = story,
            onDismiss = { viewingStory = null }
        )
    }

    commentingPost?.let { post ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { commentingPost = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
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

    reportingPost?.let { post ->
        ReportContentDialog(
            strings = strings,
            onDismiss = { reportingPost = null },
            onSubmit = { reason, details ->
                viewModel.submitReport("POST", post.id, reason, details)
                reportingPost = null
            }
        )
    }
}

@Composable
private fun StoriesBar(
    myProfile: UserProfile?,
    stories: List<Story>,
    strings: BihanStrings,
    onAddStory: () -> Unit,
    onViewStory: (Story) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        item(key = "add_story_item") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .clickable(onClick = onAddStory)
                    .testTag("add_story_button")
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    BihanAvatar(
                        imageUrl = myProfile?.avatarUrl,
                        displayName = myProfile?.displayName ?: "B",
                        size = 58.dp
                    )
                    Surface(
                        shape = CircleShape,
                        color = BihanBlue,
                        border = BorderStroke(2.dp, Color.White),
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = strings.addStory,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.addStory,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(stories, key = { it.id }) { story ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .clickable { onViewStory(story) }
                    .testTag("story_item_${story.id}")
            ) {
                BihanAvatar(
                    imageUrl = story.authorAvatarUrl,
                    displayName = story.authorName,
                    size = 56.dp,
                    hasStoryRing = true
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = story.authorName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PostComposerDialog(
    strings: BihanStrings,
    allowMediaUploads: Boolean,
    initialType: PostType = PostType.TEXT,
    onDismiss: () -> Unit,
    onPublish: (PostType, String, String?, Long?, PostVisibility) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedType by remember { mutableStateOf(initialType) }
    var content by remember { mutableStateOf("") }
    var mediaUrl by remember { mutableStateOf<String?>(null) }
    var externalVideoUrl by remember { mutableStateOf("") }
    var mediaDurationSec by remember { mutableStateOf<Long?>(null) }
    var visibility by remember { mutableStateOf(PostVisibility.PUBLIC) }
    var isProcessingMedia by remember { mutableStateOf(false) }

    // Audio recording state
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var recordSeconds by remember { mutableLongStateOf(0L) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                mediaUrl = MediaCodecUtils.encodeImageUriToDataUri(context, uri)
                isProcessingMedia = false
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                val (thumb, duration) = MediaCodecUtils.extractVideoThumbnailDataUri(context, uri)
                mediaUrl = thumb
                mediaDurationSec = duration
                isProcessingMedia = false
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val outFile = File(context.cacheDir, "bihan_post_audio_${System.currentTimeMillis()}.m4a")
            val rec = MediaCodecUtils.createVoiceRecorder(context, outFile)
            if (rec != null) {
                recordedFile = outFile
                recorder = rec
                isRecordingAudio = true
                recordSeconds = 0L
                scope.launch {
                    while (isRecordingAudio && recordSeconds < 12L) {
                        delay(1000)
                        if (isRecordingAudio) recordSeconds++
                    }
                    if (isRecordingAudio) {
                        runCatching { recorder?.stop() }
                        runCatching { recorder?.release() }
                        recorder = null
                        isRecordingAudio = false
                        mediaUrl = MediaCodecUtils.encodeAudioFileToDataUri(outFile)
                        mediaDurationSec = recordSeconds.coerceAtLeast(1L)
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createPost, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PostType.entries) { type ->
                        val icon = when (type) {
                            PostType.TEXT -> Icons.Default.TextFields
                            PostType.PHOTO -> Icons.Default.Image
                            PostType.VIDEO -> Icons.Default.Videocam
                            PostType.AUDIO -> Icons.Default.Mic
                            PostType.REEL -> Icons.Default.Movie
                        }
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                mediaUrl = null
                                mediaDurationSec = null
                            },
                            label = { Text(type.name) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text(strings.whatsOnYourMind) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp)
                        .testTag("post_content_input"),
                    maxLines = 5
                )

                if (allowMediaUploads) {
                    when (selectedType) {
                        PostType.PHOTO -> {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (mediaUrl == null) "Select Photo" else "Photo Ready (Tap to change)")
                            }
                        }
                        PostType.VIDEO, PostType.REEL -> {
                            OutlinedButton(
                                onClick = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (mediaUrl == null) "Pick Video from Device" else "Video Thumbnail Ready (${mediaDurationSec ?: 0}s)")
                            }
                            OutlinedTextField(
                                value = externalVideoUrl,
                                onValueChange = { externalVideoUrl = it },
                                label = { Text("Or paste HTTPS video/reel URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        PostType.AUDIO -> {
                            Button(
                                onClick = {
                                    if (isRecordingAudio) {
                                        runCatching { recorder?.stop() }
                                        runCatching { recorder?.release() }
                                        recorder = null
                                        isRecordingAudio = false
                                        recordedFile?.let { f ->
                                            mediaUrl = MediaCodecUtils.encodeAudioFileToDataUri(f)
                                            mediaDurationSec = recordSeconds.coerceAtLeast(1L)
                                        }
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    if (isRecordingAudio) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    when {
                                        isRecordingAudio -> "Stop Recording (${recordSeconds}s / 12s)"
                                        mediaUrl != null -> "Audio Recorded (${mediaDurationSec ?: 1}s)"
                                        else -> "Record Audio Post"
                                    }
                                )
                            }
                        }
                        PostType.TEXT -> Unit
                    }
                }

                if (isProcessingMedia) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Preparing media...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostVisibility.entries.forEach { vis ->
                        FilterChip(
                            selected = visibility == vis,
                            onClick = { visibility = vis },
                            label = { Text(vis.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedMedia = externalVideoUrl.trim().takeIf { it.startsWith("http") } ?: mediaUrl
                    onPublish(selectedType, content, resolvedMedia, mediaDurationSec, visibility)
                },
                enabled = !isProcessingMedia && !isRecordingAudio && (content.isNotBlank() || !mediaUrl.isNullOrBlank() || externalVideoUrl.startsWith("http")),
                modifier = Modifier.testTag("publish_post_button")
            ) {
                Text(strings.postNow)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun CreateStoryDialog(
    strings: BihanStrings,
    onDismiss: () -> Unit,
    onPublish: (String, String?, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var mediaUrl by remember { mutableStateOf<String?>(null) }
    val palette = listOf("#1565C0", "#0284C7", "#0F766E", "#7C3AED", "#DB2777")
    var selectedHex by remember { mutableStateOf(palette.first()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { mediaUrl = MediaCodecUtils.encodeImageUriToDataUri(context, uri) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addStory) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Status / Story Caption") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (mediaUrl == null) "Attach Story Photo (Optional)" else "Photo Attached")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { selectedHex = hex }
                        ) {
                            if (selectedHex == hex) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(caption, mediaUrl, selectedHex) },
                enabled = caption.isNotBlank() || !mediaUrl.isNullOrBlank()
            ) { Text(strings.postNow) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun StoryViewerDialog(
    story: Story,
    onDismiss: () -> Unit
) {
    val bgColor = remember(story.backgroundColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(story.backgroundColorHex)) }
            .getOrDefault(BihanBlue)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bgColor,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BihanAvatar(story.authorAvatarUrl, story.authorName, size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(story.authorName, color = Color.White, style = MaterialTheme.typography.titleSmall)
                        if (story.authorVerified) VerifiedBlueBadge(size = 15.dp)
                    }
                    Text(
                        text = "${formatRelativeTime(story.createdAt)} • ${story.viewsCount} views",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close story", tint = Color.White)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!story.mediaUrl.isNullOrBlank()) {
                    BihanMediaImage(
                        mediaUrl = story.mediaUrl,
                        contentDescription = "Story image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                if (story.caption.isNotBlank()) {
                    Text(
                        text = story.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color.White)
            }
        }
    )
}

@Composable
fun CommentsSheetContent(
    viewModel: BihanViewModel,
    post: Post,
    onAuthorClick: (String) -> Unit
) {
    val comments by viewModel.observeComments(post.id).collectAsStateWithLifecycle(initialValue = emptyList())
    var commentText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<Comment?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = "Comments (${comments.size})",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(comments, key = { it.id }) { comment ->
                val isReply = !comment.parentCommentId.isNullOrBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (isReply) 28.dp else 0.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.clickable { onAuthorClick(comment.authorId) }) {
                        BihanAvatar(comment.authorAvatarUrl, comment.authorName, size = 32.dp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(comment.authorName, style = MaterialTheme.typography.labelLarge)
                                    if (comment.authorVerified) VerifiedBlueBadge(size = 14.dp)
                                    Text(
                                        formatRelativeTime(comment.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        TextButton(
                            onClick = { replyTarget = comment },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reply", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (replyTarget != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Replying to ${replyTarget!!.authorName}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            OutlinedTextField(
                value = commentText,
                onValueChange = { commentText = it },
                placeholder = { Text("Write a comment...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("comment_input"),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val txt = commentText.trim()
                    if (txt.isNotEmpty()) {
                        viewModel.addComment(post, txt, replyTarget?.id) {
                            commentText = ""
                            replyTarget = null
                        }
                    }
                },
                enabled = commentText.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(BihanBlue)
                    .testTag("send_comment_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = Color.White)
            }
        }
    }
}

@Composable
fun ReportContentDialog(
    strings: BihanStrings,
    onDismiss: () -> Unit,
    onSubmit: (String, String?) -> Unit
) {
    val reasons = listOf("Spam or misleading", "Harassment or hate speech", "Inappropriate media", "Impersonation")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.reportContent) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                reasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                    ) {
                        RadioButton(selected = selectedReason == reason, onClick = { selectedReason = reason })
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Additional details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selectedReason, details) }) {
                Text(strings.submit)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
