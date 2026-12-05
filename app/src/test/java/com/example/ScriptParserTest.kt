package com.example

import com.example.model.LineAlignment
import com.example.model.Sender
import com.example.parser.ScriptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptParserTest {

    @Test
    fun parsesAllFourSyntaxPatternsAccurately() {
        val script = """
            Dilog/person1/line1/(Hello bro)
            Dilog/person2/line1/(What's up?)
            Dilog/person1/line2/[img1]/(Look at this)
            Dilog/person1/line3/[img1]
        """.trimIndent()

        val result = ScriptParser.parse(script)
        assertTrue(result.warnings.isEmpty())
        assertEquals(4, result.messages.size)

        val m0 = result.messages[0]
        assertEquals(Sender.PERSON1, m0.sender)
        assertEquals("Hello bro", m0.text)
        assertNull(m0.imageKey)

        val m1 = result.messages[1]
        assertEquals(Sender.PERSON2, m1.sender)
        assertEquals("What's up?", m1.text)
        assertNull(m1.imageKey)

        val m2 = result.messages[2]
        assertEquals(Sender.PERSON1, m2.sender)
        assertEquals("img1", m2.imageKey)
        assertEquals("Look at this", m2.text)

        val m3 = result.messages[3]
        assertEquals(Sender.PERSON1, m3.sender)
        assertEquals("img1", m3.imageKey)
        assertNull(m3.text)
    }

    @Test
    fun timelineSchedulesTypingIndicatorOnlyForPerson2() {
        val parsed = ScriptParser.parse(ScriptParser.SAMPLE_SCRIPT)
        val plan = ScriptParser.buildTimeline(parsed.messages, 1.2f, showTypingIndicator = true)
        assertEquals(6, plan.events.size)

        plan.events.forEach { ev ->
            if (ev.message.sender == Sender.PERSON2) {
                val startMs = ev.typingStartMs
                assertTrue(startMs != null && startMs < ev.appearMs)
            } else {
                assertNull(ev.typingStartMs)
            }
        }
    }

    @Test
    fun timelineUsesVoiceAlignmentDurationsAndNudges() {
        val script = """
            Dilog/person1/line1/(First voice line)
            Dilog/person2/line1/(Second reply line)
        """.trimIndent()
        val parsed = ScriptParser.parse(script)
        val alignments = mapOf(
            0 to LineAlignment(
                messageId = 0,
                pcm = null,
                sourceStartSec = 0f,
                sourceEndSec = 2.0f,
                matchedText = "First voice line",
                confidence = "Matched 100%",
                nudgeMs = 100L
            ),
            1 to LineAlignment(
                messageId = 1,
                pcm = null,
                sourceStartSec = 0f,
                sourceEndSec = 1.5f,
                matchedText = "Second reply line",
                confidence = "Matched 100%",
                nudgeMs = 0L
            )
        )

        val plan = ScriptParser.buildTimeline(parsed.messages, 1.2f, showTypingIndicator = true, alignments = alignments)
        assertEquals(2, plan.events.size)
        val ev0 = plan.events[0]
        val ev1 = plan.events[1]
        assertEquals(420L, ev0.appearMs)
        assertEquals(2420L, ev0.endMs)
        assertTrue(ev1.typingStartMs != null && ev1.typingStartMs!! >= ev0.endMs + 80L)
        assertEquals(1500L, ev1.endMs - ev1.appearMs)
    }
}
