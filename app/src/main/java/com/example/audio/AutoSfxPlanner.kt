package com.example.audio

import com.example.model.ChatMessage
import com.example.model.LineSfxAssignment
import com.example.model.SfxAsset
import com.example.model.SfxCategory
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

object AutoSfxPlanner {

    private val dramaticRegex = Regex(
        """\b(million|billion|thousand|money|cash|bank|rich|broke|secret|truth|lied|lying|cheated|exposed|caught|police|arrested|fired|dead|kill|knife|blood|dark|curse|insane|crazy|unbelievable|never|reveal|proof|watch this|look at|wait until|plot twist|betrayed|warning|danger|shocked|impossible|illegal)\b|\$\s*\d+""",
        RegexOption.IGNORE_CASE
    )

    private val comicalRegex = Regex(
        """\b(bro|bruh|ain't no way|aint no way|no way|what|wait|wtf|wth|omg|oh my|woah|whoa|cap|fr|real|really|seriously|ayo|sus|wild|tripping|clown|cooked|rip|lol|lmao|nah|huh)\b|[💀😭😱🤯😂🤡🔥👀]""",
        RegexOption.IGNORE_CASE
    )

    private val suspenseRegex = Regex(
        """\b(wait|hold on|listen|guess what|until|suddenly|then|behind|door|midnight|silence|whisper|don't move|dont move|look closer)\b|\.\.\.""",
        RegexOption.IGNORE_CASE
    )

    fun classifySfxAsset(name: String, pcm: ShortArray): SfxCategory {
        val lower = name.lowercase()
        return when {
            lower.containsAny("boom", "impact", "vine", "bass", "slam", "hit", "thud", "drop", "braam", "dramatic", "punch", "thunder") ->
                SfxCategory.DRAMATIC_IMPACT
            lower.containsAny("riser", "whoosh", "tension", "sweep", "build", "glitch", "horror", "scary", "reveal", "swish", "suspense") ->
                SfxCategory.SUSPENSE_RISER
            lower.containsAny("woah", "whoa", "bruh", "meme", "boing", "huh", "funny", "laugh", "comedy", "comical", "scream", "gasp", "wow", "oof", "honk", "pop", "ding") ->
                SfxCategory.COMICAL_SURPRISE
            else -> classifyByAudioProfile(pcm)
        }
    }

    private fun String.containsAny(vararg tokens: String): Boolean = tokens.any { this.contains(it) }

    private fun classifyByAudioProfile(pcm: ShortArray): SfxCategory {
        if (pcm.size < 200) return SfxCategory.GENERAL_ACCENT
        val half = pcm.size / 2
        var firstSum = 0.0
        var secondSum = 0.0
        var zeroCrossings = 0
        for (i in 0 until half) {
            val v = pcm[i] / 32768.0
            firstSum += v * v
            if (i > 0 && ((pcm[i] >= 0) != (pcm[i - 1] >= 0))) zeroCrossings++
        }
        for (i in half until pcm.size) {
            val v = pcm[i] / 32768.0
            secondSum += v * v
        }
        val firstRms = sqrt(firstSum / half.coerceAtLeast(1))
        val secondRms = sqrt(secondSum / (pcm.size - half).coerceAtLeast(1))
        val zcrRate = zeroCrossings.toDouble() / (half.toDouble() / 44100.0).coerceAtLeast(0.01)

        return when {
            secondRms > firstRms * 1.28 -> SfxCategory.SUSPENSE_RISER
            zcrRate < 450.0 -> SfxCategory.DRAMATIC_IMPACT
            else -> SfxCategory.COMICAL_SURPRISE
        }
    }

    fun autoAssignSfx(
        messages: List<ChatMessage>,
        sfxAssets: List<SfxAsset>,
        existingAssignments: Map<Int, LineSfxAssignment> = emptyMap(),
        preserveManualEdits: Boolean = true
    ): Map<Int, LineSfxAssignment> {
        val result = linkedMapOf<Int, LineSfxAssignment>()
        if (messages.isEmpty()) return result

        if (sfxAssets.isEmpty()) {
            messages.forEach { msg ->
                val prev = existingAssignments[msg.id]
                if (preserveManualEdits && prev != null && prev.isManual && prev.sfxId == null) {
                    result[msg.id] = prev
                } else {
                    result[msg.id] = LineSfxAssignment(
                        messageId = msg.id,
                        sfxId = null,
                        reason = "No SFX uploaded",
                        isManual = false
                    )
                }
            }
            return result
        }

        val byCategory = sfxAssets.groupBy { it.category }
        val categoryCounters = mutableMapOf<SfxCategory, Int>()
        var lastPlacedIndex = -10
        var lastPlacedCategory: SfxCategory? = null

        fun pickAsset(preferred: SfxCategory): SfxAsset {
            val bucket = byCategory[preferred]
                ?: when (preferred) {
                    SfxCategory.SUSPENSE_RISER -> byCategory[SfxCategory.DRAMATIC_IMPACT]
                    SfxCategory.DRAMATIC_IMPACT -> byCategory[SfxCategory.SUSPENSE_RISER]
                    SfxCategory.COMICAL_SURPRISE -> byCategory[SfxCategory.GENERAL_ACCENT]
                    SfxCategory.GENERAL_ACCENT -> byCategory[SfxCategory.COMICAL_SURPRISE]
                }
                ?: sfxAssets
            val idx = categoryCounters.getOrDefault(preferred, 0)
            categoryCounters[preferred] = idx + 1
            return bucket[idx % bucket.size]
        }

        messages.forEachIndexed { index, msg ->
            val prev = existingAssignments[msg.id]
            if (preserveManualEdits && prev != null && prev.isManual) {
                if (prev.sfxId == null || sfxAssets.any { it.id == prev.sfxId }) {
                    result[msg.id] = prev
                    if (prev.sfxId != null) {
                        lastPlacedIndex = index
                        lastPlacedCategory = sfxAssets.firstOrNull { it.id == prev.sfxId }?.category
                    }
                    return@forEachIndexed
                }
            }

            // 1. Check explicit script [sfx:...] tag override
            val tag = msg.forcedSfxTag?.trim()
            if (!tag.isNullOrEmpty()) {
                val lowerTag = tag.lowercase()
                if (lowerTag == "none" || lowerTag == "off" || lowerTag == "mute") {
                    result[msg.id] = LineSfxAssignment(
                        messageId = msg.id,
                        sfxId = null,
                        reason = "Script [sfx:none]",
                        isManual = false
                    )
                    return@forEachIndexed
                }
                val numIdx = lowerTag.removePrefix("sfx").toIntOrNull()
                val matched = when {
                    numIdx != null && numIdx in 1..sfxAssets.size -> sfxAssets[numIdx - 1]
                    else -> sfxAssets.firstOrNull { it.name.lowercase().contains(lowerTag) }
                        ?: sfxAssets.firstOrNull { it.category.name.lowercase().contains(lowerTag) }
                        ?: pickAsset(classifyTagName(lowerTag))
                }
                result[msg.id] = LineSfxAssignment(
                    messageId = msg.id,
                    sfxId = matched.id,
                    reason = "Script tag [sfx:$tag]",
                    isManual = false
                )
                lastPlacedIndex = index
                lastPlacedCategory = matched.category
                return@forEachIndexed
            }

            // 2. Analyze dialogue text, punctuation, & inline image cues
            val text = msg.text.orEmpty()
            val hasImg = msg.imageKey != null

            var dramaticScore = 0
            var comicalScore = 0
            var suspenseScore = 0
            val cueReasons = mutableListOf<String>()

            if (hasImg) {
                dramaticScore += 3
                comicalScore += 2
                cueReasons.add("Image reveal")
            }

            val dramaticHits = dramaticRegex.findAll(text).count()
            if (dramaticHits > 0) {
                dramaticScore += dramaticHits * 3
                cueReasons.add("Twist/Impact cue")
            }

            val comicalHits = comicalRegex.findAll(text).count()
            if (comicalHits > 0) {
                comicalScore += comicalHits * 3
                cueReasons.add("Reaction cue")
            }

            val suspenseHits = suspenseRegex.findAll(text).count()
            if (suspenseHits > 0) {
                suspenseScore += suspenseHits * 2
                cueReasons.add("Suspense cue")
            }

            if (text.contains("?!") || text.contains("!!") || text.count { it == '!' } >= 2) {
                comicalScore += 2
                dramaticScore += 1
                cueReasons.add("High emphasis")
            }

            val hasAllCapsWord = text.split(Regex("\\s+")).any { w ->
                val letters = w.filter { it.isLetter() }
                letters.length >= 3 && letters.all { it.isUpperCase() }
            }
            if (hasAllCapsWord) {
                comicalScore += 2
                dramaticScore += 1
                cueReasons.add("ALL CAPS")
            }

            val topScore = maxOf(dramaticScore, comicalScore, suspenseScore)
            if (topScore < 2) {
                result[msg.id] = LineSfxAssignment(
                    messageId = msg.id,
                    sfxId = null,
                    reason = "Mundane line (kept clean)",
                    isManual = false
                )
                return@forEachIndexed
            }

            val chosenCategory = when {
                dramaticScore >= comicalScore && dramaticScore >= suspenseScore -> SfxCategory.DRAMATIC_IMPACT
                suspenseScore > comicalScore && suspenseScore > dramaticScore -> SfxCategory.SUSPENSE_RISER
                else -> SfxCategory.COMICAL_SURPRISE
            }

            // Anti-spam cooldown: avoid back-to-back SFX unless image reveal or climax score >= 5 with new category
            val isBackToBack = (index - lastPlacedIndex) <= 1
            val allowClimaxOverride = hasImg || (topScore >= 5 && chosenCategory != lastPlacedCategory)
            if (isBackToBack && !allowClimaxOverride) {
                result[msg.id] = LineSfxAssignment(
                    messageId = msg.id,
                    sfxId = null,
                    reason = "Cooldown (prevents spam)",
                    isManual = false
                )
                return@forEachIndexed
            }

            val chosenAsset = pickAsset(chosenCategory)
            val reasonText = "Auto: ${cueReasons.take(2).joinToString(" + ")}"
            result[msg.id] = LineSfxAssignment(
                messageId = msg.id,
                sfxId = chosenAsset.id,
                reason = reasonText,
                isManual = false
            )
            lastPlacedIndex = index
            lastPlacedCategory = chosenAsset.category
        }

        return result
    }

    private fun classifyTagName(tag: String): SfxCategory {
        return when {
            tag.containsAny("boom", "impact", "hit", "bass", "dramatic") -> SfxCategory.DRAMATIC_IMPACT
            tag.containsAny("riser", "whoosh", "suspense", "reveal") -> SfxCategory.SUSPENSE_RISER
            else -> SfxCategory.COMICAL_SURPRISE
        }
    }

    fun generateBuiltInDemoSfxPack(): List<SfxAsset> {
        val sr = VoiceAudioProcessor.TARGET_SAMPLE_RATE
        return listOf(
            SfxAsset(
                id = "demo_sfx_boom",
                name = "dramatic_boom_impact.wav",
                category = SfxCategory.DRAMATIC_IMPACT,
                pcm = synthBoomImpact(sr)
            ),
            SfxAsset(
                id = "demo_sfx_riser",
                name = "suspense_riser_whoosh.wav",
                category = SfxCategory.SUSPENSE_RISER,
                pcm = synthSuspenseRiser(sr)
            ),
            SfxAsset(
                id = "demo_sfx_woah",
                name = "comedy_woah_reaction.wav",
                category = SfxCategory.COMICAL_SURPRISE,
                pcm = synthComedyWoah(sr)
            )
        )
    }

    private fun synthBoomImpact(sr: Int): ShortArray {
        val len = (sr * 0.65f).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / sr
            val freq = 145.0 * exp(-t * 6.5) + 34.0
            phase += 2.0 * PI * freq / sr
            val punch = sin(phase) * exp(-t * 4.2)
            val transient = if (t < 0.03) sin(t * 2.0 * PI * 320.0) * (1.0 - t / 0.03) * 0.45 else 0.0
            val sample = (punch * 0.85 + transient) * 0.82 * Short.MAX_VALUE
            out[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthSuspenseRiser(sr: Int): ShortArray {
        val len = (sr * 0.72f).toInt()
        val out = ShortArray(len)
        var phase1 = 0.0
        var phase2 = 0.0
        for (i in 0 until len) {
            val norm = i.toDouble() / len
            val freq = 180.0 + norm * norm * 880.0
            phase1 += 2.0 * PI * freq / sr
            phase2 += 2.0 * PI * (freq * 1.5) / sr
            val env = norm * (if (norm > 0.88) (1.0 - norm) / 0.12 else 1.0)
            val wave = (0.7 * sin(phase1) + 0.3 * sin(phase2)) * env * 0.62 * Short.MAX_VALUE
            out[i] = wave.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthComedyWoah(sr: Int): ShortArray {
        val len = (sr * 0.52f).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        var modPhase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / sr
            val norm = i.toDouble() / len
            modPhase += 2.0 * PI * 14.0 / sr
            val freq = (320.0 + 340.0 * sin(norm * PI)) + 28.0 * sin(modPhase)
            phase += 2.0 * PI * freq / sr
            val env = (t / 0.025).coerceAtMost(1.0) * (1.0 - norm * 0.65)
            val wave = (0.75 * sin(phase) + 0.25 * sin(phase * 2.0)) * env * 0.66 * Short.MAX_VALUE
            out[i] = wave.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
