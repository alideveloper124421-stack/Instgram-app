package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.model.ChatMessage
import com.example.model.Sender
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class SpeechSegment(
    val startSec: Float,
    val endSec: Float
)

class VoiceAudioProcessor(private val context: Context) {

    companion object {
        const val TARGET_SAMPLE_RATE = 44100
    }

    @Volatile
    private var activeTrack: AudioTrack? = null

    fun stopPlayback() {
        try {
            activeTrack?.pause()
            activeTrack?.flush()
            activeTrack?.stop()
        } catch (_: Throwable) {
        }
        try {
            activeTrack?.release()
        } catch (_: Throwable) {
        }
        activeTrack = null
    }

    fun playClip(pcm: ShortArray, startSec: Float, endSec: Float) {
        stopPlayback()
        val startIdx = (startSec * TARGET_SAMPLE_RATE).toInt().coerceIn(0, pcm.size)
        val endIdx = (endSec * TARGET_SAMPLE_RATE).toInt().coerceIn(startIdx, pcm.size)
        val count = endIdx - startIdx
        if (count <= 200) return

        val slice = pcm.copyOfRange(startIdx, endIdx)
        Thread {
            var track: AudioTrack? = null
            try {
                val byteCount = slice.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(TARGET_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                activeTrack = track
                track.write(slice, 0, slice.size)
                track.play()
                val sleepMs = ((slice.size.toLong() * 1000L) / TARGET_SAMPLE_RATE) + 60L
                Thread.sleep(sleepMs)
            } catch (_: Throwable) {
            } finally {
                if (activeTrack === track) activeTrack = null
                try {
                    track?.stop()
                } catch (_: Throwable) {
                }
                try {
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }.start()
    }

    fun playSfx(pcm: ShortArray, volume: Float = 0.85f) {
        if (pcm.size <= 200) return
        val scaled = ShortArray(pcm.size) { i ->
            (pcm[i] * volume).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        Thread {
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(TARGET_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(scaled.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(scaled, 0, scaled.size)
                track.play()
                val sleepMs = ((scaled.size.toLong() * 1000L) / TARGET_SAMPLE_RATE) + 60L
                Thread.sleep(sleepMs)
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                } catch (_: Throwable) {
                }
                try {
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }.start()
    }

    fun decodeUriToMono44kPcm(uri: Uri): ShortArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val rawSamples = ArrayList<Short>(sampleRate * 4)
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val readSize = extractor.readSampleData(inBuf, 0)
                        if (readSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, readSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val frameCount = shortBuf.remaining() / channelCount.coerceAtLeast(1)
                            for (f in 0 until frameCount) {
                                var sum = 0
                                for (c in 0 until channelCount.coerceAtLeast(1)) {
                                    sum += shortBuf.get().toInt()
                                }
                                rawSamples.add((sum / channelCount.coerceAtLeast(1)).toShort())
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (rawSamples.isEmpty()) return null
            val monoArr = ShortArray(rawSamples.size) { rawSamples[it] }
            return if (sampleRate == TARGET_SAMPLE_RATE) {
                monoArr
            } else {
                resampleLinear(monoArr, sampleRate, TARGET_SAMPLE_RATE)
            }
        } catch (_: Throwable) {
            return null
        } finally {
            try {
                codec?.stop()
            } catch (_: Throwable) {
            }
            try {
                codec?.release()
            } catch (_: Throwable) {
            }
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun resampleLinear(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate <= 0) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = max(1, (input.size / ratio).roundToInt())
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = floor(pos).toInt().coerceIn(0, input.lastIndex)
            val idx1 = min(input.lastIndex, idx0 + 1)
            val frac = pos - idx0
            val sample = input[idx0] * (1.0 - frac) + input[idx1] * frac
            out[i] = sample.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun extractSpeechSegments(
        pcm: ShortArray,
        targetCount: Int,
        minSilenceMs: Int
    ): List<SpeechSegment> {
        if (pcm.isEmpty()) return emptyList()
        val durationSec = pcm.size.toFloat() / TARGET_SAMPLE_RATE
        val hopSamples = (TARGET_SAMPLE_RATE * 0.02f).toInt().coerceAtLeast(1) // 20ms hop
        val numFrames = pcm.size / hopSamples
        if (numFrames <= 0) {
            return listOf(SpeechSegment(0f, durationSec))
        }

        val rms = FloatArray(numFrames)
        for (f in 0 until numFrames) {
            var sumSq = 0.0
            val base = f * hopSamples
            for (i in 0 until hopSamples) {
                val v = pcm[base + i] / 32768.0
                sumSq += v * v
            }
            rms[f] = sqrt(sumSq / hopSamples).toFloat()
        }

        val sorted = rms.sortedArray()
        val noiseFloor = sorted[(sorted.size * 0.15f).toInt().coerceIn(0, sorted.lastIndex)]
        val threshold = max(0.012f, noiseFloor * 3.0f)

        val active = BooleanArray(numFrames) { rms[it] >= threshold }

        val minGapFrames = max(2, (minSilenceMs / 20f).roundToInt())
        var gapStart = -1
        for (f in 0 until numFrames) {
            if (!active[f]) {
                if (gapStart == -1) gapStart = f
            } else {
                if (gapStart != -1 && (f - gapStart) < minGapFrames && gapStart > 0) {
                    for (k in gapStart until f) active[k] = true
                }
                gapStart = -1
            }
        }

        val padFrames = 4 // 80ms padding
        val segments = mutableListOf<SpeechSegment>()
        var segStart = -1
        for (f in 0 until numFrames) {
            if (active[f] && segStart == -1) {
                segStart = max(0, f - padFrames)
            } else if (!active[f] && segStart != -1) {
                val segEnd = min(numFrames - 1, f + padFrames)
                val startSec = (segStart * hopSamples).toFloat() / TARGET_SAMPLE_RATE
                val endSec = (segEnd * hopSamples).toFloat() / TARGET_SAMPLE_RATE
                if (endSec - startSec >= 0.16f) {
                    segments.add(SpeechSegment(startSec, endSec))
                }
                segStart = -1
            }
        }
        if (segStart != -1) {
            val startSec = (segStart * hopSamples).toFloat() / TARGET_SAMPLE_RATE
            if (durationSec - startSec >= 0.16f) {
                segments.add(SpeechSegment(startSec, durationSec))
            }
        }

        if (segments.isEmpty()) {
            segments.add(SpeechSegment(0f, durationSec))
        }

        // Merge closest-gap segments if more islands detected than script lines
        while (targetCount > 0 && segments.size > targetCount) {
            var bestIdx = 0
            var minGap = Float.MAX_VALUE
            for (i in 0 until segments.lastIndex) {
                val gap = segments[i + 1].startSec - segments[i].endSec
                if (gap < minGap) {
                    minGap = gap
                    bestIdx = i
                }
            }
            segments[bestIdx] = SpeechSegment(segments[bestIdx].startSec, segments[bestIdx + 1].endSec)
            segments.removeAt(bestIdx + 1)
        }

        // Split longest segment at RMS energy valley if fewer islands than script lines
        while (targetCount > 0 && segments.size < targetCount) {
            var longestIdx = 0
            var maxDur = -1f
            for (i in segments.indices) {
                val dur = segments[i].endSec - segments[i].startSec
                if (dur > maxDur) {
                    maxDur = dur
                    longestIdx = i
                }
            }
            val seg = segments[longestIdx]
            if (maxDur < 0.35f) break

            val startF = ((seg.startSec * TARGET_SAMPLE_RATE) / hopSamples).toInt().coerceIn(0, numFrames - 1)
            val endF = ((seg.endSec * TARGET_SAMPLE_RATE) / hopSamples).toInt().coerceIn(startF, numFrames - 1)
            val margin = max(2, ((endF - startF) * 0.25f).toInt())
            var valleyF = (startF + endF) / 2
            var minEnergy = Float.MAX_VALUE
            for (f in (startF + margin)..(endF - margin)) {
                if (rms[f] < minEnergy) {
                    minEnergy = rms[f]
                    valleyF = f
                }
            }
            val splitSec = (valleyF * hopSamples).toFloat() / TARGET_SAMPLE_RATE
            segments[longestIdx] = SpeechSegment(seg.startSec, splitSec)
            segments.add(longestIdx + 1, SpeechSegment(splitSec, seg.endSec))
        }

        return segments
    }

    fun textSimilarity(a: String?, b: String?): Float {
        val clean = { s: String? ->
            (s ?: "").lowercase().replace(Regex("[^a-z0-9\\s]"), "").trim()
        }
        val wa = clean(a).split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
        val wb = clean(b).split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
        if (wa.isEmpty() || wb.isEmpty()) return 0f
        val overlap = wa.count { wb.contains(it) }
        return overlap.toFloat() / max(wa.size, wb.size).toFloat()
    }

    fun generateDemoVoicePcm(sender: Sender, lines: List<ChatMessage>): ShortArray {
        val speakable = lines.filter { it.sender == sender && !it.text.isNullOrBlank() }
        if (speakable.isEmpty()) return ShortArray(0)

        val baseFreq = if (sender == Sender.PERSON1) 140.0 else 198.0
        val gapSec = 0.42
        val lineDurs = speakable.map { msg ->
            ((msg.text?.length ?: 10) * 0.045).coerceIn(0.75, 2.4)
        }
        val totalSec = lineDurs.sum() + gapSec * speakable.size + 0.2
        val totalSamples = (totalSec * TARGET_SAMPLE_RATE).toInt().coerceAtLeast(1)
        val out = ShortArray(totalSamples)

        var cursorSec = 0.12
        speakable.forEachIndexed { lineIdx, msg ->
            val dur = lineDurs[lineIdx]
            val words = msg.text.orEmpty().split(Regex("\\s+")).size.coerceAtLeast(1)
            val syllCount = max(2, (words * 1.4).roundToInt())
            val syllDur = dur / syllCount

            for (s in 0 until syllCount) {
                val stSec = cursorSec + s * syllDur
                val startSample = (stSec * TARGET_SAMPLE_RATE).toInt()
                val lenSamples = ((syllDur * 0.88) * TARGET_SAMPLE_RATE).toInt()
                val freq = baseFreq * (1.0 + 0.14 * sin(s * 1.7 + lineIdx))
                val formantFreq = if (sender == Sender.PERSON1) freq * 3.8 else freq * 4.2

                var phase1 = 0.0
                var phase2 = 0.0
                for (i in 0 until lenSamples) {
                    val targetIdx = startSample + i
                    if (targetIdx !in out.indices) break
                    val t = i.toDouble() / TARGET_SAMPLE_RATE
                    val norm = i.toDouble() / lenSamples.coerceAtLeast(1)
                    phase1 += 2.0 * PI * freq / TARGET_SAMPLE_RATE
                    phase2 += 2.0 * PI * formantFreq / TARGET_SAMPLE_RATE
                    val env = (t / 0.02).coerceAtMost(1.0) * (1.0 - norm * 0.85)
                    val sample = (0.65 * sin(phase1) + 0.35 * sin(phase2)) * env * 0.38 * Short.MAX_VALUE
                    val mixed = out[targetIdx].toInt() + sample.toInt()
                    out[targetIdx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }
            cursorSec += dur + gapSec
        }
        return out
    }
}
