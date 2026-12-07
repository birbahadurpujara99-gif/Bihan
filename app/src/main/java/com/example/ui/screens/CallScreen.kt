package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.ui.components.BihanAvatar
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanEmerald
import com.example.ui.theme.BihanRed
import com.example.ui.viewmodel.BihanViewModel
import kotlinx.coroutines.delay

@Composable
fun CallScreen(
    viewModel: BihanViewModel,
    call: CallRecord,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isCaller = call.callerId == viewModel.currentUserId
    val peerName = if (isCaller) call.calleeName else call.callerName
    val peerAvatar = if (isCaller) call.calleeAvatarUrl else call.callerAvatarUrl
    val isVideo = call.callTypeEnum() == CallType.VIDEO
    val status = call.statusEnum()

    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraOn by remember { mutableStateOf(isVideo) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPerm = results[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(isVideo) {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (isVideo) add(Manifest.permission.CAMERA)
        }
        permLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(status) {
        if (status == CallStatus.ACCEPTED) {
            while (true) {
                delay(1000)
                elapsedSec++
            }
        } else if (status == CallStatus.REJECTED || status == CallStatus.ENDED || status == CallStatus.MISSED) {
            delay(900)
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B1F3A), BihanBlue.copy(alpha = 0.85f), Color(0xFF0A0F1E))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Local CameraX preview for Video Call when CAMERA permission is granted
        if (isVideo && cameraOn && hasCameraPerm) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .size(width = 116.dp, height = 164.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            runCatching {
                                val provider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().apply {
                                    setSurfaceProvider(previewView.surfaceProvider)
                                }
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_FRONT_CAMERA,
                                    preview
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BihanAvatar(peerAvatar, peerName, size = 108.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = peerName,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))
            val statusLabel = when (status) {
                CallStatus.RINGING -> if (isCaller) "Calling via BIHAN WebRTC..." else "Incoming ${call.callType} Call..."
                CallStatus.ACCEPTED -> String.format("%02d:%02d • Connected", elapsedSec / 60, elapsedSec % 60)
                CallStatus.REJECTED -> "Call Declined"
                CallStatus.ENDED -> "Call Ended"
                CallStatus.MISSED -> "Missed Call"
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.86f)
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Encrypted Firebase Signaling • ${call.callType}",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isCaller && status == CallStatus.RINGING) {
                IconButton(
                    onClick = { viewModel.rejectCall(call.id) },
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(BihanRed)
                        .testTag("reject_call_button")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "Reject call", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                IconButton(
                    onClick = { viewModel.acceptCall(call.id) },
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(BihanEmerald)
                        .testTag("accept_call_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Accept call", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            } else {
                IconButton(
                    onClick = { muted = !muted },
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (muted) Color.White else Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mute",
                        tint = if (muted) Color.Black else Color.White
                    )
                }

                if (isVideo) {
                    IconButton(
                        onClick = { cameraOn = !cameraOn },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (!cameraOn) Color.White else Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = if (cameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            contentDescription = "Toggle camera",
                            tint = if (!cameraOn) Color.Black else Color.White
                        )
                    }
                }

                IconButton(
                    onClick = { speakerOn = !speakerOn },
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (speakerOn) Color.White else Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Speaker",
                        tint = if (speakerOn) Color.Black else Color.White
                    )
                }

                IconButton(
                    onClick = {
                        viewModel.endCall(call.id, elapsedSec)
                        onClose()
                    },
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(BihanRed)
                        .testTag("end_call_button")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}
