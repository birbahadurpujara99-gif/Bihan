package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firestore.MediaCodecUtils
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.localization.BihanStrings
import com.example.ui.components.BihanAvatar
import com.example.ui.components.BihanMediaImage
import com.example.ui.components.VerifiedBlueBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanEmerald
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: BihanViewModel,
    conversationId: String,
    peerId: String,
    strings: BihanStrings,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val peerProfile by viewModel.observeProfile(peerId).collectAsStateWithLifecycle(initialValue = null)
    val conversation by viewModel.observeConversation(conversationId).collectAsStateWithLifecycle(initialValue = null)
    val messages by viewModel.observeMessages(conversationId).collectAsStateWithLifecycle(initialValue = emptyList())

    var textInput by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordFile by remember { mutableStateOf<File?>(null) }
    var recordSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(messages) {
        viewModel.markMessagesRead(messages)
    }

    LaunchedEffect(textInput) {
        viewModel.setTyping(conversationId, textInput.isNotBlank())
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.setTyping(conversationId, false)
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val peer = peerProfile
        if (uri != null && peer != null) {
            scope.launch {
                val dataUri = MediaCodecUtils.encodeImageUriToDataUri(context, uri)
                if (dataUri != null) {
                    viewModel.sendMessage(peer, MessageType.PHOTO, "Photo", mediaUrl = dataUri)
                }
            }
        }
    }

    val voicePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val peer = peerProfile ?: return@rememberLauncherForActivityResult
        if (granted) {
            val f = File(context.cacheDir, "bihan_voice_${System.currentTimeMillis()}.m4a")
            val rec = MediaCodecUtils.createVoiceRecorder(context, f)
            if (rec != null) {
                recordFile = f
                recorder = rec
                isRecording = true
                recordSeconds = 0L
                scope.launch {
                    while (isRecording && recordSeconds < 12L) {
                        delay(1000)
                        if (isRecording) recordSeconds++
                    }
                    if (isRecording) {
                        runCatching { recorder?.stop() }
                        runCatching { recorder?.release() }
                        recorder = null
                        isRecording = false
                        val audioUri = MediaCodecUtils.encodeAudioFileToDataUri(f)
                        if (audioUri != null) {
                            viewModel.sendMessage(peer, MessageType.VOICE, "Voice note", audioUri, recordSeconds.coerceAtLeast(1L))
                        }
                    }
                }
            }
        }
    }

    val peerName = peerProfile?.displayName ?: conversation?.participantNames?.get(peerId) ?: "BIHAN Chat"
    val isPeerTyping = peerId in (conversation?.typingUids ?: emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onOpenProfile(peerId) }
                    ) {
                        BihanAvatar(
                            imageUrl = peerProfile?.avatarUrl,
                            displayName = peerName,
                            size = 38.dp,
                            showOnlineDot = true,
                            isOnline = peerProfile?.online == true
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(peerName, style = MaterialTheme.typography.titleSmall)
                                if (peerProfile?.verified == true) VerifiedBlueBadge(size = 14.dp)
                            }
                            Text(
                                text = when {
                                    isPeerTyping -> strings.typing
                                    peerProfile?.online == true -> strings.online
                                    else -> strings.offline
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPeerTyping || peerProfile?.online == true) BihanEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    peerProfile?.let { peer ->
                        IconButton(
                            onClick = { onStartCall(peer, CallType.AUDIO) },
                            modifier = Modifier.testTag("chat_audio_call_button")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = strings.audioCall, tint = BihanBlue)
                        }
                        IconButton(
                            onClick = { onStartCall(peer, CallType.VIDEO) },
                            modifier = Modifier.testTag("chat_video_call_button")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = strings.videoCall, tint = BihanBlue)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == viewModel.currentUserId
                    MessageBubble(
                        message = msg,
                        isMe = isMe,
                        onDelete = { viewModel.deleteMessage(msg.id) }
                    )
                }
            }

            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Send photo", tint = BihanBlue)
                    }

                    IconButton(
                        onClick = {
                            val peer = peerProfile ?: return@IconButton
                            if (isRecording) {
                                runCatching { recorder?.stop() }
                                runCatching { recorder?.release() }
                                recorder = null
                                isRecording = false
                                recordFile?.let { f ->
                                    val audioUri = MediaCodecUtils.encodeAudioFileToDataUri(f)
                                    if (audioUri != null) {
                                        viewModel.sendMessage(peer, MessageType.VOICE, "Voice note", audioUri, recordSeconds.coerceAtLeast(1L))
                                    }
                                }
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    voicePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    voicePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (isRecording) "Stop voice note" else "Record voice note",
                            tint = if (isRecording) BihanRed else BihanBlue
                        )
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = {
                            Text(if (isRecording) "Recording ${recordSeconds}s..." else strings.typeMessage)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp)
                    )

                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            val peer = peerProfile ?: return@IconButton
                            val txt = textInput.trim()
                            if (txt.isNotEmpty()) {
                                viewModel.sendMessage(peer, MessageType.TEXT, txt)
                                textInput = ""
                            }
                        },
                        enabled = textInput.isNotBlank() && peerProfile != null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(BihanBlue)
                            .testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMe: Boolean,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(message.id) {
        onDispose {
            player?.release()
            player = null
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isMe) BihanBlue else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMe) 16.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                if (message.deleted) {
                    Text(
                        text = "This message was deleted",
                        color = if (isMe) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontStyle = FontStyle.Italic,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    if (!message.mediaUrl.isNullOrBlank()) {
                        when (message.typeEnum()) {
                            MessageType.PHOTO -> {
                                BihanMediaImage(
                                    mediaUrl = message.mediaUrl,
                                    contentDescription = "Chat photo",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            MessageType.VOICE, MessageType.AUDIO -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        if (isPlaying) {
                                            player?.stop()
                                            player?.release()
                                            player = null
                                            isPlaying = false
                                        } else {
                                            isPlaying = true
                                            player = MediaCodecUtils.playAudioDataUri(
                                                context = context,
                                                mediaUrl = message.mediaUrl,
                                                onComplete = { isPlaying = false },
                                                onError = { isPlaying = false }
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play voice message",
                                        tint = if (isMe) Color.White else BihanBlue
                                    )
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = if (isMe) Color.White else BihanBlue
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${message.audioDurationSec ?: 1}s",
                                        color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }

                    if (message.text.isNotBlank() && message.typeEnum() != MessageType.VOICE) {
                        Text(
                            text = message.text,
                            color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatRelativeTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMe) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMe && !message.deleted) {
                        Icon(
                            imageVector = if (message.statusEnum() == DeliveryStatus.SENT) Icons.Default.Done else Icons.Default.DoneAll,
                            contentDescription = message.deliveryStatus,
                            tint = if (message.statusEnum() == DeliveryStatus.READ) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete message",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(14.dp)
                                .clickable(onClick = onDelete)
                        )
                    }
                }
            }
        }
    }
}
