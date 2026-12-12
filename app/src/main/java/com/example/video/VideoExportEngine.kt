package com.example.video

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import com.example.audio.AudioDspProcessor
import com.example.data.LocalMediaStore
import com.example.model.AvatarLayout
import com.example.model.StudioCatalog
import com.example.model.VideoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val TAG = "VideoExportEngine"
private const val FPS = 24
private const val AUDIO_SAMPLE_RATE = 24000
private const val AUDIO_BITRATE = 96_000
private const val VIDEO_BITRATE = 3_500_000

data class ExportedVideoResult(
    val localFile: File,
    val galleryUri: Uri?
)

private data class RenderSceneSegment(
    val index: Int,
    val caption: String,
    val narration: String,
    val cameraMotion: String,
    val emotion: String,
    val bitmap: Bitmap?,
    val durationMs: Long,
    val startMs: Long,
    val amplitudeEnvelope: FloatArray
)

/**
 * Renders a complete H.264 + AAC MP4 video on-device combining:
 * - Generated scene visuals with Ken Burns motion
 * - Animated talking presenter avatar synced to voice RMS amplitude
 * - Burned-in YouTube captions
 * - Synthesized voiceover narration audio track
 */
class VideoExportEngine(
    private val context: Context,
    private val mediaStore: LocalMediaStore
) {
    suspend fun exportProjectToMp4(
        project: VideoProject,
        onProgress: (Float, String) -> Unit
    ): ExportedVideoResult = withContext(Dispatchers.IO) {
        require(project.scenes.isNotEmpty()) { "El proyecto no tiene escenas para exportar." }

        val aspect = project.parsedAspectRatio
        val width = aspect.width
        val height = aspect.height
        val outputFile = mediaStore.exportFile(project.id)
        if (outputFile.exists()) outputFile.delete()
        outputFile.parentFile?.mkdirs()

        onProgress(0.05f, "Preparando escenas y pista de voz...")

        // 1. Load avatar bitmap
        val avatarBitmap = loadAvatarBitmap(project.avatarId)

        // 2. Load each scene's bitmap & audio WAV
        val wavInputs = mutableListOf<Pair<File?, Long>>()
        val segments = mutableListOf<RenderSceneSegment>()
        var cursorMs = 0L

        for ((idx, scene) in project.scenes.withIndex()) {
            val imgFile = mediaStore.sceneImageFile(project.id, idx)
            val sceneBitmap = if (imgFile.exists()) BitmapFactory.decodeFile(imgFile.absolutePath) else null
            val audioFile = mediaStore.sceneAudioFile(project.id, idx)
            val audioData = if (audioFile.exists()) AudioDspProcessor.readWavFile(audioFile) else null
            val durationMs = (audioData?.durationMs ?: (scene.durationSec * 1000L)).coerceAtLeast(2000L)
            val envelope = if (audioData != null && audioData.samples.isNotEmpty()) {
                AudioDspProcessor.extractAmplitudeEnvelope(audioData.samples, audioData.sampleRate, binMs = 40)
            } else {
                FloatArray(1) { 0f }
            }

            wavInputs.add((if (audioFile.exists()) audioFile else null) to durationMs)
            segments.add(
                RenderSceneSegment(
                    index = idx,
                    caption = scene.caption.ifBlank { scene.narration.take(70) },
                    narration = scene.narration,
                    cameraMotion = scene.cameraMotion,
                    emotion = scene.emotion,
                    bitmap = sceneBitmap,
                    durationMs = durationMs,
                    startMs = cursorMs,
                    amplitudeEnvelope = envelope
                )
            )
            cursorMs += durationMs
        }

        val totalDurationMs = cursorMs.coerceAtLeast(2000L)
        val mergedPcm = AudioDspProcessor.concatSceneWavs(wavInputs, AUDIO_SAMPLE_RATE)

        // 3. Configure Video Encoder (H.264), Audio Encoder (AAC), and MediaMuxer
        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            AUDIO_SAMPLE_RATE,
            1
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        try {
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            audioEncoder.start()

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()

            // Wait briefly for both encoders to emit OUTPUT_FORMAT_CHANGED as we pump frames
            val totalFrames = max(1, ((totalDurationMs * FPS) / 1000L).toInt())
            val audioBytes = AudioDspProcessor.shortsToPcmBytes(mergedPcm)
            var audioBytePos = 0
            var audioEosSent = false
            var audioDone = false
            var videoDone = false

            fun tryStartMuxer() {
                if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                    muxer.start()
                    muxerStarted = true
                }
            }

            fun drainEncoder(
                encoder: MediaCodec,
                info: MediaCodec.BufferInfo,
                isVideo: Boolean
            ): Boolean {
                var reachedEos = false
                while (true) {
                    val outIndex = encoder.dequeueOutputBuffer(info, 2000L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFormat = encoder.outputFormat
                            if (isVideo) {
                                videoTrackIndex = muxer.addTrack(newFormat)
                            } else {
                                audioTrackIndex = muxer.addTrack(newFormat)
                            }
                            tryStartMuxer()
                        }
                        outIndex >= 0 -> {
                            val encodedData = encoder.getOutputBuffer(outIndex)
                            if (encodedData != null && info.size > 0 &&
                                (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                muxerStarted
                            ) {
                                encodedData.position(info.offset)
                                encodedData.limit(info.offset + info.size)
                                val track = if (isVideo) videoTrackIndex else audioTrackIndex
                                muxer.writeSampleData(track, encodedData, info)
                            }
                            encoder.releaseOutputBuffer(outIndex, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                reachedEos = true
                                break
                            }
                        }
                    }
                }
                return reachedEos
            }

            fun pumpAudioChunk() {
                if (audioEosSent) return
                val inIndex = audioEncoder.dequeueInputBuffer(2000L)
                if (inIndex >= 0) {
                    val inputBuffer = audioEncoder.getInputBuffer(inIndex) ?: return
                    inputBuffer.clear()
                    if (audioBytePos >= audioBytes.size) {
                        val ptsUs = (mergedPcm.size.toLong() * 1_000_000L) / AUDIO_SAMPLE_RATE.toLong()
                        audioEncoder.queueInputBuffer(
                            inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        audioEosSent = true
                    } else {
                        val chunkLen = min(inputBuffer.capacity(), audioBytes.size - audioBytePos)
                        inputBuffer.put(audioBytes, audioBytePos, chunkLen)
                        val sampleIndex = audioBytePos / 2
                        val ptsUs = (sampleIndex.toLong() * 1_000_000L) / AUDIO_SAMPLE_RATE.toLong()
                        audioEncoder.queueInputBuffer(inIndex, 0, chunkLen, ptsUs, 0)
                        audioBytePos += chunkLen
                    }
                }
            }

            // Prime audio format first so muxer can start immediately once first video frame arrives
            repeat(8) {
                pumpAudioChunk()
                if (drainEncoder(audioEncoder, audioBufferInfo, isVideo = false)) {
                    audioDone = true
                }
            }

            onProgress(0.12f, "Renderizando video HD (${width}×${height})...")

            for (frameIdx in 0 until totalFrames) {
                val frameTimeMs = (frameIdx.toLong() * 1000L) / FPS.toLong()
                val seg = segments.lastOrNull { frameTimeMs >= it.startMs } ?: segments.first()
                val segElapsedMs = (frameTimeMs - seg.startMs).coerceIn(0L, seg.durationMs)
                val segProgress = segElapsedMs.toFloat() / seg.durationMs.coerceAtLeast(1L).toFloat()
                val ampBin = ((segElapsedMs / 40L).toInt()).coerceIn(0, seg.amplitudeEnvelope.lastIndex)
                val amplitude = seg.amplitudeEnvelope[ampBin]

                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    drawVideoFrame(
                        canvas = canvas,
                        width = width,
                        height = height,
                        segment = seg,
                        progress = segProgress,
                        amplitude = amplitude,
                        avatarBitmap = avatarBitmap,
                        avatarLayout = project.parsedAvatarLayout,
                        projectTitle = project.title
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                // Interleave audio encoding and draining
                repeat(4) {
                    if (!audioEosSent) pumpAudioChunk()
                    if (!audioDone && drainEncoder(audioEncoder, audioBufferInfo, isVideo = false)) {
                        audioDone = true
                    }
                }
                if (!videoDone && drainEncoder(videoEncoder, videoBufferInfo, isVideo = true)) {
                    videoDone = true
                }

                if (frameIdx % 12 == 0) {
                    val pct = 0.12f + 0.78f * (frameIdx.toFloat() / totalFrames.toFloat())
                    onProgress(pct, "Codificando escena ${seg.index + 1} de ${segments.size}...")
                }
            }

            videoEncoder.signalEndOfInputStream()

            // Flush remaining audio and video buffers
            var flushAttempts = 0
            while ((!videoDone || !audioDone) && flushAttempts < 2000) {
                if (!audioEosSent) pumpAudioChunk()
                if (!videoDone && drainEncoder(videoEncoder, videoBufferInfo, isVideo = true)) {
                    videoDone = true
                }
                if (!audioDone && drainEncoder(audioEncoder, audioBufferInfo, isVideo = false)) {
                    audioDone = true
                }
                flushAttempts++
            }

            inputSurface.release()
        } finally {
            try { videoEncoder.stop() } catch (_: Exception) {}
            try { videoEncoder.release() } catch (_: Exception) {}
            try { audioEncoder.stop() } catch (_: Exception) {}
            try { audioEncoder.release() } catch (_: Exception) {}
            try {
                if (muxerStarted) muxer.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Muxer stop warning", e)
            }
            try { muxer.release() } catch (_: Exception) {}
            segments.forEach { it.bitmap?.recycle() }
            avatarBitmap?.recycle()
        }

        onProgress(0.95f, "Guardando en Galería (Movies/CineGuion)...")
        val galleryUri = saveToMediaStore(outputFile, project.title)
        onProgress(1.0f, "¡Video MP4 exportado con éxito!")
        ExportedVideoResult(localFile = outputFile, galleryUri = galleryUri)
    }

    private fun drawVideoFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        segment: RenderSceneSegment,
        progress: Float,
        amplitude: Float,
        avatarBitmap: Bitmap?,
        avatarLayout: AvatarLayout,
        projectTitle: String
    ) {
        // 1. Background obsidian gradient fallback
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bgPaint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            Color.parseColor("#10121B"),
            Color.parseColor("#1D2233"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Scene visual with smooth Ken Burns zoom/pan
        val sceneBmp = segment.bitmap
        if (sceneBmp != null) {
            canvas.save()
            val scale = when (segment.cameraMotion) {
                "ZOOM_OUT" -> 1.14f - 0.12f * progress
                "PAN_LEFT", "PAN_RIGHT" -> 1.12f
                else -> 1.02f + 0.12f * progress
            }
            val dx = when (segment.cameraMotion) {
                "PAN_LEFT" -> (0.04f - 0.08f * progress) * width
                "PAN_RIGHT" -> (-0.04f + 0.08f * progress) * width
                else -> 0f
            }
            canvas.translate(width / 2f + dx, height / 2f)
            canvas.scale(scale, scale)
            canvas.translate(-width / 2f, -height / 2f)

            val srcRatio = sceneBmp.width.toFloat() / sceneBmp.height.toFloat()
            val dstRatio = width.toFloat() / height.toFloat()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (sceneBmp.height * dstRatio).toInt()
                val left = (sceneBmp.width - cropW) / 2
                Rect(left, 0, left + cropW, sceneBmp.height)
            } else {
                val cropH = (sceneBmp.width / dstRatio).toInt()
                val top = (sceneBmp.height - cropH) / 2
                Rect(0, top, sceneBmp.width, top + cropH)
            }
            canvas.drawBitmap(sceneBmp, srcRect, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        // 3. Bottom cinematic scrim for subtitle readability
        val scrimPaint = Paint()
        scrimPaint.shader = LinearGradient(
            0f, height * 0.58f, 0f, height.toFloat(),
            Color.TRANSPARENT, Color.argb(225, 10, 12, 18),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, height * 0.58f, width.toFloat(), height.toFloat(), scrimPaint)

        // 4. Talking Avatar Overlay synced to voice amplitude
        if (avatarBitmap != null && avatarLayout != AvatarLayout.HIDDEN) {
            drawTalkingAvatar(canvas, width, height, avatarBitmap, avatarLayout, amplitude, progress)
        }

        // 5. Burned-in YouTube Caption Banner
        drawSubtitleOverlay(canvas, width, height, segment.caption)

        // 6. Subtle top-left studio badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 16, 18, 28)
        }
        val titleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = min(width, height) * 0.028f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val shortTitle = projectTitle.take(36)
        val textW = titleTextPaint.measureText(shortTitle)
        val padX = width * 0.025f
        val padY = height * 0.025f
        val pillRect = RectF(padX, padY, padX + textW + 44f, padY + titleTextPaint.textSize + 24f)
        canvas.drawRoundRect(pillRect, 18f, 18f, badgePaint)
        canvas.drawText(shortTitle, pillRect.left + 22f, pillRect.bottom - 14f, titleTextPaint)
    }

    private fun drawTalkingAvatar(
        canvas: Canvas,
        width: Int,
        height: Int,
        avatar: Bitmap,
        layout: AvatarLayout,
        amplitude: Float,
        progress: Float
    ) {
        val speakPulse = amplitude.coerceIn(0f, 1f)
        val bobY = -speakPulse * 8f + sin(progress * 12f) * 2.5f
        val scaleBounce = 1f + speakPulse * 0.035f

        val baseSize = when (layout) {
            AvatarLayout.HOST_FOCUS -> min(width, height) * 0.44f
            AvatarLayout.SPLIT_SCREEN -> min(width, height) * 0.36f
            else -> min(width, height) * 0.28f
        }
        val margin = min(width, height) * 0.045f
        val rect = when (layout) {
            AvatarLayout.HOST_FOCUS -> RectF(
                (width - baseSize) / 2f,
                height * 0.20f + bobY,
                (width + baseSize) / 2f,
                height * 0.20f + baseSize + bobY
            )
            AvatarLayout.SPLIT_SCREEN -> RectF(
                margin,
                (height - baseSize) / 2f + bobY,
                margin + baseSize,
                (height + baseSize) / 2f + bobY
            )
            else -> RectF(
                width - baseSize - margin,
                height - baseSize - height * 0.16f + bobY,
                width - margin,
                height - height * 0.16f + bobY
            )
        }

        val cx = rect.centerX()
        val cy = rect.centerY()
        val radius = rect.width() / 2f

        // Voice-reactive studio glow ring
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f + speakPulse * 10f
            color = if (speakPulse > 0.15f) Color.parseColor("#2EE5C5") else Color.parseColor("#FF3D57")
            alpha = (160 + (speakPulse * 95).toInt()).coerceIn(0, 255)
        }
        canvas.drawCircle(cx, cy, radius + 6f + speakPulse * 6f, glowPaint)

        // Clipped circular avatar portrait with talking micro-zoom
        canvas.save()
        val clipPath = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        canvas.translate(cx, cy)
        canvas.scale(scaleBounce, scaleBounce)
        canvas.translate(-cx, -cy)
        canvas.drawBitmap(avatar, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()

        // Mini voice equalizer bars under avatar when speaking
        if (speakPulse > 0.06f) {
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EE5C5")
                strokeCap = Paint.Cap.ROUND
                strokeWidth = 6f
            }
            val barBaseY = rect.bottom + 20f
            for (i in -2..2) {
                val factor = 1f - abs(i) * 0.22f
                val h = 6f + speakPulse * 24f * factor
                val bx = cx + i * 14f
                canvas.drawLine(bx, barBaseY - h / 2f, bx, barBaseY + h / 2f, barPaint)
            }
        }
    }

    private fun drawSubtitleOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        caption: String
    ) {
        if (caption.isBlank()) return
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = min(width, height) * 0.046f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(6f, 0f, 3f, Color.BLACK)
        }
        val maxTextWidth = (width * 0.84f).toInt().coerceAtLeast(200)
        val layout = StaticLayout.Builder.obtain(caption, 0, caption.length, textPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .build()

        val boxH = layout.height + 36f
        val left = (width - maxTextWidth) / 2f - 24f
        val top = height - boxH - height * 0.045f
        val bgRect = RectF(left, top, left + maxTextWidth + 48f, top + boxH)
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 12, 14, 22)
        }
        canvas.drawRoundRect(bgRect, 20f, 20f, boxPaint)

        canvas.save()
        canvas.translate((width - maxTextWidth) / 2f, top + 18f)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun loadAvatarBitmap(avatarId: String): Bitmap? {
        val preset = StudioCatalog.presetAvatars.firstOrNull { it.id == avatarId }
        if (preset?.drawableRes != null) {
            return BitmapFactory.decodeResource(context.resources, preset.drawableRes)
        }
        val customFile = mediaStore.customAvatarFile(avatarId)
        return if (customFile.exists()) BitmapFactory.decodeFile(customFile.absolutePath) else null
    }

    private fun saveToMediaStore(sourceFile: File, title: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "video" }
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "CineGuion_${safeName}_${System.currentTimeMillis()}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/CineGuion")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            Log.e(TAG, "Error saving MP4 to MediaStore", e)
            null
        }
    }
}
