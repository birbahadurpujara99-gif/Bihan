package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.UserProfile
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanEmerald
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel

@Composable
fun MessagesScreen(
    viewModel: BihanViewModel,
    strings: BihanStrings,
    blockedUids: List<String>,
    onOpenConversation: (conversationId: String, peerId: String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val calls by viewModel.calls.collectAsStateWithLifecycle()
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()
    val usersById = remember(activeUsers) { activeUsers.associateBy { it.userId } }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewChatDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.messagesTab} (${conversations.size})") },
                    modifier = Modifier.testTag("chats_subtab")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Calls (${calls.size})") },
                    modifier = Modifier.testTag("calls_subtab")
                )
            }

            if (selectedTab == 0) {
                val visibleConversations = remember(conversations, blockedUids) {
                    conversations.filter { conv ->
                        val peerId = conv.participantIds.firstOrNull { it != viewModel.currentUserId }
                        peerId != null && peerId !in blockedUids
                    }
                }
                if (visibleConversations.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = BihanBlue,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No conversations yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Start a real-time chat, send photos, voice notes, or start an audio/video call.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visibleConversations, key = { it.id }) { conv ->
                            val peerId = conv.participantIds.firstOrNull { it != viewModel.currentUserId } ?: ""
                            val peer = usersById[peerId]
                            val peerName = peer?.displayName ?: conv.participantNames[peerId] ?: "BIHAN User"
                            val peerAvatar = peer?.avatarUrl ?: conv.participantAvatars[peerId]
                            val isTyping = peerId in conv.typingUids

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenConversation(conv.id, peerId) }
                                    .testTag("conversation_${conv.id}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BihanAvatar(
                                        imageUrl = peerAvatar,
                                        displayName = peerName,
                                        size = 48.dp,
                                        showOnlineDot = true,
                                        isOnline = peer?.online == true
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(peerName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (peer?.verified == true) VerifiedBlueBadge(size = 15.dp)
                                        }
                                        Text(
                                            text = if (isTyping) strings.typing else conv.lastMessageText.ifBlank { "Tap to chat" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isTyping) BihanBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = formatRelativeTime(conv.updatedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (calls.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = BihanBlue, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No call history", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Audio and video calls with BIHAN friends appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(calls, key = { it.id }) { call ->
                            val isOutgoing = call.callerId == viewModel.currentUserId
                            val peerId = if (isOutgoing) call.calleeId else call.callerId
                            val peerName = if (isOutgoing) call.calleeName else call.callerName
                            val peerAvatar = if (isOutgoing) call.calleeAvatarUrl else call.callerAvatarUrl
                            val peer = usersById[peerId]
                            val statusColor = when (call.statusEnum()) {
                                CallStatus.REJECTED, CallStatus.MISSED -> BihanRed
                                CallStatus.ACCEPTED, CallStatus.ENDED -> BihanEmerald
                                CallStatus.RINGING -> BihanBlue
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BihanAvatar(peerAvatar, peerName, size = 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(peerName, style = MaterialTheme.typography.titleSmall)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(
                                                imageVector = if (isOutgoing) Icons.Default.CallMade else Icons.Default.CallReceived,
                                                contentDescription = null,
                                                tint = statusColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${call.callType} • ${call.status} (${call.durationSeconds}s) • ${formatRelativeTime(call.createdAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (peer != null) {
                                        IconButton(onClick = { onStartCall(peer, CallType.AUDIO) }) {
                                            Icon(Icons.Default.Call, contentDescription = strings.audioCall, tint = BihanBlue)
                                        }
                                        IconButton(onClick = { onStartCall(peer, CallType.VIDEO) }) {
                                            Icon(Icons.Default.Videocam, contentDescription = strings.videoCall, tint = BihanBlue)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewChatDialog = true },
            containerColor = BihanBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(Icons.Default.AddComment, contentDescription = "Start new chat")
        }
    }

    if (showNewChatDialog) {
        val candidates = activeUsers.filter { it.userId != viewModel.currentUserId && it.userId !in blockedUids }
        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            title = { Text("Start Chat or Call") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other active users yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(candidates, key = { it.userId }) { peer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showNewChatDialog = false
                                        viewModel.openOrCreateConversation(peer) { convId ->
                                            onOpenConversation(convId, peer.userId)
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BihanAvatar(peer.avatarUrl, peer.displayName, size = 40.dp, showOnlineDot = true, isOnline = peer.online)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                        if (peer.verified) VerifiedBlueBadge(size = 14.dp)
                                    }
                                    Text("@${peer.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
