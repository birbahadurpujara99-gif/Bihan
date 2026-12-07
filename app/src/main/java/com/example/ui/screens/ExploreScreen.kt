package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.BihanPostCard
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.viewmodel.BihanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    initialQuery: String,
    blockedUids: List<String>,
    likedPostIds: Set<String>,
    savedPostIds: List<String>,
    followingIds: Set<String>,
    onOpenProfile: (String) -> Unit
) {
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var commentingPost by remember { mutableStateOf<Post?>(null) }

    val posts = remember(feedState, blockedUids) {
        ((feedState as? UiState.Success)?.data.orEmpty())
            .filter { it.authorId !in blockedUids }
    }

    val cleanQuery = query.trim().lowercase()

    val matchingUsers = remember(activeUsers, cleanQuery, blockedUids) {
        activeUsers
            .filter { it.userId !in blockedUids }
            .filter { user ->
                cleanQuery.isBlank() ||
                    user.displayName.lowercase().contains(cleanQuery) ||
                    user.username.lowercase().contains(cleanQuery.removePrefix("@")) ||
                    user.location.lowercase().contains(cleanQuery)
            }
            .take(15)
    }

    val trendingTags = remember(posts) {
        posts.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)
    }

    val trendingOrMatchedPosts = remember(posts, cleanQuery) {
        val base = if (cleanQuery.isBlank()) {
            posts.sortedByDescending { it.likesCount * 3 + it.commentsCount * 2 + it.viewsCount }
        } else {
            val tagNeedle = cleanQuery.removePrefix("#")
            posts.filter { p ->
                p.content.lowercase().contains(cleanQuery) ||
                    p.authorName.lowercase().contains(cleanQuery) ||
                    p.authorUsername.lowercase().contains(cleanQuery.removePrefix("@")) ||
                    p.hashtags.any { it.lowercase().contains(tagNeedle) }
            }
        }
        base.take(25)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchHint) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("explore_search_input")
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (trendingTags.isNotEmpty()) {
                item(key = "hashtags_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.hashtags, style = MaterialTheme.typography.titleMedium)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(trendingTags) { tag ->
                                AssistChip(
                                    onClick = { query = "#$tag" },
                                    label = { Text("#$tag") },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        labelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item(key = "creators_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.popularCreators, style = MaterialTheme.typography.titleMedium)
                    if (matchingUsers.isEmpty()) {
                        Text(
                            text = "No matching creators found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(matchingUsers, key = { it.userId }) { user ->
                                val isFollowing = user.userId in followingIds
                                Card(
                                    modifier = Modifier
                                        .width(164.dp)
                                        .clickable { onOpenProfile(user.userId) }
                                        .testTag("creator_card_${user.userId}"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        BihanAvatar(
                                            imageUrl = user.avatarUrl,
                                            displayName = user.displayName,
                                            size = 52.dp,
                                            showOnlineDot = true,
                                            isOnline = user.online
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = user.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (user.verified) VerifiedBlueBadge(user.official, 15.dp)
                                        }
                                        Text(
                                            text = "@${user.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${user.followersCount} ${strings.followers}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        if (user.userId != viewModel.currentUserId) {
                                            if (isFollowing) {
                                                OutlinedButton(
                                                    onClick = { viewModel.toggleFollow(user) },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(strings.following, maxLines = 1)
                                                }
                                            } else {
                                                Button(
                                                    onClick = { viewModel.toggleFollow(user) },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(strings.follow, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "trending_header") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (cleanQuery.isBlank()) strings.trendingPosts else "Results (${trendingOrMatchedPosts.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            items(trendingOrMatchedPosts, key = { it.id }) { post ->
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
                    onHashtagClick = { tag -> query = "#$tag" },
                    onReportClick = {
                        viewModel.submitReport("POST", post.id, "Reported from Explore", null)
                    },
                    onDeleteClick = { viewModel.deleteOwnPost(post.id) }
                )
            }
        }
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
