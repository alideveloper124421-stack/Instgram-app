package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.Sender
import com.example.ui.components.BackgroundStepPanel
import com.example.ui.components.EditorPanel
import com.example.ui.components.PreviewExportPanel
import com.example.ui.components.VoiceSyncPanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgBlue
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DmStudioViewModel

@Composable
fun DmStudioScreen(
    viewModel: DmStudioViewModel = viewModel()
) {
    val context = LocalContext.current

    val activeStep by viewModel.activeStep.collectAsStateWithLifecycle()

    // Step 1: Main Background Video & Layer Mode
    val backgroundMode by viewModel.backgroundMode.collectAsStateWithLifecycle()
    val gameplayCutMode by viewModel.gameplayCutMode.collectAsStateWithLifecycle()
    val backgroundVideoInfo by viewModel.backgroundVideoInfo.collectAsStateWithLifecycle()
    val isLoadingBgVideo by viewModel.isLoadingBgVideo.collectAsStateWithLifecycle()

    // Step 2: Dialogue Script, Images & Bubble Timing
    val scriptText by viewModel.scriptText.collectAsStateWithLifecycle()
    val parseResult by viewModel.parseResult.collectAsStateWithLifecycle()
    val avatarBitmap by viewModel.avatarBitmap.collectAsStateWithLifecycle()
    val imageSlots by viewModel.imageSlots.collectAsStateWithLifecycle()
    val messageDelaySec by viewModel.messageDelaySec.collectAsStateWithLifecycle()
    val typingEnabled by viewModel.typingIndicatorEnabled.collectAsStateWithLifecycle()
    val popSoundEnabled by viewModel.popSoundEnabled.collectAsStateWithLifecycle()

    // Step 3: Character Voices & Sound Effects Auto-Placement
    val silenceGapMs by viewModel.silenceGapMs.collectAsStateWithLifecycle()
    val p1Voice by viewModel.p1Voice.collectAsStateWithLifecycle()
    val p2Voice by viewModel.p2Voice.collectAsStateWithLifecycle()
    val lineAlignments by viewModel.lineAlignments.collectAsStateWithLifecycle()
    val voiceStatusMessage by viewModel.voiceStatusMessage.collectAsStateWithLifecycle()
    val sfxAssets by viewModel.sfxAssets.collectAsStateWithLifecycle()
    val sfxAssignments by viewModel.sfxAssignments.collectAsStateWithLifecycle()
    val sfxVolume by viewModel.sfxVolume.collectAsStateWithLifecycle()
    val sfxStatusMessage by viewModel.sfxStatusMessage.collectAsStateWithLifecycle()

    // Step 4: Playback & Export
    val showSafeZoneGuide by viewModel.showSafeZoneGuide.collectAsStateWithLifecycle()
    val timelinePlan by viewModel.timelinePlan.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.currentTimeMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    // Track which media target is being picked via zero-permission Android Photo Picker
    var pendingImageSlotKey by remember { mutableStateOf<String?>(null) }

    val bgVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setBackgroundVideoFromUri(uri)
        }
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setAvatarFromUri(uri)
        }
    }

    val slotImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetKey = pendingImageSlotKey
        if (uri != null && targetKey != null) {
            viewModel.setImageSlotFromUri(targetKey, uri)
        }
        pendingImageSlotKey = null
    }

    val p1AudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.uploadCharacterVoices(Sender.PERSON1, uris)
        }
    }

    val p2AudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.uploadCharacterVoices(Sender.PERSON2, uris)
        }
    }

    val sfxAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.uploadSfxFiles(uris)
        }
    }

    // Support system back gesture stepping back from secondary workflow steps
    BackHandler(enabled = activeStep > 1) {
        viewModel.setActiveStep((activeStep - 1).coerceAtLeast(1))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitScreen = maxWidth >= 720.dp
        val alignedCount = lineAlignments.values.count { it.pcm != null }
        val autoSfxCount = sfxAssignments.values.count { it.sfxId != null }
        val bgReady = backgroundVideoInfo.uri != null
        val previewBgFrame = viewModel.getBackgroundPreviewFrame(currentTimeMs)

        Scaffold(
            containerColor = StudioBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    StudioTopHeader(
                        messageCount = parseResult.messages.size,
                        durationMs = timelinePlan.totalDurationMs,
                        alignedCount = alignedCount,
                        autoSfxCount = autoSfxCount,
                        showQuickPreviewButton = !isSplitScreen && activeStep != 4,
                        onQuickPreview = {
                            viewModel.setActiveStep(4)
                            viewModel.restartAndPlay()
                        }
                    )
                    StudioStepperBar(
                        activeStep = activeStep,
                        bgReady = bgReady,
                        alignedVoiceCount = alignedCount,
                        autoSfxCount = autoSfxCount,
                        isSplitScreen = isSplitScreen,
                        onSelectStep = { step ->
                            if (isSplitScreen && step == 4) {
                                viewModel.restartAndPlay()
                            } else {
                                viewModel.setActiveStep(step)
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isSplitScreen) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        ) {
                            when (if (activeStep == 4) 3 else activeStep) {
                                1 -> BackgroundStepPanel(
                                    backgroundMode = backgroundMode,
                                    gameplayCutMode = gameplayCutMode,
                                    backgroundVideoInfo = backgroundVideoInfo,
                                    isLoadingBgVideo = isLoadingBgVideo,
                                    onPickBackgroundVideo = {
                                        bgVideoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    onClearBackgroundVideo = viewModel::clearBackgroundVideo,
                                    onBackgroundModeChange = viewModel::setBackgroundMode,
                                    onGameplayCutModeChange = viewModel::setGameplayCutMode,
                                    onNextStep = { viewModel.setActiveStep(2) },
                                    modifier = Modifier.fillMaxSize()
                                )

                                2 -> EditorPanel(
                                    scriptText = scriptText,
                                    parseResult = parseResult,
                                    avatarBitmap = avatarBitmap,
                                    imageSlots = imageSlots,
                                    messageDelaySec = messageDelaySec,
                                    typingIndicatorEnabled = typingEnabled,
                                    popSoundEnabled = popSoundEnabled,
                                    onScriptChange = viewModel::updateScriptText,
                                    onLoadSample = viewModel::loadSampleScript,
                                    onClearScript = viewModel::clearScript,
                                    onAppendLine = viewModel::appendSampleLine,
                                    onAppendImageLine = viewModel::appendImageTagLine,
                                    onPickAvatar = {
                                        avatarPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onClearAvatar = viewModel::clearAvatar,
                                    onPickImageSlot = { slotKey ->
                                        pendingImageSlotKey = slotKey
                                        slotImagePickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onRemoveImageSlot = viewModel::removeImageSlot,
                                    onDelayChange = viewModel::setMessageDelay,
                                    onTypingToggle = viewModel::setTypingIndicatorEnabled,
                                    onPopSoundToggle = viewModel::setPopSoundEnabled,
                                    onTestPopSound = viewModel::testPopSound,
                                    onBackStep = { viewModel.setActiveStep(1) },
                                    onNextStep = { viewModel.setActiveStep(3) },
                                    modifier = Modifier.fillMaxSize()
                                )

                                else -> VoiceSyncPanel(
                                    p1Voice = p1Voice,
                                    p2Voice = p2Voice,
                                    silenceGapMs = silenceGapMs,
                                    statusMessage = voiceStatusMessage,
                                    timelinePlan = timelinePlan,
                                    sfxAssets = sfxAssets,
                                    sfxAssignments = sfxAssignments,
                                    sfxVolume = sfxVolume,
                                    sfxStatusMessage = sfxStatusMessage,
                                    onUploadVoice = { sender ->
                                        val mime = arrayOf("audio/*")
                                        if (sender == Sender.PERSON1) p1AudioPickerLauncher.launch(mime)
                                        else p2AudioPickerLauncher.launch(mime)
                                    },
                                    onClearVoice = viewModel::clearCharacterVoices,
                                    onUpdateTranscript = viewModel::updateTranscript,
                                    onSilenceGapChange = viewModel::setSilenceGapMs,
                                    onAutoAlign = { viewModel.autoAlignVoices(preserveNudges = false) },
                                    onGenerateDemoVoices = viewModel::generateDemoVoices,
                                    onPlayLine = viewModel::playLineClip,
                                    onNudgeLine = viewModel::nudgeLine,
                                    onDurationSliderChange = viewModel::setLineClipDuration,
                                    onResetNudges = viewModel::resetNudges,
                                    onUploadSfx = {
                                        sfxAudioPickerLauncher.launch(arrayOf("audio/*"))
                                    },
                                    onLoadDemoSfx = viewModel::loadDemoSfxPack,
                                    onRemoveSfx = viewModel::removeSfxAsset,
                                    onClearAllSfx = viewModel::clearAllSfx,
                                    onRerunAutoSfx = { viewModel.rerunAutoSfxPlacement(preserveManualEdits = false) },
                                    onSelectLineSfx = viewModel::setLineSfx,
                                    onPreviewSfx = viewModel::previewSfxAsset,
                                    onSfxVolumeChange = viewModel::setSfxVolume,
                                    onNavigateStep = viewModel::setActiveStep,
                                    isSplitScreen = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        VerticalDivider(color = StudioOutline.copy(alpha = 0.6f))

                        PreviewExportPanel(
                            plan = timelinePlan,
                            currentTimeMs = currentTimeMs,
                            isPlaying = isPlaying,
                            backgroundMode = backgroundMode,
                            gameplayCutMode = gameplayCutMode,
                            backgroundVideoFrame = previewBgFrame,
                            alignedVoiceCount = alignedCount,
                            autoSfxCount = autoSfxCount,
                            showSafeZoneGuide = showSafeZoneGuide,
                            avatarBitmap = avatarBitmap,
                            imageSlots = imageSlots,
                            exportState = exportState,
                            isSplitScreen = true,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onRestart = viewModel::restartAndPlay,
                            onScrubTo = viewModel::scrubTo,
                            onToggleSafeZoneGuide = viewModel::setShowSafeZoneGuide,
                            onExportVideo = viewModel::exportVideo,
                            onShareExported = { success ->
                                viewModel.shareExportedFile(context, success)
                            },
                            onDismissExportState = viewModel::dismissExportState,
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    when (activeStep) {
                        1 -> BackgroundStepPanel(
                            backgroundMode = backgroundMode,
                            gameplayCutMode = gameplayCutMode,
                            backgroundVideoInfo = backgroundVideoInfo,
                            isLoadingBgVideo = isLoadingBgVideo,
                            onPickBackgroundVideo = {
                                bgVideoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onClearBackgroundVideo = viewModel::clearBackgroundVideo,
                            onBackgroundModeChange = viewModel::setBackgroundMode,
                            onGameplayCutModeChange = viewModel::setGameplayCutMode,
                            onNextStep = { viewModel.setActiveStep(2) },
                            modifier = Modifier.fillMaxSize()
                        )

                        2 -> EditorPanel(
                            scriptText = scriptText,
                            parseResult = parseResult,
                            avatarBitmap = avatarBitmap,
                            imageSlots = imageSlots,
                            messageDelaySec = messageDelaySec,
                            typingIndicatorEnabled = typingEnabled,
                            popSoundEnabled = popSoundEnabled,
                            onScriptChange = viewModel::updateScriptText,
                            onLoadSample = viewModel::loadSampleScript,
                            onClearScript = viewModel::clearScript,
                            onAppendLine = viewModel::appendSampleLine,
                            onAppendImageLine = viewModel::appendImageTagLine,
                            onPickAvatar = {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearAvatar = viewModel::clearAvatar,
                            onPickImageSlot = { slotKey ->
                                pendingImageSlotKey = slotKey
                                slotImagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRemoveImageSlot = viewModel::removeImageSlot,
                            onDelayChange = viewModel::setMessageDelay,
                            onTypingToggle = viewModel::setTypingIndicatorEnabled,
                            onPopSoundToggle = viewModel::setPopSoundEnabled,
                            onTestPopSound = viewModel::testPopSound,
                            onBackStep = { viewModel.setActiveStep(1) },
                            onNextStep = { viewModel.setActiveStep(3) },
                            modifier = Modifier.fillMaxSize()
                        )

                        3 -> VoiceSyncPanel(
                            p1Voice = p1Voice,
                            p2Voice = p2Voice,
                            silenceGapMs = silenceGapMs,
                            statusMessage = voiceStatusMessage,
                            timelinePlan = timelinePlan,
                            sfxAssets = sfxAssets,
                            sfxAssignments = sfxAssignments,
                            sfxVolume = sfxVolume,
                            sfxStatusMessage = sfxStatusMessage,
                            onUploadVoice = { sender ->
                                val mime = arrayOf("audio/*")
                                if (sender == Sender.PERSON1) p1AudioPickerLauncher.launch(mime)
                                else p2AudioPickerLauncher.launch(mime)
                            },
                            onClearVoice = viewModel::clearCharacterVoices,
                            onUpdateTranscript = viewModel::updateTranscript,
                            onSilenceGapChange = viewModel::setSilenceGapMs,
                            onAutoAlign = { viewModel.autoAlignVoices(preserveNudges = false) },
                            onGenerateDemoVoices = viewModel::generateDemoVoices,
                            onPlayLine = viewModel::playLineClip,
                            onNudgeLine = viewModel::nudgeLine,
                            onDurationSliderChange = viewModel::setLineClipDuration,
                            onResetNudges = viewModel::resetNudges,
                            onUploadSfx = {
                                sfxAudioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onLoadDemoSfx = viewModel::loadDemoSfxPack,
                            onRemoveSfx = viewModel::removeSfxAsset,
                            onClearAllSfx = viewModel::clearAllSfx,
                            onRerunAutoSfx = { viewModel.rerunAutoSfxPlacement(preserveManualEdits = false) },
                            onSelectLineSfx = viewModel::setLineSfx,
                            onPreviewSfx = viewModel::previewSfxAsset,
                            onSfxVolumeChange = viewModel::setSfxVolume,
                            onNavigateStep = viewModel::setActiveStep,
                            isSplitScreen = false,
                            modifier = Modifier.fillMaxSize()
                        )

                        else -> PreviewExportPanel(
                            plan = timelinePlan,
                            currentTimeMs = currentTimeMs,
                            isPlaying = isPlaying,
                            backgroundMode = backgroundMode,
                            gameplayCutMode = gameplayCutMode,
                            backgroundVideoFrame = previewBgFrame,
                            alignedVoiceCount = alignedCount,
                            autoSfxCount = autoSfxCount,
                            showSafeZoneGuide = showSafeZoneGuide,
                            avatarBitmap = avatarBitmap,
                            imageSlots = imageSlots,
                            exportState = exportState,
                            isSplitScreen = false,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onRestart = viewModel::restartAndPlay,
                            onScrubTo = viewModel::scrubTo,
                            onToggleSafeZoneGuide = viewModel::setShowSafeZoneGuide,
                            onExportVideo = viewModel::exportVideo,
                            onShareExported = { success ->
                                viewModel.shareExportedFile(context, success)
                            },
                            onDismissExportState = viewModel::dismissExportState,
                            onBackToVoices = { viewModel.setActiveStep(3) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTopHeader(
    messageCount: Int,
    durationMs: Long,
    alignedCount: Int,
    autoSfxCount: Int,
    showQuickPreviewButton: Boolean,
    onQuickPreview: () -> Unit
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                brush = Brush.linearGradient(listOf(IgBlue, ElectricCyan)),
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        val durText = String.format("%.1fs", durationMs / 1000f)
                        val syncSuffix = if (alignedCount > 0) " • $alignedCount voice" else ""
                        val sfxSuffix = if (autoSfxCount > 0) " • $autoSfxCount SFX" else ""
                        Text(
                            text = "$messageCount bubbles • $durText$syncSuffix$sfxSuffix",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (alignedCount > 0 || autoSfxCount > 0) StudioMint else TextSecondary
                        )
                    }
                }

                if (showQuickPreviewButton) {
                    FilledTonalButton(
                        onClick = onQuickPreview,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = IgBlue.copy(alpha = 0.2f),
                            contentColor = ElectricCyan
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("quick_preview_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Text(
                            text = "60 FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))
        }
    }
}

private data class StepItem(
    val number: Int,
    val label: String,
    val icon: ImageVector
)

@Composable
private fun StudioStepperBar(
    activeStep: Int,
    bgReady: Boolean,
    alignedVoiceCount: Int,
    autoSfxCount: Int,
    isSplitScreen: Boolean,
    onSelectStep: (Int) -> Unit
) {
    val steps = remember {
        listOf(
            StepItem(1, "Bg Video", Icons.Default.Movie),
            StepItem(2, "Script", Icons.Default.EditNote),
            StepItem(3, "Voice & SFX", Icons.Default.GraphicEq),
            StepItem(4, "Export", Icons.Default.MovieCreation)
        )
    }

    Surface(
        color = StudioSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEach { step ->
                    val isSelected = activeStep == step.number || (isSplitScreen && step.number == 4)
                    val step3Count = alignedVoiceCount + autoSfxCount
                    val hasReadyBadge = (step.number == 1 && bgReady) || (step.number == 3 && step3Count > 0)
                    val badgeColor = if (step.number == 3 && autoSfxCount > 0 && alignedVoiceCount == 0) {
                        StudioAmber
                    } else {
                        StudioMint
                    }

                    Surface(
                        onClick = { onSelectStep(step.number) },
                        color = when {
                            activeStep == step.number -> IgBlue.copy(alpha = 0.22f)
                            hasReadyBadge -> badgeColor.copy(alpha = 0.14f)
                            else -> StudioSurfaceVariant
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (activeStep == step.number) 1.5.dp else 1.dp,
                            color = when {
                                activeStep == step.number -> ElectricCyan
                                hasReadyBadge -> badgeColor.copy(alpha = 0.7f)
                                isSelected -> IgBlue.copy(alpha = 0.6f)
                                else -> StudioOutline
                            }
                        ),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("step_pill_${step.number}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(
                                        color = when {
                                            activeStep == step.number -> ElectricCyan
                                            hasReadyBadge -> badgeColor
                                            else -> StudioOutline
                                        },
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${step.number}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeStep == step.number || hasReadyBadge) Color.Black else TextPrimary
                                )
                            }

                            Icon(
                                imageVector = step.icon,
                                contentDescription = null,
                                tint = when {
                                    activeStep == step.number -> ElectricCyan
                                    hasReadyBadge -> badgeColor
                                    else -> TextSecondary
                                },
                                modifier = Modifier.size(16.dp)
                            )

                            Text(
                                text = step.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (activeStep == step.number) FontWeight.Bold else FontWeight.Medium,
                                color = if (activeStep == step.number) TextPrimary else TextSecondary
                            )

                            if (step.number == 3 && step3Count > 0) {
                                Text(
                                    text = "($alignedVoiceCount/$autoSfxCount)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))
        }
    }
}
