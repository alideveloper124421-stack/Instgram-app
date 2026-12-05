package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.example.audio.PopSoundSynthesizer
import com.example.model.BackgroundMode
import com.example.model.ExportState
import com.example.model.GameplayCutMode
import com.example.model.TimelinePlan
import com.example.renderer.DmCanvasRenderer
import com.example.video.BackgroundVideoProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

class DmVideoExporter(private val context: Context) {

    suspend fun exportVideo(
        plan: TimelinePlan,
        backgroundMode: BackgroundMode,
        popSoundEnabled: Boolean,
        avatarBitmap: Bitmap?,
        images: Map<String, Bitmap>,
        popSoundSynthesizer: PopSoundSynthesizer,
        gameplayCutMode: GameplayCutMode = GameplayCutMode.SPEAKER_TURN,
        backgroundVideoUri: Uri? = null,
        sfxVolume: Float = 0.85f,
        onProgress: (Float, String) -> Unit
    ): ExportState = withContext(Dispatchers.Default) {
        if (plan.events.isEmpty() || plan.totalDurationMs <= 0L) {
            return@withContext ExportState.Error("Add at least one valid script line before exporting.")
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val timestamp = System.currentTimeMillis()

        return@withContext try {
            if (backgroundMode == BackgroundMode.TRANSPARENT) {
                val outZip = File(exportDir, "dm_overlay_alpha_$timestamp.zip")
                exportAlphaPngSequenceZip(
                    outZip = outZip,
                    plan = plan,
                    popSoundEnabled = popSoundEnabled,
                    avatarBitmap = avatarBitmap,
                    images = images,
                    popSoundSynthesizer = popSoundSynthesizer,
                    sfxVolume = sfxVolume,
                    onProgress = onProgress
                )
                val savedUri = saveFileToDownloads(
                    file = outZip,
                    displayName = outZip.name,
                    mimeType = "application/zip"
                )
                ExportState.Success(
                    mediaUri = savedUri,
                    shareFile = outZip,
                    mimeType = "application/zip",
                    formatLabel = "RGBA Alpha Frames (.zip)",
                    message = "Exported 60fps RGBA transparent frames + synced audio."
                )
            } else {
                val outMp4 = File(exportDir, "dm_overlay_$timestamp.mp4")
                exportMp4(
                    outMp4 = outMp4,
                    plan = plan,
                    backgroundMode = backgroundMode,
                    popSoundEnabled = popSoundEnabled,
                    avatarBitmap = avatarBitmap,
                    images = images,
                    popSoundSynthesizer = popSoundSynthesizer,
                    gameplayCutMode = gameplayCutMode,
                    backgroundVideoUri = backgroundVideoUri,
                    sfxVolume = sfxVolume,
                    onProgress = onProgress
                )
                val savedUri = saveVideoToGallery(
                    file = outMp4,
                    displayName = outMp4.name
                )
                ExportState.Success(
                    mediaUri = savedUri,
                    shareFile = outMp4,
                    mimeType = "video/mp4",
                    formatLabel = "1080×1920 60fps MP4",
                    message = "Saved synced 60fps MP4 to Movies/DM Studio."
                )
            }
        } catch (t: Throwable) {
            ExportState.Error(t.message ?: "Video export failed.")
        }
    }

    private fun exportMp4(
        outMp4: File,
        plan: TimelinePlan,
        backgroundMode: BackgroundMode,
        popSoundEnabled: Boolean,
        avatarBitmap: Bitmap?,
        images: Map<String, Bitmap>,
        popSoundSynthesizer: PopSoundSynthesizer,
        gameplayCutMode: GameplayCutMode,
        backgroundVideoUri: Uri?,
        sfxVolume: Float,
        onProgress: (Float, String) -> Unit
    ) {
        val fps = 60
        val totalFrames = max(1, ((plan.totalDurationMs / 1000.0) * fps).roundToInt())
        val renderer = DmCanvasRenderer(context)

        // Try 1080x1920 first; fall back to 720x1280 if hardware encoder limits resolution
        val resolutions = listOf(1080 to 1920, 720 to 1280)
        var lastException: Throwable? = null

        for ((width, height) in resolutions) {
            try {
                encodeMp4WithResolution(
                    outMp4 = outMp4,
                    width = width,
                    height = height,
                    fps = fps,
                    totalFrames = totalFrames,
                    plan = plan,
                    backgroundMode = backgroundMode,
                    popSoundEnabled = popSoundEnabled,
                    avatarBitmap = avatarBitmap,
                    images = images,
                    popSoundSynthesizer = popSoundSynthesizer,
                    gameplayCutMode = gameplayCutMode,
                    backgroundVideoUri = backgroundVideoUri,
                    sfxVolume = sfxVolume,
                    renderer = renderer,
                    onProgress = onProgress
                )
                return
            } catch (t: Throwable) {
                lastException = t
                if (outMp4.exists()) outMp4.delete()
            }
        }
        throw lastException ?: IllegalStateException("Unable to initialize H.264 encoder.")
    }

    private fun encodeMp4WithResolution(
        outMp4: File,
        width: Int,
        height: Int,
        fps: Int,
        totalFrames: Int,
        plan: TimelinePlan,
        backgroundMode: BackgroundMode,
        popSoundEnabled: Boolean,
        avatarBitmap: Bitmap?,
        images: Map<String, Bitmap>,
        popSoundSynthesizer: PopSoundSynthesizer,
        gameplayCutMode: GameplayCutMode,
        backgroundVideoUri: Uri?,
        sfxVolume: Float,
        renderer: DmCanvasRenderer,
        onProgress: (Float, String) -> Unit
    ) {
        val videoMime = MediaFormat.MIMETYPE_VIDEO_AVC
        val videoFormat = MediaFormat.createVideoFormat(videoMime, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, if (width >= 1080) 8_000_000 else 4_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val videoEncoder = MediaCodec.createEncoderByType(videoMime)
        videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = videoEncoder.createInputSurface()
        videoEncoder.start()

        val muxer = MediaMuxer(outMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        // Configure optional AAC Audio encoder
        val audioMime = MediaFormat.MIMETYPE_AUDIO_AAC
        val sampleRate = PopSoundSynthesizer.SAMPLE_RATE
        val audioFormat = MediaFormat.createAudioFormat(audioMime, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val audioEncoder = MediaCodec.createEncoderByType(audioMime)
        audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioEncoder.start()

        val eglHelper = EglSurfaceRenderer(inputSurface, width, height)
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)
        val videoProcessor = BackgroundVideoProcessor(context)
        val bgSampler = if (backgroundMode == BackgroundMode.GAMEPLAY_CUTS && backgroundVideoUri != null) {
            videoProcessor.openExportSampler(backgroundVideoUri, width, height)
        } else {
            null
        }

        try {
            eglHelper.makeCurrent()

            val videoBufferInfo = MediaCodec.BufferInfo()
            val frameDurationNs = 1_000_000_000L / fps

            for (frameIdx in 0 until totalFrames) {
                val timeMs = (frameIdx * 1000L) / fps
                val bgFrame = if (bgSampler != null) {
                    val srcMs = videoProcessor.computeSourceTimeMs(timeMs, plan, gameplayCutMode, bgSampler.durationMs)
                    bgSampler.getFrameAtSourceMs(srcMs)
                } else {
                    null
                }
                renderer.renderFrame(
                    canvas = frameCanvas,
                    outputWidth = width,
                    outputHeight = height,
                    timeMs = timeMs,
                    plan = plan,
                    backgroundMode = backgroundMode,
                    avatarBitmap = avatarBitmap,
                    images = images,
                    showSafeZoneGuide = false,
                    gameplayCutMode = gameplayCutMode,
                    backgroundVideoFrame = bgFrame
                )

                val ptsNs = frameIdx * frameDurationNs
                eglHelper.drawBitmap(frameBitmap, ptsNs)

                // Drain available video output (without starting muxer until audio format is also ready, or buffer)
                val vTrack = drainEncoder(
                    encoder = videoEncoder,
                    bufferInfo = videoBufferInfo,
                    muxer = muxer,
                    trackIndex = videoTrackIndex,
                    muxerStarted = muxerStarted,
                    endOfStream = false
                ) { format ->
                    videoTrackIndex = muxer.addTrack(format)
                    if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                        muxer.start()
                        muxerStarted = true
                    }
                    videoTrackIndex
                }
                videoTrackIndex = vTrack

                // Also pump audio encoder slightly if muxer not started yet
                if (!muxerStarted) {
                    val aInfo = MediaCodec.BufferInfo()
                    audioTrackIndex = drainEncoder(
                        encoder = audioEncoder,
                        bufferInfo = aInfo,
                        muxer = muxer,
                        trackIndex = audioTrackIndex,
                        muxerStarted = muxerStarted,
                        endOfStream = false
                    ) { format ->
                        audioTrackIndex = muxer.addTrack(format)
                        if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                            muxer.start()
                            muxerStarted = true
                        }
                        audioTrackIndex
                    }
                }

                if (frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
                    val pct = (frameIdx + 1).toFloat() / totalFrames.toFloat()
                    onProgress(pct * 0.82f, "Rendering 60fps frames (${frameIdx + 1}/$totalFrames)")
                }
            }

            // First feed & encode full AAC audio track so audioFormat becomes known before finishing muxer
            onProgress(0.86f, "Mixing voices, auto-SFX & pop audio...")
            val mixedPcm = buildMixedPcm(
                totalDurationMs = plan.totalDurationMs,
                plan = plan,
                popSoundEnabled = popSoundEnabled,
                popSamples = popSoundSynthesizer.pcmSamples,
                sfxVolume = sfxVolume
            )

            val audioBufferInfo = MediaCodec.BufferInfo()
            var pcmOffset = 0
            val chunkSamples = 1024
            var audioEosSent = false
            var audioDone = false
            var videoEosSent = false
            var videoDone = false

            while (!audioDone || !videoDone) {
                if (!videoEosSent) {
                    videoEncoder.signalEndOfInputStream()
                    videoEosSent = true
                }

                if (!audioEosSent) {
                    val inIdx = audioEncoder.dequeueInputBuffer(5_000)
                    if (inIdx >= 0) {
                        val inputBuf = audioEncoder.getInputBuffer(inIdx)!!
                        inputBuf.clear()
                        if (pcmOffset >= mixedPcm.size) {
                            val ptsUs = (pcmOffset.toLong() * 1_000_000L) / sampleRate
                            audioEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            audioEosSent = true
                        } else {
                            val count = minOf(chunkSamples, mixedPcm.size - pcmOffset, inputBuf.remaining() / 2)
                            for (s in 0 until count) {
                                val sample = mixedPcm[pcmOffset + s]
                                inputBuf.put((sample.toInt() and 0xFF).toByte())
                                inputBuf.put(((sample.toInt() shr 8) and 0xFF).toByte())
                            }
                            val ptsUs = (pcmOffset.toLong() * 1_000_000L) / sampleRate
                            audioEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                            pcmOffset += count
                        }
                    }
                }

                if (!videoDone) {
                    val res = drainStep(
                        encoder = videoEncoder,
                        bufferInfo = videoBufferInfo,
                        muxer = muxer,
                        currentTrackIndex = videoTrackIndex,
                        muxerStarted = muxerStarted,
                        onFormatChanged = { format ->
                            if (videoTrackIndex < 0) {
                                videoTrackIndex = muxer.addTrack(format)
                                if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                                    muxer.start()
                                    muxerStarted = true
                                }
                            }
                            videoTrackIndex
                        }
                    )
                    videoTrackIndex = res.first
                    videoDone = res.second
                }

                if (!audioDone) {
                    val res = drainStep(
                        encoder = audioEncoder,
                        bufferInfo = audioBufferInfo,
                        muxer = muxer,
                        currentTrackIndex = audioTrackIndex,
                        muxerStarted = muxerStarted,
                        onFormatChanged = { format ->
                            if (audioTrackIndex < 0) {
                                audioTrackIndex = muxer.addTrack(format)
                                if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                                    muxer.start()
                                    muxerStarted = true
                                }
                            }
                            audioTrackIndex
                        }
                    )
                    audioTrackIndex = res.first
                    audioDone = res.second
                }
            }

            onProgress(1f, "Finalizing MP4...")
        } finally {
            bgSampler?.release()
            frameBitmap.recycle()
            eglHelper.release()
            try {
                videoEncoder.stop()
            } catch (_: Throwable) {
            }
            videoEncoder.release()
            try {
                audioEncoder.stop()
            } catch (_: Throwable) {
            }
            audioEncoder.release()
            try {
                if (muxerStarted) muxer.stop()
            } catch (_: Throwable) {
            }
            muxer.release()
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        trackIndex: Int,
        muxerStarted: Boolean,
        endOfStream: Boolean,
        onFormatChanged: (MediaFormat) -> Int
    ): Int {
        var currentTrack = trackIndex
        while (true) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, 0)
            when {
                status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (currentTrack < 0) {
                        currentTrack = onFormatChanged(encoder.outputFormat)
                    }
                }
                status >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(status)
                    if (encodedData != null) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0 && muxerStarted && currentTrack >= 0) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(currentTrack, encodedData, bufferInfo)
                        }
                    }
                    encoder.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    if (!muxerStarted) break
                }
            }
        }
        return currentTrack
    }

    private fun drainStep(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        currentTrackIndex: Int,
        muxerStarted: Boolean,
        onFormatChanged: (MediaFormat) -> Int
    ): Pair<Int, Boolean> {
        var trackIdx = currentTrackIndex
        var sawEos = false
        while (true) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, 2_000)
            when {
                status == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    trackIdx = onFormatChanged(encoder.outputFormat)
                }
                status >= 0 -> {
                    val data = encoder.getOutputBuffer(status)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        bufferInfo.size = 0
                    }
                    if (data != null && bufferInfo.size > 0) {
                        if (!muxerStarted) {
                            // Wait until muxer starts (both tracks registered) without dropping key frames
                            // Note: Surface video won't deliver frames after EOS if dropped, so we only reach here
                            // while waiting for the second track's INFO_OUTPUT_FORMAT_CHANGED
                            encoder.releaseOutputBuffer(status, false)
                            break
                        }
                        data.position(bufferInfo.offset)
                        data.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIdx, data, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawEos = true
                        break
                    }
                }
            }
        }
        return trackIdx to sawEos
    }

    private fun buildMixedPcm(
        totalDurationMs: Long,
        plan: TimelinePlan,
        popSoundEnabled: Boolean,
        popSamples: ShortArray,
        sfxVolume: Float
    ): ShortArray {
        val sampleRate = PopSoundSynthesizer.SAMPLE_RATE
        val totalSamples = max(1, ((totalDurationMs * sampleRate) / 1000L).toInt())
        val accum = IntArray(totalSamples)
        val hasVoices = plan.events.any { it.alignment?.pcm != null }
        val hasSfx = plan.events.any { it.sfxPcm != null }
        val popWeight = if (hasVoices || hasSfx) 0.50f else 1.0f

        plan.events.forEach { event ->
            val startSample = ((event.appearMs * sampleRate) / 1000L).toInt()

            if (popSoundEnabled) {
                for (i in popSamples.indices) {
                    val targetIdx = startSample + i
                    if (targetIdx in accum.indices) {
                        accum[targetIdx] += (popSamples[i] * popWeight).toInt()
                    }
                }
            }

            val sfxPcm = event.sfxPcm
            if (sfxPcm != null && sfxPcm.isNotEmpty() && sfxVolume > 0.01f) {
                val maxSfxSamples = minOf(sfxPcm.size, sampleRate * 4)
                val fadeOutSamples = minOf(440, maxSfxSamples / 8)
                for (i in 0 until maxSfxSamples) {
                    val targetIdx = startSample + i
                    if (targetIdx in accum.indices) {
                        val env = if (fadeOutSamples > 0 && i > maxSfxSamples - fadeOutSamples) {
                            (maxSfxSamples - i).toFloat() / fadeOutSamples
                        } else {
                            1.0f
                        }
                        accum[targetIdx] += (sfxPcm[i] * sfxVolume * env).toInt()
                    }
                }
            }

            val align = event.alignment
            val voicePcm = align?.pcm
            if (voicePcm != null && voicePcm.isNotEmpty()) {
                val srcStart = (align.sourceStartSec * sampleRate).toInt().coerceIn(0, voicePcm.size)
                val srcEnd = (align.sourceEndSec * sampleRate).toInt().coerceIn(srcStart, voicePcm.size)
                val sliceLen = srcEnd - srcStart
                val fadeSamples = minOf(660, sliceLen / 6) // ~15ms edge fade
                for (i in 0 until sliceLen) {
                    val targetIdx = startSample + i
                    if (targetIdx in accum.indices) {
                        var env = 1.0f
                        if (fadeSamples > 0) {
                            if (i < fadeSamples) env = i.toFloat() / fadeSamples
                            else if (i > sliceLen - fadeSamples) env = (sliceLen - i).toFloat() / fadeSamples
                        }
                        accum[targetIdx] += (voicePcm[srcStart + i] * env).toInt()
                    }
                }
            }
        }

        return ShortArray(totalSamples) { idx ->
            accum[idx].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun exportAlphaPngSequenceZip(
        outZip: File,
        plan: TimelinePlan,
        popSoundEnabled: Boolean,
        avatarBitmap: Bitmap?,
        images: Map<String, Bitmap>,
        popSoundSynthesizer: PopSoundSynthesizer,
        sfxVolume: Float,
        onProgress: (Float, String) -> Unit
    ) {
        val fps = 60
        val width = 1080
        val height = 1920
        val totalFrames = max(1, ((plan.totalDurationMs / 1000.0) * fps).roundToInt())
        val renderer = DmCanvasRenderer(context)
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zipOut ->
                for (frameIdx in 0 until totalFrames) {
                    val timeMs = (frameIdx * 1000L) / fps
                    renderer.renderFrame(
                        canvas = frameCanvas,
                        outputWidth = width,
                        outputHeight = height,
                        timeMs = timeMs,
                        plan = plan,
                        backgroundMode = BackgroundMode.TRANSPARENT,
                        avatarBitmap = avatarBitmap,
                        images = images,
                        showSafeZoneGuide = false
                    )
                    val entryName = "frames/frame_%04d.png".format(frameIdx)
                    zipOut.putNextEntry(ZipEntry(entryName))
                    frameBitmap.compress(Bitmap.CompressFormat.PNG, 100, zipOut)
                    zipOut.closeEntry()

                    if (frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
                        val pct = (frameIdx + 1).toFloat() / totalFrames.toFloat()
                        onProgress(pct * 0.92f, "Rendering RGBA alpha frames (${frameIdx + 1}/$totalFrames)")
                    }
                }

                val hasAudio = popSoundEnabled || plan.events.any { it.alignment?.pcm != null || it.sfxPcm != null }
                if (hasAudio) {
                    onProgress(0.96f, "Adding mixed WAV audio track...")
                    val pcm = buildMixedPcm(
                        totalDurationMs = plan.totalDurationMs,
                        plan = plan,
                        popSoundEnabled = popSoundEnabled,
                        popSamples = popSoundSynthesizer.pcmSamples,
                        sfxVolume = sfxVolume
                    )
                    zipOut.putNextEntry(ZipEntry("chatvid_mixed_audio.wav"))
                    writeWav(pcm, PopSoundSynthesizer.SAMPLE_RATE, zipOut)
                    zipOut.closeEntry()
                }
            }
            onProgress(1f, "Archive ready!")
        } finally {
            frameBitmap.recycle()
        }
    }

    private fun writeWav(pcm: ShortArray, sampleRate: Int, out: java.io.OutputStream) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataSize)
        out.write(header.array())

        val buf = ByteBuffer.allocate(minOf(8192, dataSize)).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            if (buf.remaining() < 2) {
                out.write(buf.array(), 0, buf.position())
                buf.clear()
            }
            buf.putShort(sample)
        }
        if (buf.position() > 0) {
            out.write(buf.array(), 0, buf.position())
        }
    }

    private fun saveVideoToGallery(file: File, displayName: String): Uri? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/DM Studio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input -> input.copyTo(out) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
            uri
        } catch (_: Throwable) {
            null
        }
    }

    private fun saveFileToDownloads(file: File, displayName: String, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DM Studio")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Throwable) {
            null
        }
    }
}

private class EglSurfaceRenderer(
    surface: Surface,
    private val width: Int,
    private val height: Int
) {
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var programId = 0
    private var textureId = 0
    private var posHandle = 0
    private var texHandle = 0

    private val vertexData: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            // x, y, u, v (triangle strip)
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 1f,
                    1f, -1f, 1f, 1f,
                    -1f, 1f, 0f, 0f,
                    1f, 1f, 1f, 0f
                )
            )
            position(0)
        }

    init {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            0x3142, 1, // EGL_RECORDABLE_ANDROID
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)

        val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, contextAttribs, 0)

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], surface, surfaceAttribs, 0)
    }

    fun makeCurrent() {
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        initGl()
    }

    private fun initGl() {
        val vertexShader = compileShader(
            GLES20.GL_VERTEX_SHADER,
            """
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = vec4(aPosition, 0.0, 1.0);
                vTexCoord = aTexCoord;
            }
            """.trimIndent()
        )
        val fragmentShader = compileShader(
            GLES20.GL_FRAGMENT_SHADER,
            """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
            """.trimIndent()
        )
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vertexShader)
        GLES20.glAttachShader(programId, fragmentShader)
        GLES20.glLinkProgram(programId)

        posHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        texHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLES20.glViewport(0, 0, width, height)
    }

    fun drawBitmap(bitmap: Bitmap, ptsNs: Long) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(programId)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)

        vertexData.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 16, vertexData)

        vertexData.position(2)
        GLES20.glEnableVertexAttribArray(texHandle)
        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 16, vertexData)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsNs)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    fun release() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }
}
