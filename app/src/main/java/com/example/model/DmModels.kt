package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import java.io.File

enum class Sender {
    PERSON1,
    PERSON2
}

enum class BackgroundMode(
    val title: String,
    val subtitle: String,
    val hexLabel: String
) {
    GAMEPLAY_CUTS(
        title = "Main Video",
        subtitle = "Parkour / loop / cuts",
        hexLabel = "VIDEO"
    ),
    PURE_BLACK(
        title = "Pure Black",
        subtitle = "Screen / Lighten overlay",
        hexLabel = "#000000"
    ),
    CHROMA_GREEN(
        title = "Chroma Green",
        subtitle = "Chroma Key removal",
        hexLabel = "#00FF00"
    ),
    TRANSPARENT(
        title = "Transparent",
        subtitle = "Alpha RGBA export",
        hexLabel = "ALPHA"
    )
}

enum class GameplayCutMode(val label: String) {
    SPEAKER_TURN("Cut on speaker turn"),
    EVERY_TWO_LINES("Cut every 2 lines"),
    EVERY_LINE("Cut on every line"),
    TIMED_SEGMENTS("Cut every 3.5s"),
    CONTINUOUS_LOOP("Continuous loop")
}

enum class SfxCategory(val label: String) {
    DRAMATIC_IMPACT("Dramatic Impact"),
    SUSPENSE_RISER("Suspense / Reveal"),
    COMICAL_SURPRISE("Comical / Reaction"),
    GENERAL_ACCENT("Accent")
}

data class SfxAsset(
    val id: String,
    val name: String,
    val category: SfxCategory,
    val pcm: ShortArray
) {
    val durationSec: Float
        get() = pcm.size.toFloat() / 44100f
}

data class LineSfxAssignment(
    val messageId: Int,
    val sfxId: String?,
    val reason: String,
    val isManual: Boolean = false
)

data class BackgroundVideoInfo(
    val uri: Uri? = null,
    val displayName: String = "Procedural Sky Parkour",
    val durationMs: Long = 0L,
    val width: Int = 1080,
    val height: Int = 1920,
    val previewStrip: List<Bitmap> = emptyList()
)

data class ChatMessage(
    val id: Int,
    val lineLabel: String,
    val sender: Sender,
    val text: String?,
    val imageKey: String?,
    val forcedSfxTag: String? = null
)

data class ParseWarning(
    val lineNumber: Int,
    val rawLine: String,
    val reason: String
)

data class ParseResult(
    val messages: List<ChatMessage>,
    val warnings: List<ParseWarning>,
    val referencedImages: Set<String>
)

data class LineAlignment(
    val messageId: Int,
    val pcm: ShortArray?,
    val sourceStartSec: Float,
    val sourceEndSec: Float,
    val matchedText: String,
    val confidence: String,
    val nudgeMs: Long = 0L
) {
    val clipDurationSec: Float
        get() = (sourceEndSec - sourceStartSec).coerceAtLeast(0.15f)
}

data class TimelineEvent(
    val messageIndex: Int,
    val message: ChatMessage,
    val typingStartMs: Long?,
    val appearMs: Long,
    val endMs: Long,
    val alignment: LineAlignment? = null,
    val sfxPcm: ShortArray? = null,
    val sfxName: String? = null
)

data class TimelinePlan(
    val events: List<TimelineEvent>,
    val totalDurationMs: Long
)

sealed class ExportState {
    data object Idle : ExportState()
    data class Exporting(
        val progress: Float,
        val status: String
    ) : ExportState()

    data class Success(
        val mediaUri: Uri?,
        val shareFile: File,
        val mimeType: String,
        val formatLabel: String,
        val message: String
    ) : ExportState()

    data class Error(val message: String) : ExportState()
}
