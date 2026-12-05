package com.example.model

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

data class ChatMessage(
    val id: Int,
    val lineLabel: String,
    val sender: Sender,
    val text: String?,
    val imageKey: String?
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

data class TimelineEvent(
    val messageIndex: Int,
    val message: ChatMessage,
    val typingStartMs: Long?,
    val appearMs: Long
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
