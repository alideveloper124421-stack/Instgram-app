package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BackgroundMode
import com.example.model.ExportState
import com.example.model.GameplayCutMode
import com.example.model.TimelinePlan
import com.example.renderer.DmCanvasRenderer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgBlue
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.ceil

@Composable
fun PreviewExportPanel(
    plan: TimelinePlan,
    currentTimeMs: Long,
    isPlaying: Boolean,
    backgroundMode: BackgroundMode,
    gameplayCutMode: GameplayCutMode,
    backgroundVideoFrame: Bitmap?,
    alignedVoiceCount: Int,
    autoSfxCount: Int,
    showSafeZoneGuide: Boolean,
    avatarBitmap: Bitmap?,
    imageSlots: Map<String, Bitmap>,
    exportState: ExportState,
    isSplitScreen: Boolean,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onScrubTo: (Long) -> Unit,
    onToggleSafeZoneGuide: (Boolean) -> Unit,
    onExportVideo: () -> Unit,
    onShareExported: (ExportState.Success) -> Unit,
    onDismissExportState: () -> Unit,
    onBackToVoices: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(context) { DmCanvasRenderer(context) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Preview Header Pill Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "9:16",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = backgroundMode.hexLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = if (alignedVoiceCount > 0) StudioMint.copy(alpha = 0.16f) else StudioSurfaceElevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (alignedVoiceCount > 0) StudioMint else TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (alignedVoiceCount > 0) "Voice ($alignedVoiceCount)" else "Auto Timing",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (alignedVoiceCount > 0) StudioMint else TextMuted
                        )
                    }
                }
                if (autoSfxCount > 0) {
                    Surface(
                        color = StudioAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = StudioAmber,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "SFX ($autoSfxCount)",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioAmber
                            )
                        }
                    }
                }
            }

            FilterChip(
                selected = showSafeZoneGuide,
                onClick = { onToggleSafeZoneGuide(!showSafeZoneGuide) },
                label = {
                    Text(
                        text = "Safe Zone",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.GridOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = IgBlue.copy(alpha = 0.2f),
                    selectedLabelColor = ElectricCyan,
                    selectedLeadingIconColor = ElectricCyan
                ),
                modifier = Modifier.testTag("safe_zone_toggle")
            )
        }

        // 9:16 Vertical Preview Stage
        val previewBoxModifier = if (isSplitScreen) {
            Modifier
                .heightIn(min = 320.dp, max = 540.dp)
                .aspectRatio(9f / 16f)
        } else {
            Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(9f / 16f)
        }

        Box(
            modifier = previewBoxModifier
                .clip(RoundedCornerShape(20.dp))
                .border(1.5.dp, StudioOutline, RoundedCornerShape(20.dp))
                .testTag("preview_canvas_container")
        ) {
            // Checkerboard backdrop visible under Transparent mode
            if (backgroundMode == BackgroundMode.TRANSPARENT) {
                CheckerboardBackground(modifier = Modifier.fillMaxSize())
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                drawIntoCanvas { composeCanvas ->
                    renderer.renderFrame(
                        canvas = composeCanvas.nativeCanvas,
                        outputWidth = size.width.toInt().coerceAtLeast(1),
                        outputHeight = size.height.toInt().coerceAtLeast(1),
                        timeMs = currentTimeMs,
                        plan = plan,
                        backgroundMode = backgroundMode,
                        avatarBitmap = avatarBitmap,
                        images = imageSlots,
                        showSafeZoneGuide = showSafeZoneGuide,
                        gameplayCutMode = gameplayCutMode,
                        backgroundVideoFrame = backgroundVideoFrame
                    )
                }
            }

            if (plan.events.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Add script lines or tap Load Sample Script",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Playback Controls & Timeline Scrubber Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                val totalMs = plan.totalDurationMs.coerceAtLeast(1L)
                val sliderPos = if (plan.totalDurationMs > 0L) {
                    currentTimeMs.toFloat().coerceIn(0f, totalMs.toFloat())
                } else {
                    0f
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatMs(currentTimeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Text(
                        text = formatMs(plan.totalDurationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                Slider(
                    value = sliderPos,
                    onValueChange = { onScrubTo(it.toLong()) },
                    valueRange = 0f..totalMs.toFloat(),
                    enabled = plan.totalDurationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = IgBlue,
                        inactiveTrackColor = StudioOutline
                    ),
                    modifier = Modifier.testTag("timeline_scrubber")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    FilledTonalIconButton(
                        onClick = onRestart,
                        enabled = plan.events.isNotEmpty(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = StudioSurfaceVariant,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Restart playback"
                        )
                    }

                    Spacer(Modifier.width(16.dp))

                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        enabled = plan.events.isNotEmpty(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = IgBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(Modifier.width(16.dp))

                    Surface(
                        color = StudioSurfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${plan.events.size} msgs",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Export Action & Status
        val isExporting = exportState is ExportState.Exporting
        val exportLabel = if (backgroundMode == BackgroundMode.TRANSPARENT) {
            "Export 60fps Alpha Frames (.zip)"
        } else {
            "Export 1080×1920 60fps MP4"
        }

        Button(
            onClick = onExportVideo,
            enabled = plan.events.isNotEmpty() && !isExporting,
            colors = ButtonDefaults.buttonColors(
                containerColor = IgBlue,
                contentColor = Color.White,
                disabledContainerColor = StudioSurfaceElevated,
                disabledContentColor = TextMuted
            ),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp, horizontal = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag("export_video_button")
        ) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (isExporting) "Rendering Video..." else exportLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Export Progress / Result Banner
        AnimatedVisibility(visible = exportState !is ExportState.Idle) {
            when (exportState) {
                is ExportState.Exporting -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        border = BorderStroke(1.dp, IgBlue.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = exportState.status,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${(exportState.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { exportState.progress.coerceIn(0f, 1f) },
                                color = ElectricCyan,
                                trackColor = StudioOutline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                is ExportState.Success -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioMint.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, StudioMint.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_success_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = StudioMint
                                    )
                                    Column {
                                        Text(
                                            text = exportState.formatLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = exportState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onDismissExportState,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        tint = TextSecondary
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            FilledTonalButton(
                                onClick = { onShareExported(exportState) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = StudioMint.copy(alpha = 0.22f),
                                    contentColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("share_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Share to CapCut / Reels / Files")
                            }
                        }
                    }
                }

                is ExportState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioRose.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, StudioRose.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = StudioRose
                                )
                                Text(
                                    text = exportState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            IconButton(
                                onClick = onDismissExportState,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss error",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }

                ExportState.Idle -> Unit
            }
        }

        if (!isSplitScreen && onBackToVoices != null) {
            OutlinedButton(
                onClick = onBackToVoices,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("step4_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Back to ElevenLabs Voices")
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val tileSize = 18.dp.toPx()
        val cols = ceil(size.width / tileSize).toInt()
        val rows = ceil(size.height / tileSize).toInt()
        val light = Color(0xFF282E3D)
        val dark = Color(0xFF1A1F2B)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val color = if ((r + c) % 2 == 0) light else dark
                drawRect(
                    color = color,
                    topLeft = Offset(c * tileSize, r * tileSize),
                    size = Size(tileSize, tileSize)
                )
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val secs = clamped / 1000L
    val tenths = (clamped % 1000L) / 100L
    val mins = secs / 60L
    val remSecs = secs % 60L
    return String.format("%02d:%02d.%d", mins, remSecs, tenths)
}
