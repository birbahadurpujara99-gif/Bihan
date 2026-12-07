package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.UiState
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.BihanMediaImage
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    blockedUids: List<String>,
    likedPostIds: Set<String>,
    savedPostIds: List<String>,
    onOpenProfile: (String) -> Unit
) {
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    var showReelComposer by remember { mutableStateOf(false) }
    var commentTarget by remember { mutableStateOf<Post?>(null) }

    val reels = remember(feedState, blockedUids) {
        val all = (feedState as? UiState.Success)?.data.orEmpty()
        all.filter {
            it.authorId !in blockedUids &&
                (it.postType == PostType.REEL.name || it.postType == PostType.VIDEO.name)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F1E))
    ) {
        if (reels.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = BihanBlue,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "BIHAN Reels & Short Videos",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Share vertical short videos and creative moments with the world.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { showReelComposer = true },
                    modifier = Modifier.testTag("create_first_reel_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create Reel")
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { reels.size })
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val reel = reels[page]
                LaunchedEffect(reel.id) {
                    viewModel.recordPostView(reel.id)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val media = reel.mediaUrl
                    if (!media.isNullOrBlank() && media.startsWith("http")) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.parse(media))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!media.isNullOrBlank()) {
                        BihanMediaImage(
                            mediaUrl = media,
                            contentDescription = "Reel visual",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(BihanBlue, Color(0xFF0F172A))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }

                    // Gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                )
                            )
                    )

                    // Right action rail
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val isLiked = reel.id in likedPostIds
                        IconButton(onClick = { viewModel.toggleLike(reel) }) {
                            Icon(
                                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = strings.likesLabel,
                                tint = if (isLiked) BihanRed else Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text("${reel.likesCount}", color = Color.White, style = MaterialTheme.typography.labelMedium)

                        IconButton(onClick = { commentTarget = reel }) {
                            Icon(
                                imageVector = Icons.Default.ChatBubble,
                                contentDescription = strings.commentsLabel,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text("${reel.commentsCount}", color = Color.White, style = MaterialTheme.typography.labelMedium)

                        IconButton(onClick = { viewModel.sharePost(reel.id) }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = strings.sharesLabel,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        val isSaved = reel.id in savedPostIds
                        IconButton(onClick = { viewModel.toggleSavePost(reel.id) }) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = strings.saveLabel,
                                tint = if (isSaved) BihanBlue else Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // Bottom left creator info
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp, end = 84.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onOpenProfile(reel.authorId) }
                        ) {
                            BihanAvatar(reel.authorAvatarUrl, reel.authorName, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = reel.authorName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (reel.authorVerified) {
                                Spacer(Modifier.width(4.dp))
                                VerifiedBlueBadge(size = 16.dp)
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = BihanBlue.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${reel.viewsCount} ${strings.viewsLabel}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (reel.content.isNotBlank()) {
                            Text(
                                text = reel.content,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showReelComposer = true },
            containerColor = BihanBlue,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .testTag("add_reel_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create Reel")
        }
    }

    if (showReelComposer) {
        PostComposerDialog(
            strings = strings,
            allowMediaUploads = true,
            initialType = PostType.REEL,
            onDismiss = { showReelComposer = false },
            onPublish = { type, content, mediaUrl, durationSec, visibility ->
                viewModel.createPost(type, content, mediaUrl, durationSec, visibility) { ok ->
                    if (ok) showReelComposer = false
                }
            }
        )
    }

    commentTarget?.let { post ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { commentTarget = null },
            sheetState = sheetState
        ) {
            CommentsSheetContent(
                viewModel = viewModel,
                post = post,
                onAuthorClick = { uid ->
                    commentTarget = null
                    onOpenProfile(uid)
                }
            )
        }
    }
}
