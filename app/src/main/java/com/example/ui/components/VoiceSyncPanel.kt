package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Sender
import com.example.model.TimelinePlan
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgBlue
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.CharacterVoiceState
import kotlin.math.roundToInt

@Composable
fun VoiceSyncPanel(
    p1Voice: CharacterVoiceState,
    p2Voice: CharacterVoiceState,
    silenceGapMs: Int,
    statusMessage: String,
    timelinePlan: TimelinePlan,
    onUploadVoice: (Sender) -> Unit,
    onClearVoice: (Sender) -> Unit,
    onUpdateTranscript: (Sender, String) -> Unit,
    onSilenceGapChange: (Int) -> Unit,
    onAutoAlign: () -> Unit,
    onGenerateDemoVoices: () -> Unit,
    onPlayLine: (Int) -> Unit,
    onNudgeLine: (Int, Long) -> Unit,
    onDurationSliderChange: (Int, Float) -> Unit,
    onResetNudges: () -> Unit,
    onNavigateStep: (Int) -> Unit,
    isSplitScreen: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ElevenLabs Upload & Extraction Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Step 3 — ElevenLabs Voices",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    FilledTonalButton(
                        onClick = onGenerateDemoVoices,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = StudioMint.copy(alpha = 0.18f),
                            contentColor = StudioMint
                        ),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("generate_demo_voices_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Demo Voices", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Text(
                    text = "Upload one combined ElevenLabs audio file (.mp3, .wav, .m4a, .ogg, .webm) per character or select multiple clips in order.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                CharacterVoiceCard(
                    label = "Character 1 Voice (person1)",
                    accentColor = IgBlue,
                    voiceState = p1Voice,
                    onUpload = { onUploadVoice(Sender.PERSON1) },
                    onClear = { onClearVoice(Sender.PERSON1) },
                    onTranscriptChange = { onUpdateTranscript(Sender.PERSON1, it) },
                    testTagPrefix = "p1"
                )

                CharacterVoiceCard(
                    label = "Character 2 Voice (person2)",
                    accentColor = Color(0xFF8B5CF6),
                    voiceState = p2Voice,
                    onUpload = { onUploadVoice(Sender.PERSON2) },
                    onClear = { onClearVoice(Sender.PERSON2) },
                    onTranscriptChange = { onUpdateTranscript(Sender.PERSON2, it) },
                    testTagPrefix = "p2"
                )

                // Silence split sensitivity slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pause Split Sensitivity",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Surface(
                            color = IgBlue.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${silenceGapMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Slider(
                        value = silenceGapMs.toFloat(),
                        onValueChange = { onSilenceGapChange(((it / 20f).roundToInt() * 20).coerceIn(120, 700)) },
                        valueRange = 120f..700f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = IgBlue,
                            inactiveTrackColor = StudioOutline
                        )
                    )
                }

                Button(
                    onClick = onAutoAlign,
                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("auto_align_voices_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Extract Segments & Auto-Align")
                }

                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
            }
        }

        // Alignment Preview & Fine-Tuning Card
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
                    Text(
                        text = "Alignment & Timing Fine-Tuning",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    OutlinedButton(
                        onClick = onResetNudges,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (timelinePlan.events.isEmpty()) {
                    Text(
                        text = "Add script lines in Step 1 to align voice segments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    timelinePlan.events.forEach { ev ->
                        val msg = ev.message
                        val align = ev.alignment
                        val senderColor = if (msg.sender == Sender.PERSON1) IgBlue else Color(0xFF8B5CF6)
                        val senderTag = if (msg.sender == Sender.PERSON1) "P1" else "P2"
                        val timeRange = String.format("%.2fs → %.2fs", ev.appearMs / 1000f, ev.endMs / 1000f)

                        Surface(
                            color = StudioSurfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = senderColor.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = senderTag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = senderColor,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                color = StudioSurfaceElevated,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = timeRange,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ElectricCyan,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = align?.confidence ?: "Visual only",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (align?.pcm != null) StudioMint else TextMuted
                                            )
                                        }

                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = msg.text ?: "[${msg.imageKey}]",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (align != null) {
                                            Text(
                                                text = String.format(
                                                    "Voice: \"%s\" (%.2fs–%.2fs)",
                                                    align.matchedText,
                                                    align.sourceStartSec,
                                                    align.sourceEndSec
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    FilledTonalButton(
                                        onClick = { onPlayLine(msg.id) },
                                        enabled = align?.pcm != null,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .testTag("play_line_${msg.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play voice clip",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("Play", style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                // Nudge controls (-100ms / +100ms) + Clip Duration slider
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Nudge:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    OutlinedButton(
                                        onClick = { onNudgeLine(msg.id, -100L) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 34.dp)
                                    ) {
                                        Text("-100ms", style = MaterialTheme.typography.labelSmall)
                                    }
                                    val nudgeMs = align?.nudgeMs ?: 0L
                                    Text(
                                        text = if (nudgeMs >= 0) "+${nudgeMs}ms" else "${nudgeMs}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan
                                    )
                                    OutlinedButton(
                                        onClick = { onNudgeLine(msg.id, 100L) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 34.dp)
                                    ) {
                                        Text("+100ms", style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                if (align?.pcm != null) {
                                    val maxPossibleDur = (align.pcm.size.toFloat() / 44100f - align.sourceStartSec)
                                        .coerceAtLeast(0.4f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Clip:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                        Slider(
                                            value = align.clipDurationSec.coerceIn(0.2f, maxPossibleDur),
                                            onValueChange = { onDurationSliderChange(msg.id, it) },
                                            valueRange = 0.2f..maxPossibleDur,
                                            modifier = Modifier.weight(1f),
                                            colors = SliderDefaults.colors(
                                                thumbColor = ElectricCyan,
                                                activeTrackColor = IgBlue,
                                                inactiveTrackColor = StudioOutline
                                            )
                                        )
                                        Text(
                                            text = String.format("%.2fs", align.clipDurationSec),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onNavigateStep(2) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(if (isSplitScreen) 1f else 0.42f)
                    .heightIn(min = 50.dp)
                    .testTag("step3_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Style & BG")
            }

            if (!isSplitScreen) {
                Button(
                    onClick = { onNavigateStep(4) },
                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.58f)
                        .heightIn(min = 50.dp)
                        .testTag("step3_next_btn")
                ) {
                    Text("Preview & Export", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CharacterVoiceCard(
    label: String,
    accentColor: Color,
    voiceState: CharacterVoiceState,
    onUpload: () -> Unit,
    onClear: () -> Unit,
    onTranscriptChange: (String) -> Unit,
    testTagPrefix: String
) {
    Surface(
        color = StudioSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (voiceState.pcms.isNotEmpty()) StudioMint.copy(alpha = 0.65f) else StudioOutline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (voiceState.pcms.isNotEmpty()) Icons.Default.GraphicEq else Icons.Default.AudioFile,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }

                if (voiceState.pcms.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear voice",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = if (voiceState.pcms.isNotEmpty()) {
                    String.format("%d clip(s) • %.1fs total", voiceState.clipCount, voiceState.totalDurationSec)
                } else {
                    "No audio uploaded (.mp3, .wav, .m4a, .ogg, .webm)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (voiceState.pcms.isNotEmpty()) StudioMint else TextMuted
            )

            FilledTonalButton(
                onClick = onUpload,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = accentColor.copy(alpha = 0.18f),
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .testTag("upload_voice_${testTagPrefix}")
            ) {
                Text(if (voiceState.pcms.isNotEmpty()) "Replace Audio File(s)" else "Upload Audio File(s)")
            }

            OutlinedTextField(
                value = voiceState.transcriptText,
                onValueChange = onTranscriptChange,
                label = { Text("Extracted / Editable Transcript (1 line per message)", fontSize = 11.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp, max = 140.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TextPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF0B0F17),
                    unfocusedContainerColor = Color(0xFF0B0F17),
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = StudioOutline
                ),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}
