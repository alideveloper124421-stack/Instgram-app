package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.PopSoundSynthesizer
import com.example.export.DmVideoExporter
import com.example.model.BackgroundMode
import com.example.model.ExportState
import com.example.model.ParseResult
import com.example.model.Sender
import com.example.model.TimelinePlan
import com.example.parser.ScriptParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

class DmStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val popSynthesizer = PopSoundSynthesizer()
    private val videoExporter = DmVideoExporter(appContext)

    private val _scriptText = MutableStateFlow(ScriptParser.SAMPLE_SCRIPT)
    val scriptText: StateFlow<String> = _scriptText.asStateFlow()

    private val _messageDelaySec = MutableStateFlow(1.2f)
    val messageDelaySec: StateFlow<Float> = _messageDelaySec.asStateFlow()

    private val _typingIndicatorEnabled = MutableStateFlow(true)
    val typingIndicatorEnabled: StateFlow<Boolean> = _typingIndicatorEnabled.asStateFlow()

    private val _popSoundEnabled = MutableStateFlow(true)
    val popSoundEnabled: StateFlow<Boolean> = _popSoundEnabled.asStateFlow()

    private val _backgroundMode = MutableStateFlow(BackgroundMode.PURE_BLACK)
    val backgroundMode: StateFlow<BackgroundMode> = _backgroundMode.asStateFlow()

    private val _showSafeZoneGuide = MutableStateFlow(true)
    val showSafeZoneGuide: StateFlow<Boolean> = _showSafeZoneGuide.asStateFlow()

    private val _avatarBitmap = MutableStateFlow<Bitmap?>(null)
    val avatarBitmap: StateFlow<Bitmap?> = _avatarBitmap.asStateFlow()

    private val _imageSlots = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val imageSlots: StateFlow<Map<String, Bitmap>> = _imageSlots.asStateFlow()

    private val _currentTimeMs = MutableStateFlow(0L)
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    val parseResult: StateFlow<ParseResult> = _scriptText
        .map { ScriptParser.parse(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ScriptParser.parse(ScriptParser.SAMPLE_SCRIPT))

    val timelinePlan: StateFlow<TimelinePlan> = combine(
        parseResult,
        _messageDelaySec,
        _typingIndicatorEnabled
    ) { parsed, delaySec, typingEnabled ->
        ScriptParser.buildTimeline(parsed.messages, delaySec, typingEnabled)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ScriptParser.buildTimeline(parseResult.value.messages, 1.2f, true)
    )

    private var playbackJob: Job? = null

    init {
        loadBundledSampleMedia()
        // Show initial populated frame halfway through or start playing cleanly
        _currentTimeMs.value = timelinePlan.value.totalDurationMs
    }

    private fun loadBundledSampleMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            val avatar = decodeSampledResource(R.drawable.img_sample_avatar_1796476432539, 512)
            val meme = decodeSampledResource(R.drawable.img_sample_meme_1796476433412, 960)
            if (avatar != null) {
                _avatarBitmap.value = avatar
            }
            if (meme != null) {
                _imageSlots.value = _imageSlots.value.toMutableMap().apply {
                    put("img1", meme)
                }
            }
        }
    }

    fun updateScriptText(newText: String) {
        _scriptText.value = newText
        val maxDur = timelinePlan.value.totalDurationMs
        if (_currentTimeMs.value > maxDur) {
            _currentTimeMs.value = maxDur
        }
    }

    fun clearScript() {
        pause()
        _scriptText.value = ""
        _currentTimeMs.value = 0L
    }

    fun loadSampleScript() {
        pause()
        _scriptText.value = ScriptParser.SAMPLE_SCRIPT
        viewModelScope.launch(Dispatchers.IO) {
            val avatar = decodeSampledResource(R.drawable.img_sample_avatar_1796476432539, 512)
            val meme = decodeSampledResource(R.drawable.img_sample_meme_1796476433412, 960)
            if (avatar != null) _avatarBitmap.value = avatar
            if (meme != null) {
                _imageSlots.value = _imageSlots.value.toMutableMap().apply {
                    put("img1", meme)
                }
            }
            withContext(Dispatchers.Main) {
                restartAndPlay()
            }
        }
    }

    fun appendSampleLine(sender: Sender, includeImage: Boolean, includeText: Boolean) {
        val count = parseResult.value.messages.size + 1
        val senderStr = if (sender == Sender.PERSON1) "person1" else "person2"
        val firstFreeImg = (1..9).firstOrNull { _imageSlots.value.containsKey("img$it") }?.let { "img$it" } ?: "img1"
        val line = buildString {
            append("Dilog/$senderStr/line$count/")
            if (includeImage && includeText) {
                append("[$firstFreeImg]/(Caption here)")
            } else if (includeImage) {
                append("[$firstFreeImg]")
            } else {
                append(if (sender == Sender.PERSON1) "(New message)" else "(Reply here)")
            }
        }
        val current = _scriptText.value.trimEnd()
        _scriptText.value = if (current.isEmpty()) line else "$current\n$line"
    }

    fun appendImageTagLine(imageKey: String) {
        val count = parseResult.value.messages.size + 1
        val line = "Dilog/person1/line$count/[$imageKey]/(Look at this)"
        val current = _scriptText.value.trimEnd()
        _scriptText.value = if (current.isEmpty()) line else "$current\n$line"
    }

    fun setMessageDelay(seconds: Float) {
        _messageDelaySec.value = seconds.coerceIn(0.4f, 3.5f)
    }

    fun setTypingIndicatorEnabled(enabled: Boolean) {
        _typingIndicatorEnabled.value = enabled
    }

    fun setPopSoundEnabled(enabled: Boolean) {
        _popSoundEnabled.value = enabled
    }

    fun testPopSound() {
        popSynthesizer.playPop()
    }

    fun setBackgroundMode(mode: BackgroundMode) {
        _backgroundMode.value = mode
    }

    fun setShowSafeZoneGuide(show: Boolean) {
        _showSafeZoneGuide.value = show
    }

    fun setAvatarFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = decodeSampledUri(uri, 512)
            if (bmp != null) {
                _avatarBitmap.value = bmp
            }
        }
    }

    fun clearAvatar() {
        _avatarBitmap.value = null
    }

    fun setImageSlotFromUri(slotKey: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = decodeSampledUri(uri, 1080)
            if (bmp != null) {
                _imageSlots.value = _imageSlots.value.toMutableMap().apply {
                    put(slotKey, bmp)
                }
            }
        }
    }

    fun removeImageSlot(slotKey: String) {
        _imageSlots.value = _imageSlots.value.toMutableMap().apply {
            remove(slotKey)
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) {
            pause()
        } else {
            val total = timelinePlan.value.totalDurationMs
            if (total <= 0L) return
            if (_currentTimeMs.value >= total - 40L) {
                _currentTimeMs.value = 0L
            }
            startPlayback()
        }
    }

    fun restartAndPlay() {
        pause()
        if (timelinePlan.value.totalDurationMs <= 0L) return
        _currentTimeMs.value = 0L
        startPlayback()
    }

    fun pause() {
        playbackJob?.cancel()
        playbackJob = null
        _isPlaying.value = false
    }

    fun scrubTo(timeMs: Long) {
        pause()
        val maxDur = timelinePlan.value.totalDurationMs
        _currentTimeMs.value = timeMs.coerceIn(0L, maxDur)
    }

    private fun startPlayback() {
        playbackJob?.cancel()
        _isPlaying.value = true
        playbackJob = viewModelScope.launch {
            var lastTickNs = System.nanoTime()
            var lastCheckedTime = _currentTimeMs.value

            // Check if any message appears right at 0ms
            if (lastCheckedTime == 0L && _popSoundEnabled.value) {
                timelinePlan.value.events.forEach { ev ->
                    if (ev.appearMs == 0L) popSynthesizer.playPop()
                }
            }

            while (isActive) {
                delay(16L)
                val nowNs = System.nanoTime()
                val deltaMs = ((nowNs - lastTickNs) / 1_000_000L).coerceIn(1L, 60L)
                lastTickNs = nowNs

                val total = timelinePlan.value.totalDurationMs
                if (total <= 0L) {
                    _isPlaying.value = false
                    break
                }

                val nextTime = (_currentTimeMs.value + deltaMs).coerceAtMost(total)

                if (_popSoundEnabled.value) {
                    timelinePlan.value.events.forEach { ev ->
                        if (ev.appearMs > lastCheckedTime && ev.appearMs <= nextTime) {
                            popSynthesizer.playPop()
                        }
                    }
                }

                _currentTimeMs.value = nextTime
                lastCheckedTime = nextTime

                if (nextTime >= total) {
                    _isPlaying.value = false
                    break
                }
            }
        }
    }

    fun exportVideo() {
        if (_exportState.value is ExportState.Exporting) return
        pause()

        val plan = timelinePlan.value
        if (plan.events.isEmpty()) {
            _exportState.value = ExportState.Error("Write or load a script first before exporting.")
            return
        }

        _exportState.value = ExportState.Exporting(0f, "Preparing 1080×1920 60fps pipeline...")

        viewModelScope.launch {
            val result = videoExporter.exportVideo(
                plan = plan,
                backgroundMode = _backgroundMode.value,
                popSoundEnabled = _popSoundEnabled.value,
                avatarBitmap = _avatarBitmap.value,
                images = _imageSlots.value,
                popSoundSynthesizer = popSynthesizer,
                onProgress = { progress, status ->
                    _exportState.value = ExportState.Exporting(progress, status)
                }
            )
            _exportState.value = result
        }
    }

    fun dismissExportState() {
        if (_exportState.value !is ExportState.Exporting) {
            _exportState.value = ExportState.Idle
        }
    }

    fun shareExportedFile(context: Context, success: ExportState.Success) {
        val shareUri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                success.shareFile
            )
        } catch (_: Throwable) {
            success.mediaUri
        } ?: return

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = success.mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share DM Overlay Video"))
    }

    private fun decodeSampledResource(resId: Int, maxDim: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(appContext.resources, resId, opts)
            val largest = max(opts.outWidth, opts.outHeight)
            var sampleSize = 1
            while (largest / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = BitmapFactory.decodeResource(appContext.resources, resId, decodeOpts) ?: return null
            scaleDownIfNeeded(raw, maxDim)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeSampledUri(uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val largest = max(info.size.width, info.size.height)
                    if (largest > maxDim) {
                        val ratio = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).toInt().coerceAtLeast(1),
                            (info.size.height * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } ?: return null
            scaleDownIfNeeded(raw, maxDim)
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    override fun onCleared() {
        playbackJob?.cancel()
        super.onCleared()
    }
}
