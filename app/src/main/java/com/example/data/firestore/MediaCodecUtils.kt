package com.example.data.firestore

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object MediaCodecUtils {

    private const val MAX_IMAGE_DIM = 720
    private const val MAX_BASE64_LENGTH = 260_000

    suspend fun encodeImageUriToDataUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val scaled = scaleDownBitmap(original, MAX_IMAGE_DIM)
            var quality = 76
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 12
            } while (bytes.size > 160_000 && quality >= 28)

            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:image/jpeg;base64,$encoded"
            if (dataUri.length <= MAX_BASE64_LENGTH) dataUri else null
        }.getOrNull()
    }

    suspend fun extractVideoThumbnailDataUri(context: Context, uri: Uri): Pair<String?, Long?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                retriever.release()
                val thumbUri = frame?.let { bmp ->
                    val scaled = scaleDownBitmap(bmp, 600)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    val uriStr = "data:image/jpeg;base64,$b64"
                    if (uriStr.length <= MAX_BASE64_LENGTH) uriStr else null
                }
                thumbUri to (durationMs / 1000L).coerceAtLeast(1L)
            }.getOrDefault(null to null)
        }

    fun decodeDataUriToBitmap(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank() || !dataUri.startsWith("data:image")) return null
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex < 0) return null
        return runCatching {
            val bytes = Base64.decode(dataUri.substring(commaIndex + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun scaleDownBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun encodeAudioFileToDataUri(file: File): String? {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        if (bytes.isEmpty() || bytes.size > 180_000) return null
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:audio/mp4;base64,$encoded"
    }

    fun playAudioDataUri(
        context: Context,
        mediaUrl: String,
        onComplete: () -> Unit,
        onError: () -> Unit
    ): MediaPlayer? {
        return runCatching {
            val player = MediaPlayer()
            if (mediaUrl.startsWith("data:audio")) {
                val comma = mediaUrl.indexOf(',')
                if (comma < 0) {
                    onError()
                    return null
                }
                val bytes = Base64.decode(mediaUrl.substring(comma + 1), Base64.DEFAULT)
                val tempFile = File.createTempFile("bihan_audio_", ".m4a", context.cacheDir)
                FileOutputStream(tempFile).use { it.write(bytes) }
                player.setDataSource(tempFile.absolutePath)
                player.setOnCompletionListener {
                    tempFile.delete()
                    it.release()
                    onComplete()
                }
                player.setOnErrorListener { mp, _, _ ->
                    tempFile.delete()
                    mp.release()
                    onError()
                    true
                }
            } else {
                player.setDataSource(mediaUrl)
                player.setOnCompletionListener {
                    it.release()
                    onComplete()
                }
                player.setOnErrorListener { mp, _, _ ->
                    mp.release()
                    onError()
                    true
                }
            }
            player.prepareAsync()
            player.setOnPreparedListener { it.start() }
            player
        }.getOrElse {
            onError()
            null
        }
    }

    fun createVoiceRecorder(context: Context, outputFile: File): MediaRecorder? {
        return runCatching {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32_000)
                setAudioSamplingRate(16_000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            recorder
        }.getOrNull()
    }
}
