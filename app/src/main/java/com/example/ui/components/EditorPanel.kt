package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BackgroundMode
import com.example.model.GameplayCutMode
import com.example.model.ParseResult
import com.example.model.Sender
import com.example.ui.theme.ChromaGreenBg
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IgBlue
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureBlackBg
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorPanel(
    activeStep: Int,
    scriptText: String,
    parseResult: ParseResult,
    avatarBitmap: Bitmap?,
    imageSlots: Map<String, Bitmap>,
    messageDelaySec: Float,
    typingIndicatorEnabled: Boolean,
    popSoundEnabled: Boolean,
    backgroundMode: BackgroundMode,
    gameplayCutMode: GameplayCutMode,
    onScriptChange: (String) -> Unit,
    onLoadSample: () -> Unit,
    onClearScript: () -> Unit,
    onAppendLine: (Sender, Boolean, Boolean) -> Unit,
    onAppendImageLine: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onClearAvatar: () -> Unit,
    onPickImageSlot: (String) -> Unit,
    onRemoveImageSlot: (String) -> Unit,
    onDelayChange: (Float) -> Unit,
    onTypingToggle: (Boolean) -> Unit,
    onPopSoundToggle: (Boolean) -> Unit,
    onTestPopSound: () -> Unit,
    onBackgroundModeChange: (BackgroundMode) -> Unit,
    onGameplayCutModeChange: (GameplayCutMode) -> Unit,
    onNavigateStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeStep == 1) {
        // 1. Script Input Card
        StudioSectionCard(
            title = stringResource(R.string.label_script_input),
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = onLoadSample,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = IgBlue.copy(alpha = 0.18f),
                            contentColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("load_sample_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_load_sample),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    IconButton(
                        onClick = onClearScript,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_script_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear script",
                            tint = TextSecondary
                        )
                    }
                }
            }
        ) {
            // Syntax quick-insert helper row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SyntaxChip(
                    label = "+ Person 1",
                    accentColor = IgBlue,
                    onClick = { onAppendLine(Sender.PERSON1, false, true) },
                    testTag = "chip_add_p1"
                )
                SyntaxChip(
                    label = "+ Person 2",
                    accentColor = Color(0xFF71717A),
                    onClick = { onAppendLine(Sender.PERSON2, false, true) },
                    testTag = "chip_add_p2"
                )
                SyntaxChip(
                    label = "+ Img + Text",
                    accentColor = ElectricCyan,
                    onClick = { onAppendLine(Sender.PERSON1, true, true) },
                    testTag = "chip_add_img_text"
                )
                SyntaxChip(
                    label = "+ Img Only",
                    accentColor = StudioMint,
                    onClick = { onAppendLine(Sender.PERSON1, true, false) },
                    testTag = "chip_add_img_only"
                )
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = scriptText,
                onValueChange = onScriptChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 176.dp, max = 270.dp)
                    .testTag("script_input_field"),
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = TextPrimary
                ),
                placeholder = {
                    Text(
                        text = "Dilog/person1/line1/(Hello bro)\nDilog/person2/line1/(What's up?)\nDilog/person1/line2/[img1]/(Look at this)",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF0B0F17),
                    unfocusedContainerColor = Color(0xFF0B0F17),
                    focusedBorderColor = IgBlue,
                    unfocusedBorderColor = StudioOutline,
                    cursorColor = ElectricCyan
                ),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(Modifier.height(8.dp))

            // Live Syntax Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val hasWarnings = parseResult.warnings.isNotEmpty()
                    Icon(
                        imageVector = if (hasWarnings) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (hasWarnings) StudioAmber else StudioMint,
                        modifier = Modifier.size(16.dp)
                    )
                    val statusText = when {
                        parseResult.messages.isEmpty() && !hasWarnings -> "Empty script — load sample or add lines"
                        hasWarnings -> "${parseResult.messages.size} lines parsed • ${parseResult.warnings.size} syntax warning"
                        else -> "${parseResult.messages.size} bubbles ready"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasWarnings) StudioAmber else TextSecondary
                    )
                }

                Text(
                    text = "Dilog/person1/line1/(text)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            AnimatedVisibility(visible = parseResult.warnings.isNotEmpty()) {
                val firstWarn = parseResult.warnings.firstOrNull()
                if (firstWarn != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        color = StudioAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Line ${firstWarn.lineNumber}: ${firstWarn.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // 2. Media & Avatar Uploader Card
        StudioSectionCard(
            title = stringResource(R.string.label_media_uploader)
        ) {
            // Person 2 Avatar Row
            Surface(
                color = StudioSurfaceVariant,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF5865F2), Color(0xFFE1306C))
                                )
                            )
                            .clickable(onClick = onPickAvatar)
                            .testTag("avatar_picker_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "Person 2 avatar preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Default avatar",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_person2_avatar),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = if (avatarBitmap != null) "Custom circular avatar active" else "Tap to upload profile photo",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    FilledTonalButton(
                        onClick = onPickAvatar,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("upload_avatar_button")
                    ) {
                        Text(if (avatarBitmap != null) "Change" else "Upload")
                    }

                    if (avatarBitmap != null) {
                        IconButton(
                            onClick = onClearAvatar,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove avatar",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Script Image Slots ([img1], [img2], [img3]...)",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(Modifier.height(8.dp))

            // Determine dynamic slot count: at least 3 slots, plus 1 extra empty slot beyond highest uploaded/referenced
            val highestUploaded = imageSlots.keys
                .mapNotNull { it.removePrefix("img").toIntOrNull() }
                .maxOrNull() ?: 0
            val highestReferenced = parseResult.referencedImages
                .mapNotNull { it.removePrefix("img").toIntOrNull() }
                .maxOrNull() ?: 0
            val slotCount = max(3, max(highestUploaded, highestReferenced) + 1).coerceAtMost(8)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3
            ) {
                for (index in 1..slotCount) {
                    val key = "img$index"
                    val bmp = imageSlots[key]
                    val isReferenced = parseResult.referencedImages.contains(key)
                    ImageSlotCard(
                        slotIndex = index,
                        slotKey = key,
                        bitmap = bmp,
                        isReferencedInScript = isReferenced,
                        onPick = { onPickImageSlot(key) },
                        onRemove = { onRemoveImageSlot(key) },
                        onInsertIntoScript = { onAppendImageLine(key) },
                        modifier = Modifier.weight(1f, fill = true)
                    )
                }
            }
        }

            Button(
                onClick = { onNavigateStep(2) },
                colors = ButtonDefaults.buttonColors(containerColor = IgBlue, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("step1_next_btn")
            ) {
                Text("Next: Style & Gameplay Cuts", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
        // 3. Timing & Style Controls Card
        StudioSectionCard(
            title = stringResource(R.string.label_timing_controls)
        ) {
            // Message Delay Slider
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
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_message_delay),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }

                Surface(
                    color = IgBlue.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    val formattedDelay = String.format("%.1fs", messageDelaySec)
                    Text(
                        text = formattedDelay,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Slider(
                value = messageDelaySec,
                onValueChange = { raw ->
                    val snapped = (raw * 10f).roundToInt() / 10f
                    onDelayChange(snapped)
                },
                valueRange = 0.4f..3.5f,
                colors = SliderDefaults.colors(
                    thumbColor = ElectricCyan,
                    activeTrackColor = IgBlue,
                    inactiveTrackColor = StudioOutline
                ),
                modifier = Modifier.testTag("delay_slider")
            )

            Spacer(Modifier.height(6.dp))

            // Typing Indicator Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTypingToggle(!typingIndicatorEnabled) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.label_typing_indicator),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Animated 3-dot bubble before Person 2 replies",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = typingIndicatorEnabled,
                    onCheckedChange = onTypingToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = IgBlue
                    ),
                    modifier = Modifier.testTag("typing_toggle")
                )
            }

            Spacer(Modifier.height(4.dp))

            // Pop Sound Effect Toggle + Test Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPopSoundToggle(!popSoundEnabled) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.label_pop_sound),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Crisp pop SFX on every new bubble",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onTestPopSound,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = StudioSurfaceElevated,
                            contentColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("test_pop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Test pop sound"
                        )
                    }
                    Switch(
                        checked = popSoundEnabled,
                        onCheckedChange = onPopSoundToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = IgBlue
                        ),
                        modifier = Modifier.testTag("pop_sound_toggle")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Background Mode Selector
            Text(
                text = stringResource(R.string.label_background_mode),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 2
            ) {
                BackgroundMode.entries.forEach { mode ->
                    val selected = mode == backgroundMode
                    BackgroundModeOption(
                        mode = mode,
                        selected = selected,
                        onClick = { onBackgroundModeChange(mode) },
                        modifier = Modifier.weight(1f, fill = true)
                    )
                }
            }

            AnimatedVisibility(visible = backgroundMode == BackgroundMode.GAMEPLAY_CUTS) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Text(
                        text = "Gameplay Cut Cadence",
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onNavigateStep(1) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .heightIn(min = 50.dp)
                    .testTag("step2_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Script")
            }

            Button(
                onClick = { onNavigateStep(3) },
                colors = ButtonDefaults.buttonColors(containerColor = IgBlue, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .heightIn(min = 50.dp)
                    .testTag("step2_next_btn")
            ) {
                Text("Next: Voices", fontWeight = FontWeight.SemiBold)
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
private fun StudioSectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                trailing?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SyntaxChip(
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = accentColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun ImageSlotCard(
    slotIndex: Int,
    slotKey: String,
    bitmap: Bitmap?,
    isReferencedInScript: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    onInsertIntoScript: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StudioSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                bitmap != null -> IgBlue.copy(alpha = 0.6f)
                isReferencedInScript -> StudioAmber.copy(alpha = 0.7f)
                else -> StudioOutline
            }
        ),
        modifier = modifier
            .heightIn(min = 98.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPick)
            .testTag("image_slot_$slotKey")
    ) {
        if (bitmap != null) {
            Box(modifier = Modifier.fillMaxWidth().height(104.dp)) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Uploaded $slotKey",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )
                // Tag badge top-left
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "[$slotKey]",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Remove button top-right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove $slotKey",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }

                // Bottom action to insert line referencing this image
                Surface(
                    onClick = onInsertIntoScript,
                    color = IgBlue.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                ) {
                    Text(
                        text = "Use [$slotKey]",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isReferencedInScript) Icons.Default.Image else Icons.Default.AddPhotoAlternate,
                    contentDescription = "Add Image $slotIndex",
                    tint = if (isReferencedInScript) StudioAmber else ElectricCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "+ Add Image $slotIndex",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isReferencedInScript) "Needed [$slotKey]" else "[$slotKey]",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isReferencedInScript) StudioAmber else TextMuted
                )
            }
        }
    }
}

@Composable
private fun BackgroundModeOption(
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
            .heightIn(min = 68.dp)
            .testTag("bg_mode_${mode.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (mode) {
                    BackgroundMode.PURE_BLACK -> {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(PureBlackBg)
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        )
                    }
                    BackgroundMode.CHROMA_GREEN -> {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(ChromaGreenBg)
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        )
                    }
                    BackgroundMode.TRANSPARENT -> {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF94A3B8), Color(0xFF334155))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                    }
                    BackgroundMode.GAMEPLAY_CUTS -> {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF38BDF8), Color(0xFF8B5CF6))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                    }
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
