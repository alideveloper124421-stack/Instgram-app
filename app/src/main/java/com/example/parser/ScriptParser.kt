package com.example.parser

import com.example.model.ChatMessage
import com.example.model.LineAlignment
import com.example.model.LineSfxAssignment
import com.example.model.ParseResult
import com.example.model.ParseWarning
import com.example.model.Sender
import com.example.model.SfxAsset
import com.example.model.TimelineEvent
import com.example.model.TimelinePlan
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object ScriptParser {

    val SAMPLE_SCRIPT = """
        Dilog/person1/line1/(Yo bro did you see this sky parkour map?)
        Dilog/person2/line1/(Wait no, send it rn)
        Dilog/person1/line2/[img1]/(Look at this insane $10k jump!)
        Dilog/person2/line2/(Ain't no way that's real 💀)
        Dilog/person1/line3/[img1]
        Dilog/person2/line3/(WHOA! Hop on in 5 mins, we running this)
    """.trimIndent()

    private val headerRegex = Regex(
        pattern = """^(?:dilog|dialog)\s*/\s*(person1|person2)\s*/\s*([^/]+?)\s*/\s*(.+)$""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val sfxTagRegex = Regex("""[\[{]sfx\s*:\s*([^\]}]+)[\]}]""", RegexOption.IGNORE_CASE)
    private val imageTagRegex = Regex("""\[(img\d+)]""", RegexOption.IGNORE_CASE)
    private val textGroupRegex = Regex("""\((.*)\)""", RegexOption.DOT_MATCHES_ALL)

    fun parse(script: String): ParseResult {
        val messages = mutableListOf<ChatMessage>()
        val warnings = mutableListOf<ParseWarning>()
        val referencedImages = linkedSetOf<String>()

        val lines = script.lines()
        var msgId = 0

        lines.forEachIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                return@forEachIndexed
            }

            val match = headerRegex.matchEntire(trimmed)
            if (match == null) {
                warnings.add(
                    ParseWarning(
                        lineNumber = idx + 1,
                        rawLine = trimmed,
                        reason = "Expected format: Dilog/person1/line1/(Message) or [img1]"
                    )
                )
                return@forEachIndexed
            }

            val senderToken = match.groupValues[1].lowercase()
            val sender = if (senderToken == "person1") Sender.PERSON1 else Sender.PERSON2
            val lineLabel = match.groupValues[2].trim()
            val rawPayload = match.groupValues[3].trim()

            // Extract optional [sfx:...] or {sfx:...} tag first
            val sfxMatch = sfxTagRegex.find(rawPayload)
            val forcedSfxTag = sfxMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            val payloadAfterSfx = if (sfxMatch != null) {
                rawPayload.replace(sfxTagRegex, "").replace("//", "/").trim().removePrefix("/").trim()
            } else {
                rawPayload
            }

            val imageMatch = imageTagRegex.find(payloadAfterSfx)
            val imageKey = imageMatch?.groupValues?.get(1)?.lowercase()
            if (imageKey != null) {
                referencedImages.add(imageKey)
            }

            val payloadWithoutImg = if (imageMatch != null) {
                payloadAfterSfx.replaceFirst(imageMatch.value, "").trim().removePrefix("/").trim()
            } else {
                payloadAfterSfx
            }

            val textMatch = textGroupRegex.find(payloadWithoutImg)
            val extractedText = textMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

            if (extractedText == null && imageKey == null) {
                warnings.add(
                    ParseWarning(
                        lineNumber = idx + 1,
                        rawLine = trimmed,
                        reason = "Line needs (text), [imgN], or both."
                    )
                )
                return@forEachIndexed
            }

            messages.add(
                ChatMessage(
                    id = msgId++,
                    lineLabel = lineLabel,
                    sender = sender,
                    text = extractedText,
                    imageKey = imageKey,
                    forcedSfxTag = forcedSfxTag
                )
            )
        }

        return ParseResult(
            messages = messages,
            warnings = warnings,
            referencedImages = referencedImages
        )
    }

    fun buildTimeline(
        messages: List<ChatMessage>,
        messageDelaySec: Float,
        showTypingIndicator: Boolean,
        alignments: Map<Int, LineAlignment> = emptyMap(),
        sfxAssignments: Map<Int, LineSfxAssignment> = emptyMap(),
        sfxAssets: List<SfxAsset> = emptyList()
    ): TimelinePlan {
        if (messages.isEmpty()) {
            return TimelinePlan(events = emptyList(), totalDurationMs = 0L)
        }

        val sfxById = sfxAssets.associateBy { it.id }
        val hasVoices = alignments.isNotEmpty()
        val fallbackStepMs = (messageDelaySec * 1000f).roundToLong().coerceIn(250L, 5000L)
        val interLineGapMs = if (hasVoices) min(460L, (fallbackStepMs * 0.22f).roundToLong()) else fallbackStepMs
        val initialLeadMs = 320L
        val endHoldMs = 1400L
        val events = mutableListOf<TimelineEvent>()

        var cursorMs = initialLeadMs
        messages.forEachIndexed { index, message ->
            val align = alignments[message.id]
            val voiceDurMs = if (align != null) {
                (align.clipDurationSec * 1000f).roundToLong().coerceAtLeast(220L)
            } else {
                fallbackStepMs
            }

            val typingDurationMs = if (showTypingIndicator && message.sender == Sender.PERSON2) {
                if (hasVoices) 520L else min(680L, (fallbackStepMs * 0.55f).roundToLong()).coerceAtLeast(320L)
            } else {
                0L
            }

            var appearMs = cursorMs + (align?.nudgeMs ?: 0L)
            if (index > 0) {
                appearMs = max(events[index - 1].appearMs + 160L, appearMs)
            } else {
                appearMs = max(0L, appearMs)
            }

            var typingStartMs: Long? = null
            if (typingDurationMs > 0L) {
                if (index == 0) {
                    typingStartMs = max(0L, appearMs)
                    appearMs = typingStartMs + typingDurationMs
                } else {
                    val prevEnd = events[index - 1].endMs
                    val desiredStart = appearMs - typingDurationMs
                    if (desiredStart < prevEnd + 80L) {
                        typingStartMs = prevEnd + 80L
                        appearMs = typingStartMs + typingDurationMs
                    } else {
                        typingStartMs = desiredStart
                    }
                }
            }

            val endMs = appearMs + voiceDurMs
            val sfxId = sfxAssignments[message.id]?.sfxId
            val assignedSfx = sfxId?.let { sfxById[it] }

            events.add(
                TimelineEvent(
                    messageIndex = index,
                    message = message,
                    typingStartMs = typingStartMs,
                    appearMs = appearMs,
                    endMs = endMs,
                    alignment = align,
                    sfxPcm = assignedSfx?.pcm,
                    sfxName = assignedSfx?.name
                )
            )

            cursorMs = endMs + if (hasVoices) interLineGapMs else 0L
        }

        val totalDurationMs = events.last().endMs + endHoldMs
        return TimelinePlan(events = events, totalDurationMs = totalDurationMs)
    }
}
