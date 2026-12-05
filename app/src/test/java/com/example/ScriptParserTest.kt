package com.example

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
}
