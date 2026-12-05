package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.EditorPanel
import com.example.ui.components.PreviewExportPanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgBlue
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DmStudioViewModel

@Composable
fun DmStudioScreen(
    viewModel: DmStudioViewModel = viewModel()
) {
    val context = LocalContext.current

    val scriptText by viewModel.scriptText.collectAsStateWithLifecycle()
    val parseResult by viewModel.parseResult.collectAsStateWithLifecycle()
    val avatarBitmap by viewModel.avatarBitmap.collectAsStateWithLifecycle()
    val imageSlots by viewModel.imageSlots.collectAsStateWithLifecycle()
    val messageDelaySec by viewModel.messageDelaySec.collectAsStateWithLifecycle()
    val typingEnabled by viewModel.typingIndicatorEnabled.collectAsStateWithLifecycle()
    val popSoundEnabled by viewModel.popSoundEnabled.collectAsStateWithLifecycle()
    val backgroundMode by viewModel.backgroundMode.collectAsStateWithLifecycle()
    val showSafeZoneGuide by viewModel.showSafeZoneGuide.collectAsStateWithLifecycle()
    val timelinePlan by viewModel.timelinePlan.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.currentTimeMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    // Track which media target is being picked via zero-permission Android Photo Picker
    var pendingImageSlotKey by remember { mutableStateOf<String?>(null) }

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

    var selectedCompactTab by remember { mutableIntStateOf(0) }

    // Support system back gesture returning from Preview tab to Editor tab on compact phones
    BackHandler(enabled = selectedCompactTab == 1) {
        selectedCompactTab = 0
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitScreen = maxWidth >= 720.dp

        Scaffold(
            containerColor = StudioBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                StudioTopHeader(
                    messageCount = parseResult.messages.size,
                    durationMs = timelinePlan.totalDurationMs,
                    showQuickPreviewButton = !isSplitScreen && selectedCompactTab == 0,
                    onQuickPreview = {
                        selectedCompactTab = 1
                        viewModel.restartAndPlay()
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isSplitScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    EditorPanel(
                        scriptText = scriptText,
                        parseResult = parseResult,
                        avatarBitmap = avatarBitmap,
                        imageSlots = imageSlots,
                        messageDelaySec = messageDelaySec,
                        typingIndicatorEnabled = typingEnabled,
                        popSoundEnabled = popSoundEnabled,
                        backgroundMode = backgroundMode,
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
                        onBackgroundModeChange = viewModel::setBackgroundMode,
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                    )

                    VerticalDivider(color = StudioOutline.copy(alpha = 0.6f))

                    PreviewExportPanel(
                        plan = timelinePlan,
                        currentTimeMs = currentTimeMs,
                        isPlaying = isPlaying,
                        backgroundMode = backgroundMode,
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
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(
                        selectedTabIndex = selectedCompactTab,
                        containerColor = StudioSurface,
                        contentColor = ElectricCyan,
                        indicator = { tabPositions ->
                            if (selectedCompactTab < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedCompactTab]),
                                    color = ElectricCyan
                                )
                            }
                        }
                    ) {
                        Tab(
                            selected = selectedCompactTab == 0,
                            onClick = { selectedCompactTab = 0 },
                            modifier = Modifier.testTag("tab_editor"),
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(stringResource(R.string.tab_editor))
                                }
                            }
                        )
                        Tab(
                            selected = selectedCompactTab == 1,
                            onClick = { selectedCompactTab = 1 },
                            modifier = Modifier.testTag("tab_preview"),
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MovieCreation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(stringResource(R.string.tab_preview))
                                }
                            }
                        )
                    }

                    HorizontalDivider(color = StudioOutline.copy(alpha = 0.6f))

                    if (selectedCompactTab == 0) {
                        EditorPanel(
                            scriptText = scriptText,
                            parseResult = parseResult,
                            avatarBitmap = avatarBitmap,
                            imageSlots = imageSlots,
                            messageDelaySec = messageDelaySec,
                            typingIndicatorEnabled = typingEnabled,
                            popSoundEnabled = popSoundEnabled,
                            backgroundMode = backgroundMode,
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
                            onBackgroundModeChange = viewModel::setBackgroundMode,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PreviewExportPanel(
                            plan = timelinePlan,
                            currentTimeMs = currentTimeMs,
                            isPlaying = isPlaying,
                            backgroundMode = backgroundMode,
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
                            modifier = Modifier.fillMaxSize()
                        )
                    }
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                brush = Brush.linearGradient(listOf(IgBlue, ElectricCyan)),
                                shape = RoundedCornerShape(11.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        val durText = String.format("%.1fs", durationMs / 1000f)
                        Text(
                            text = "$messageCount bubbles • $durText overlay",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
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
