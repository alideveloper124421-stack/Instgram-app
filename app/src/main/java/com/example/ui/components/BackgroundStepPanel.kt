package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BackgroundMode
import com.example.model.BackgroundVideoInfo
import com.example.model.GameplayCutMode
import com.example.ui.theme.ChromaGreenBg
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgBlue
import com.example.ui.theme.PureBlackBg
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackgroundStepPanel(
    backgroundMode: BackgroundMode,
    gameplayCutMode: GameplayCutMode,
    backgroundVideoInfo: BackgroundVideoInfo,
    isLoadingBgVideo: Boolean,
    onPickBackgroundVideo: () -> Unit,
    onClearBackgroundVideo: () -> Unit,
    onBackgroundModeChange: (BackgroundMode) -> Unit,
    onGameplayCutModeChange: (GameplayCutMode) -> Unit,
    onNextStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Main Background Video Uploader
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Step 1 — Main Background Video",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    if (backgroundVideoInfo.uri != null) {
                        IconButton(
                            onClick = onClearBackgroundVideo,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove background video",
                                tint = TextSecondary
                            )
                        }
                    }
                }

                Text(
                    text = "Upload a long gameplay/parkour video (e.g., Minecraft parkour) as the base layer underneath your DM chat, or use procedural/overlay modes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Surface(
                    color = StudioSurfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (backgroundVideoInfo.uri != null) StudioMint.copy(alpha = 0.7f) else StudioOutline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideoFile,
                                contentDescription = null,
                                tint = if (backgroundVideoInfo.uri != null) StudioMint else ElectricCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = backgroundVideoInfo.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = if (backgroundVideoInfo.uri != null) {
                                    val secs = backgroundVideoInfo.durationMs / 1000f
                                    String.format(
                                        "%.1fs • %dx%d ready",
                                        secs,
                                        backgroundVideoInfo.width,
                                        backgroundVideoInfo.height
                                    )
                                } else {
                                    "No video file chosen — procedural sky parkour active"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (backgroundVideoInfo.uri != null) StudioMint else TextMuted
                                )
                            }

                            FilledTonalButton(
                                onClick = onPickBackgroundVideo,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = IgBlue.copy(alpha = 0.2f),
                                    contentColor = ElectricCyan
                                ),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("upload_bg_video_btn")
                            ) {
                                Text(if (backgroundVideoInfo.uri != null) "Replace" else "Upload Video")
                            }
                        }

                        if (isLoadingBgVideo) {
                            LinearProgressIndicator(
                                color = ElectricCyan,
                                trackColor = StudioOutline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = "Extracting video frames for preview...",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }

                        if (backgroundVideoInfo.previewStrip.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                backgroundVideoInfo.previewStrip.take(10).forEachIndexed { idx, bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Background frame ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(92.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, StudioOutline, RoundedCornerShape(8.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Layer Mode & Cut / Loop Behavior
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Background Layer & Cut Mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 2
                ) {
                    BackgroundMode.entries.forEach { mode ->
                        val selected = mode == backgroundMode
                        BgLayerCard(
                            mode = mode,
                            selected = selected,
                            onClick = { onBackgroundModeChange(mode) },
                            modifier = Modifier.weight(1f, fill = true)
                        )
                    }
                }

                AnimatedVisibility(visible = backgroundMode == BackgroundMode.GAMEPLAY_CUTS) {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            text = "Cuts & Looping Across Duration",
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricCyan
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GameplayCutMode.entries.forEach { cutMode ->
                                FilterChip(
                                    selected = cutMode == gameplayCutMode,
                                    onClick = { onGameplayCutModeChange(cutMode) },
                                    label = { Text(cutMode.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = IgBlue.copy(alpha = 0.24f),
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier.testTag("cut_mode_${cutMode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onNextStep,
            colors = ButtonDefaults.buttonColors(containerColor = IgBlue, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("step1_next_btn")
        ) {
            Text("Next: Dialogue Script & Images", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BgLayerCard(
    mode: BackgroundMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) IgBlue.copy(alpha = 0.16f) else StudioSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ElectricCyan else StudioOutline
        ),
        modifier = modifier
            .heightIn(min = 66.dp)
            .testTag("bg_mode_${mode.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val swatchModifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)

                when (mode) {
                    BackgroundMode.GAMEPLAY_CUTS -> Box(
                        modifier = swatchModifier.background(
                            Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF8B5CF6)))
                        )
                    )
                    BackgroundMode.PURE_BLACK -> Box(modifier = swatchModifier.background(PureBlackBg))
                    BackgroundMode.CHROMA_GREEN -> Box(modifier = swatchModifier.background(ChromaGreenBg))
                    BackgroundMode.TRANSPARENT -> Box(
                        modifier = swatchModifier.background(
                            Brush.linearGradient(listOf(Color(0xFF94A3B8), Color(0xFF334155)))
                        )
                    )
                }

                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) ElectricCyan else TextMuted,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
