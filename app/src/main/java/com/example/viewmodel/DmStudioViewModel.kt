package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.AutoSfxPlanner
import com.example.audio.PopSoundSynthesizer
import com.example.audio.VoiceAudioProcessor
import com.example.export.DmVideoExporter
import com.example.model.BackgroundMode
import com.example.model.BackgroundVideoInfo
import com.example.model.ExportState
import com.example.model.GameplayCutMode
import com.example.model.LineAlignment
import com.example.model.LineSfxAssignment
import com.example.model.ParseResult
import com.example.model.Sender
import com.example.model.SfxAsset
import com.example.model.TimelinePlan
import com.example.parser.ScriptParser
import com.example.video.BackgroundVideoProcessor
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
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

data class CharacterVoiceState(
    val clipCount: Int = 0,
    val totalDurationSec: Float = 0f,
    val transcriptText: String = "",
    val pcms: List<ShortArray> = emptyList()
)

class DmStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val popSynthesizer = PopSoundSynthesizer()
    private val voiceProcessor = VoiceAudioProcessor(appContext)
    private val bgVideoProcessor = BackgroundVideoProcessor(appContext)
    private val videoExporter = DmVideoExporter(appContext)

    private val _activeStep = MutableStateFlow(1)
    val activeStep: StateFlow<Int> = _activeStep.asStateFlow()

    // Step 1: Main Background Video & Layer Mode
    private val _backgroundMode = MutableStateFlow(BackgroundMode.GAMEPLAY_CUTS)
    val backgroundMode: StateFlow<BackgroundMode> = _backgroundMode.asStateFlow()

    private val _gameplayCutMode = MutableStateFlow(GameplayCutMode.SPEAKER_TURN)
    val gameplayCutMode: StateFlow<GameplayCutMode> = _gameplayCutMode.asStateFlow()

    private val _backgroundVideoInfo = MutableStateFlow(BackgroundVideoInfo())
    val backgroundVideoInfo: StateFlow<BackgroundVideoInfo> = _backgroundVideoInfo.asStateFlow()

    private val _isLoadingBgVideo = MutableStateFlow(false)
    val isLoadingBgVideo: StateFlow<Boolean> = _isLoadingBgVideo.asStateFlow()

    // Step 2: Dialogue Script, Images & Timing
    private val _scriptText = MutableStateFlow(ScriptParser.SAMPLE_SCRIPT)
    val scriptText: StateFlow<String> = _scriptText.asStateFlow()

    private val _messageDelaySec = MutableStateFlow(1.2f)
    val messageDelaySec: StateFlow<Float> = _messageDelaySec.asStateFlow()

    private val _typingIndicatorEnabled = MutableStateFlow(true)
    val typingIndicatorEnabled: StateFlow<Boolean> = _typingIndicatorEnabled.asStateFlow()

    private val _popSoundEnabled = MutableStateFlow(true)
    val popSoundEnabled: StateFlow<Boolean> = _popSoundEnabled.asStateFlow()

    private val _showSafeZoneGuide = MutableStateFlow(true)
    val showSafeZoneGuide: StateFlow<Boolean> = _showSafeZoneGuide.asStateFlow()

    private val _avatarBitmap = MutableStateFlow<Bitmap?>(null)
    val avatarBitmap: StateFlow<Bitmap?> = _avatarBitmap.asStateFlow()

    private val _imageSlots = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val imageSlots: StateFlow<Map<String, Bitmap>> = _imageSlots.asStateFlow()

    // Step 3: Character Voices + Sound Effects & Auto-Placement
    private val _silenceGapMs = MutableStateFlow(240)
    val silenceGapMs: StateFlow<Int> = _silenceGapMs.asStateFlow()

    private val _p1Voice = MutableStateFlow(CharacterVoiceState())
    val p1Voice: StateFlow<CharacterVoiceState> = _p1Voice.asStateFlow()

    private val _p2Voice = MutableStateFlow(CharacterVoiceState())
    val p2Voice: StateFlow<CharacterVoiceState> = _p2Voice.asStateFlow()

    private val _lineAlignments = MutableStateFlow<Map<Int, LineAlignment>>(emptyMap())
    val lineAlignments: StateFlow<Map<Int, LineAlignment>> = _lineAlignments.asStateFlow()

    private val _voiceStatusMessage = MutableStateFlow("Upload ElevenLabs audio or generate demo voices.")
    val voiceStatusMessage: StateFlow<String> = _voiceStatusMessage.asStateFlow()

    private val _sfxAssets = MutableStateFlow<List<SfxAsset>>(emptyList())
    val sfxAssets: StateFlow<List<SfxAsset>> = _sfxAssets.asStateFlow()

    private val _sfxAssignments = MutableStateFlow<Map<Int, LineSfxAssignment>>(emptyMap())
    val sfxAssignments: StateFlow<Map<Int, LineSfxAssignment>> = _sfxAssignments.asStateFlow()

    private val _sfxVolume = MutableStateFlow(0.85f)
    val sfxVolume: StateFlow<Float> = _sfxVolume.asStateFlow()

    private val _sfxStatusMessage = MutableStateFlow("Upload SFX clips or load Demo SFX Pack for smart cue placement.")
    val sfxStatusMessage: StateFlow<String> = _sfxStatusMessage.asStateFlow()

    // Step 4: Playback & Export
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
        _typingIndicatorEnabled,
        _lineAlignments,
        combine(_sfxAssignments, _sfxAssets) { a, b -> a to b }
    ) { parsed, delaySec, typingEnabled, alignments, (sfxAssigns, sfxList) ->
        ScriptParser.buildTimeline(
            messages = parsed.messages,
            messageDelaySec = delaySec,
            showTypingIndicator = typingEnabled,
            alignments = alignments,
            sfxAssignments = sfxAssigns,
            sfxAssets = sfxList
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ScriptParser.buildTimeline(parseResult.value.messages, 1.2f, true)
    )

    private var playbackJob: Job? = null

    init {
        loadBundledSampleMedia()
        _currentTimeMs.value = timelinePlan.value.totalDurationMs
    }

    private fun loadBundledSampleMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            val avatar = decodeSampledResource(R.drawable.img_sample_avatar_1796476432539, 512)
            val meme = decodeSampledResource(R.drawable.img_sample_meme_1796476433412, 960)
            if (avatar != null) _avatarBitmap.value = avatar
            if (meme != null) {
                _imageSlots.value = _imageSlots.value.toMutableMap().apply { put("img1", meme) }
            }
        }
    }

    fun setActiveStep(step: Int) {
        _activeStep.value = step.coerceIn(1, 4)
    }

    // ============================================================
    // STEP 1: MAIN BACKGROUND VIDEO
    // ============================================================

    fun setBackgroundMode(mode: BackgroundMode) {
        _backgroundMode.value = mode
    }

    fun setGameplayCutMode(mode: GameplayCutMode) {
        _gameplayCutMode.value = mode
    }

    fun setBackgroundVideoFromUri(uri: Uri) {
        _isLoadingBgVideo.value = true
        _backgroundMode.value = BackgroundMode.GAMEPLAY_CUTS
        viewModelScope.launch(Dispatchers.IO) {
            val info = bgVideoProcessor.inspectAndExtractStrip(uri)
            withContext(Dispatchers.Main) {
                _isLoadingBgVideo.value = false
                if (info != null) {
                    _backgroundVideoInfo.value = info
                }
            }
        }
    }

    fun clearBackgroundVideo() {
        _backgroundVideoInfo.value = BackgroundVideoInfo()
    }

    fun getBackgroundPreviewFrame(timeMs: Long): Bitmap? {
        val info = _backgroundVideoInfo.value
        if (info.previewStrip.isEmpty()) return null
        return bgVideoProcessor.getPreviewFrameAtTime(info, timeMs, timelinePlan.value, _gameplayCutMode.value)
    }

    // ============================================================
    // STEP 2: DIALOGUE SCRIPT, IMAGES & TIMING
    // ============================================================

    fun updateScriptText(newText: String) {
        _scriptText.value = newText
        autoAlignVoices(preserveNudges = true)
        rerunAutoSfxPlacement(preserveManualEdits = true)
        val maxDur = timelinePlan.value.totalDurationMs
        if (_currentTimeMs.value > maxDur) _currentTimeMs.value = maxDur
    }

    fun clearScript() {
        pause()
        _scriptText.value = ""
        _lineAlignments.value = emptyMap()
        _sfxAssignments.value = emptyMap()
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
                _imageSlots.value = _imageSlots.value.toMutableMap().apply { put("img1", meme) }
            }
            withContext(Dispatchers.Main) {
                autoAlignVoices(preserveNudges = false)
                rerunAutoSfxPlacement(preserveManualEdits = false)
                restartAndPlay()
            }
        }
    }

    fun appendSampleLine(sender: Sender, includeImage: Boolean, includeText: Boolean, sfxTag: String? = null) {
        val count = parseResult.value.messages.size + 1
        val senderStr = if (sender == Sender.PERSON1) "person1" else "person2"
        val firstFreeImg = (1..9).firstOrNull { _imageSlots.value.containsKey("img$it") }?.let { "img$it" } ?: "img1"
        val line = buildString {
            append("Dilog/$senderStr/line$count/")
            if (includeImage) append("[$firstFreeImg]/")
            if (!sfxTag.isNullOrBlank()) append("[sfx:$sfxTag]/")
            if (includeText) {
                append(if (sender == Sender.PERSON1) "(Wait look at this!)" else "(No way that happened!)")
            }
        }.trimEnd('/')
        val current = _scriptText.value.trimEnd()
        updateScriptText(if (current.isEmpty()) line else "$current\n$line")
    }

    fun appendImageTagLine(imageKey: String) {
        val count = parseResult.value.messages.size + 1
        val line = "Dilog/person1/line$count/[$imageKey]/(Look at this)"
        val current = _scriptText.value.trimEnd()
        updateScriptText(if (current.isEmpty()) line else "$current\n$line")
    }

    fun setMessageDelay(seconds: Float) {
        _messageDelaySec.value = seconds.coerceIn(0.2f, 3.5f)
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

    fun setShowSafeZoneGuide(show: Boolean) {
        _showSafeZoneGuide.value = show
    }

    fun setAvatarFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            decodeSampledUri(uri, 512)?.let { _avatarBitmap.value = it }
        }
    }

    fun clearAvatar() {
        _avatarBitmap.value = null
    }

    fun setImageSlotFromUri(slotKey: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            decodeSampledUri(uri, 1080)?.let { bmp ->
                _imageSlots.value = _imageSlots.value.toMutableMap().apply { put(slotKey, bmp) }
            }
        }
    }

    fun removeImageSlot(slotKey: String) {
        _imageSlots.value = _imageSlots.value.toMutableMap().apply { remove(slotKey) }
    }

    // ============================================================
    // STEP 3A: ELEVENLABS VOICE UPLOAD & ALIGNMENT
    // ============================================================

    fun setSilenceGapMs(ms: Int) {
        _silenceGapMs.value = ms.coerceIn(120, 700)
    }

    fun updateTranscript(sender: Sender, text: String) {
        if (sender == Sender.PERSON1) {
            _p1Voice.value = _p1Voice.value.copy(transcriptText = text)
        } else {
            _p2Voice.value = _p2Voice.value.copy(transcriptText = text)
        }
    }

    fun uploadCharacterVoices(sender: Sender, uris: List<Uri>) {
        if (uris.isEmpty()) return
        _voiceStatusMessage.value = "Decoding ElevenLabs audio..."
        viewModelScope.launch(Dispatchers.IO) {
            val decodedList = uris.mapNotNull { voiceProcessor.decodeUriToMono44kPcm(it) }
            if (decodedList.isEmpty()) {
                _voiceStatusMessage.value = "Could not decode selected audio file(s)."
                return@launch
            }
            val totalSec = decodedList.sumOf { it.size }.toFloat() / VoiceAudioProcessor.TARGET_SAMPLE_RATE
            val defaultTranscript = parseResult.value.messages
                .filter { it.sender == sender && !it.text.isNullOrBlank() }
                .joinToString("\n") { it.text.orEmpty() }

            val targetFlow = if (sender == Sender.PERSON1) _p1Voice else _p2Voice
            val existingTranscript = targetFlow.value.transcriptText.ifBlank { defaultTranscript }
            targetFlow.value = CharacterVoiceState(
                clipCount = decodedList.size,
                totalDurationSec = totalSec,
                transcriptText = existingTranscript,
                pcms = decodedList
            )

            withContext(Dispatchers.Main) {
                autoAlignVoices(preserveNudges = false)
            }
        }
    }

    fun clearCharacterVoices(sender: Sender) {
        voiceProcessor.stopPlayback()
        if (sender == Sender.PERSON1) _p1Voice.value = CharacterVoiceState()
        else _p2Voice.value = CharacterVoiceState()
        autoAlignVoices(preserveNudges = true)
    }

    fun generateDemoVoices() {
        _voiceStatusMessage.value = "Generating demo character voices..."
        viewModelScope.launch(Dispatchers.Default) {
            val msgs = parseResult.value.messages
            val p1Pcm = voiceProcessor.generateDemoVoicePcm(Sender.PERSON1, msgs)
            val p2Pcm = voiceProcessor.generateDemoVoicePcm(Sender.PERSON2, msgs)

            if (p1Pcm.isNotEmpty()) {
                val p1Text = msgs.filter { it.sender == Sender.PERSON1 && !it.text.isNullOrBlank() }
                    .joinToString("\n") { it.text.orEmpty() }
                _p1Voice.value = CharacterVoiceState(
                    clipCount = 1,
                    totalDurationSec = p1Pcm.size.toFloat() / VoiceAudioProcessor.TARGET_SAMPLE_RATE,
                    transcriptText = p1Text,
                    pcms = listOf(p1Pcm)
                )
            }
            if (p2Pcm.isNotEmpty()) {
                val p2Text = msgs.filter { it.sender == Sender.PERSON2 && !it.text.isNullOrBlank() }
                    .joinToString("\n") { it.text.orEmpty() }
                _p2Voice.value = CharacterVoiceState(
                    clipCount = 1,
                    totalDurationSec = p2Pcm.size.toFloat() / VoiceAudioProcessor.TARGET_SAMPLE_RATE,
                    transcriptText = p2Text,
                    pcms = listOf(p2Pcm)
                )
            }

            withContext(Dispatchers.Main) {
                autoAlignVoices(preserveNudges = false)
            }
        }
    }

    fun autoAlignVoices(preserveNudges: Boolean = false) {
        val messages = parseResult.value.messages
        val currentAligns = _lineAlignments.value
        val nextAligns = linkedMapOf<Int, LineAlignment>()

        listOf(Sender.PERSON1 to _p1Voice.value, Sender.PERSON2 to _p2Voice.value).forEach { (sender, vState) ->
            val charLines = messages.filter { it.sender == sender && (!it.text.isNullOrBlank() || it.imageKey != null) }
            val speakable = messages.filter { it.sender == sender && !it.text.isNullOrBlank() }
            val targetLines = speakable.ifEmpty { charLines }
            if (vState.pcms.isEmpty() || targetLines.isEmpty()) return@forEach

            val transcriptLines = vState.transcriptText.lines().map { it.trim() }.filter { it.isNotEmpty() }

            if (vState.pcms.size > 1) {
                targetLines.forEachIndexed { idx, msg ->
                    val pcm = vState.pcms.getOrNull(idx) ?: return@forEachIndexed
                    val durSec = pcm.size.toFloat() / VoiceAudioProcessor.TARGET_SAMPLE_RATE
                    val matched = transcriptLines.getOrNull(idx) ?: msg.text ?: "Clip ${idx + 1}"
                    val prevNudge = if (preserveNudges) currentAligns[msg.id]?.nudgeMs ?: 0L else 0L
                    nextAligns[msg.id] = LineAlignment(
                        messageId = msg.id,
                        pcm = pcm,
                        sourceStartSec = 0f,
                        sourceEndSec = durSec,
                        matchedText = matched,
                        confidence = if (transcriptLines.getOrNull(idx) != null) "Transcript Match" else "Clip Order",
                        nudgeMs = prevNudge
                    )
                }
            } else {
                val combinedPcm = vState.pcms.first()
                val segments = voiceProcessor.extractSpeechSegments(
                    pcm = combinedPcm,
                    targetCount = targetLines.size,
                    minSilenceMs = _silenceGapMs.value
                )
                targetLines.forEachIndexed { idx, msg ->
                    val seg = segments.getOrNull(idx) ?: return@forEachIndexed
                    var matchedText = msg.text ?: "[${msg.imageKey}]"
                    var confidence = "Energy VAD"

                    if (transcriptLines.isNotEmpty()) {
                        var bestIdx = min(idx, transcriptLines.lastIndex)
                        var bestScore = voiceProcessor.textSimilarity(msg.text, transcriptLines[bestIdx])
                        transcriptLines.forEachIndexed { ci, cand ->
                            val sc = voiceProcessor.textSimilarity(msg.text, cand)
                            if (sc > bestScore + 0.15f) {
                                bestScore = sc
                                bestIdx = ci
                            }
                        }
                        matchedText = transcriptLines[bestIdx]
                        confidence = if (bestScore >= 0.4f) {
                            "Matched ${(bestScore * 100).toInt()}%"
                        } else {
                            "Order + VAD"
                        }
                    }

                    val prevNudge = if (preserveNudges) currentAligns[msg.id]?.nudgeMs ?: 0L else 0L
                    nextAligns[msg.id] = LineAlignment(
                        messageId = msg.id,
                        pcm = combinedPcm,
                        sourceStartSec = seg.startSec,
                        sourceEndSec = seg.endSec,
                        matchedText = matchedText,
                        confidence = confidence,
                        nudgeMs = prevNudge
                    )
                }
            }
        }

        _lineAlignments.value = nextAligns
        _voiceStatusMessage.value = if (nextAligns.isEmpty()) {
            "Upload ElevenLabs audio or tap Demo Voices to sync timing."
        } else {
            "Aligned ${nextAligns.size} of ${messages.size} lines to character voices."
        }
    }

    fun playLineClip(messageId: Int) {
        pause()
        val align = _lineAlignments.value[messageId] ?: return
        val pcm = align.pcm ?: return
        voiceProcessor.playClip(pcm, align.sourceStartSec, align.sourceEndSec)
    }

    fun nudgeLine(messageId: Int, deltaMs: Long) {
        val current = _lineAlignments.value.toMutableMap()
        val existing = current[messageId]
        if (existing != null) {
            current[messageId] = existing.copy(nudgeMs = existing.nudgeMs + deltaMs)
        } else {
            val msg = parseResult.value.messages.firstOrNull { it.id == messageId }
            current[messageId] = LineAlignment(
                messageId = messageId,
                pcm = null,
                sourceStartSec = 0f,
                sourceEndSec = _messageDelaySec.value,
                matchedText = msg?.text ?: "[${msg?.imageKey ?: "media"}]",
                confidence = "Manual",
                nudgeMs = deltaMs
            )
        }
        _lineAlignments.value = current
    }

    fun setLineClipDuration(messageId: Int, durationSec: Float) {
        val current = _lineAlignments.value.toMutableMap()
        val existing = current[messageId] ?: return
        val maxDur = existing.pcm?.let { it.size.toFloat() / VoiceAudioProcessor.TARGET_SAMPLE_RATE }
            ?: (existing.sourceStartSec + 10f)
        val clampedEnd = (existing.sourceStartSec + durationSec).coerceIn(existing.sourceStartSec + 0.2f, maxDur)
        current[messageId] = existing.copy(sourceEndSec = clampedEnd)
        _lineAlignments.value = current
    }

    fun resetNudges() {
        _lineAlignments.value = _lineAlignments.value.mapValues { (_, v) -> v.copy(nudgeMs = 0L) }
    }

    // ============================================================
    // STEP 3B: SOUND EFFECTS & AUTOMATIC CUE PLACEMENT
    // ============================================================

    fun uploadSfxFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _sfxStatusMessage.value = "Decoding sound effects..."
        viewModelScope.launch(Dispatchers.IO) {
            val added = mutableListOf<SfxAsset>()
            uris.forEach { uri ->
                val pcm = voiceProcessor.decodeUriToMono44kPcm(uri) ?: return@forEach
                val name = queryFileName(uri) ?: "sfx_${added.size + 1}.wav"
                val category = AutoSfxPlanner.classifySfxAsset(name, pcm)
                added.add(
                    SfxAsset(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        category = category,
                        pcm = pcm
                    )
                )
            }
            withContext(Dispatchers.Main) {
                if (added.isEmpty()) {
                    _sfxStatusMessage.value = "Could not decode selected SFX files."
                } else {
                    _sfxAssets.value = _sfxAssets.value + added
                    rerunAutoSfxPlacement(preserveManualEdits = true)
                }
            }
        }
    }

    fun loadDemoSfxPack() {
        val pack = AutoSfxPlanner.generateBuiltInDemoSfxPack()
        val existingIds = _sfxAssets.value.map { it.id }.toSet()
        val merged = _sfxAssets.value + pack.filterNot { existingIds.contains(it.id) }
        _sfxAssets.value = merged
        rerunAutoSfxPlacement(preserveManualEdits = false)
    }

    fun removeSfxAsset(sfxId: String) {
        _sfxAssets.value = _sfxAssets.value.filterNot { it.id == sfxId }
        rerunAutoSfxPlacement(preserveManualEdits = true)
    }

    fun clearAllSfx() {
        _sfxAssets.value = emptyList()
        _sfxAssignments.value = emptyMap()
        _sfxStatusMessage.value = "Cleared SFX library."
    }

    fun rerunAutoSfxPlacement(preserveManualEdits: Boolean = false) {
        val msgs = parseResult.value.messages
        val assets = _sfxAssets.value
        val next = AutoSfxPlanner.autoAssignSfx(
            messages = msgs,
            sfxAssets = assets,
            existingAssignments = _sfxAssignments.value,
            preserveManualEdits = preserveManualEdits
        )
        _sfxAssignments.value = next
        val placedCount = next.values.count { it.sfxId != null }
        _sfxStatusMessage.value = if (assets.isEmpty()) {
            "Upload SFX clips or load Demo SFX Pack for smart cue placement."
        } else {
            "Auto-placed SFX on $placedCount of ${msgs.size} lines (cooldown active)."
        }
    }

    fun setLineSfx(messageId: Int, sfxId: String?) {
        val asset = sfxId?.let { id -> _sfxAssets.value.firstOrNull { it.id == id } }
        val updated = _sfxAssignments.value.toMutableMap()
        updated[messageId] = LineSfxAssignment(
            messageId = messageId,
            sfxId = asset?.id,
            reason = if (asset != null) "Manual: ${asset.name}" else "Removed by user",
            isManual = true
        )
        _sfxAssignments.value = updated
    }

    fun previewSfxAsset(sfxId: String) {
        val asset = _sfxAssets.value.firstOrNull { it.id == sfxId } ?: return
        voiceProcessor.playSfx(asset.pcm, _sfxVolume.value)
    }

    fun setSfxVolume(vol: Float) {
        _sfxVolume.value = vol.coerceIn(0f, 1.25f)
    }

    // ============================================================
    // STEP 4: PLAYBACK & SYNCED EXPORT
    // ============================================================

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
        voiceProcessor.stopPlayback()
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

            if (lastCheckedTime == 0L) {
                timelinePlan.value.events.forEach { ev ->
                    if (ev.appearMs == 0L) {
                        if (_popSoundEnabled.value) popSynthesizer.playPop()
                        ev.sfxPcm?.let { voiceProcessor.playSfx(it, _sfxVolume.value) }
                        ev.alignment?.pcm?.let { pcm ->
                            voiceProcessor.playClip(pcm, ev.alignment.sourceStartSec, ev.alignment.sourceEndSec)
                        }
                    }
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

                timelinePlan.value.events.forEach { ev ->
                    if (ev.appearMs > lastCheckedTime && ev.appearMs <= nextTime) {
                        if (_popSoundEnabled.value) popSynthesizer.playPop()
                        ev.sfxPcm?.let { voiceProcessor.playSfx(it, _sfxVolume.value) }
                        ev.alignment?.pcm?.let { pcm ->
                            voiceProcessor.playClip(pcm, ev.alignment.sourceStartSec, ev.alignment.sourceEndSec)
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

        _exportState.value = ExportState.Exporting(0f, "Preparing synced 1080×1920 60fps render...")

        viewModelScope.launch {
            val result = videoExporter.exportVideo(
                plan = plan,
                backgroundMode = _backgroundMode.value,
                popSoundEnabled = _popSoundEnabled.value,
                avatarBitmap = _avatarBitmap.value,
                images = _imageSlots.value,
                popSoundSynthesizer = popSynthesizer,
                gameplayCutMode = _gameplayCutMode.value,
                backgroundVideoUri = _backgroundVideoInfo.value.uri,
                sfxVolume = _sfxVolume.value,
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
        context.startActivity(Intent.createChooser(intent, "Share Synced DM Video"))
    }

    private fun queryFileName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeSampledResource(resId: Int, maxDim: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(appContext.resources, resId, opts)
            val largest = max(opts.outWidth, opts.outHeight)
            var sampleSize = 1
            while (largest / sampleSize > maxDim * 2) sampleSize *= 2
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
                appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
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
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    override fun onCleared() {
        playbackJob?.cancel()
        voiceProcessor.stopPlayback()
        super.onCleared()
    }
}
