package com.example.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.model.BackgroundVideoInfo
import com.example.model.GameplayCutMode
import com.example.model.TimelinePlan
import kotlin.math.max
import kotlin.math.min

class BackgroundVideoProcessor(private val context: Context) {

    fun inspectAndExtractStrip(uri: Uri, stripFrameCount: Int = 24): BackgroundVideoInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 5000L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.coerceAtLeast(1) ?: 1080
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.coerceAtLeast(1) ?: 1920
            val displayName = queryDisplayName(uri) ?: "background_video.mp4"

            val frames = mutableListOf<Bitmap>()
            val count = stripFrameCount.coerceIn(6, 32)
            for (i in 0 until count) {
                val frac = i.toFloat() / count.toFloat()
                val timeUs = ((durMs * frac) * 1000L).toLong().coerceIn(0L, durMs * 1000L)
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        540,
                        960
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (raw != null) {
                    frames.add(scaleDownIfNeeded(raw, 720))
                }
            }

            BackgroundVideoInfo(
                uri = uri,
                displayName = displayName,
                durationMs = durMs,
                width = w,
                height = h,
                previewStrip = frames
            )
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun getPreviewFrameAtTime(
        info: BackgroundVideoInfo,
        timeMs: Long,
        plan: TimelinePlan,
        cutMode: GameplayCutMode
    ): Bitmap? {
        val strip = info.previewStrip
        if (strip.isEmpty() || info.durationMs <= 0L) return null
        val sourceTimeMs = computeSourceTimeMs(timeMs, plan, cutMode, info.durationMs)
        val frac = (sourceTimeMs.toFloat() / info.durationMs.toFloat()).coerceIn(0f, 0.999f)
        val idx = (frac * strip.size).toInt().coerceIn(0, strip.lastIndex)
        return strip[idx]
    }

    fun computeSourceTimeMs(
        timelineTimeMs: Long,
        plan: TimelinePlan,
        cutMode: GameplayCutMode,
        videoDurationMs: Long
    ): Long {
        val safeDur = videoDurationMs.coerceAtLeast(500L)
        if (cutMode == GameplayCutMode.CONTINUOUS_LOOP) {
            return timelineTimeMs.coerceAtLeast(0L) % safeDur
        }

        val (cutIndex, segmentStartTimelineMs) = computeCutState(timelineTimeMs, plan, cutMode)
        val localElapsed = (timelineTimeMs - segmentStartTimelineMs).coerceAtLeast(0L)
        val segmentJumpMs = max(2500L, safeDur / 8L)
        return (cutIndex * segmentJumpMs + localElapsed) % safeDur
    }

    fun computeCutState(
        timelineTimeMs: Long,
        plan: TimelinePlan,
        cutMode: GameplayCutMode
    ): Pair<Int, Long> {
        if (cutMode == GameplayCutMode.CONTINUOUS_LOOP) return 0 to 0L
        if (cutMode == GameplayCutMode.TIMED_SEGMENTS) {
            val segDur = 3500L
            val idx = (timelineTimeMs.coerceAtLeast(0L) / segDur).toInt()
            return idx to (idx * segDur)
        }

        val appeared = plan.events.filter { timelineTimeMs >= it.appearMs }
        if (appeared.isEmpty()) return 0 to 0L

        return when (cutMode) {
            GameplayCutMode.EVERY_LINE -> {
                val idx = appeared.lastIndex
                idx to appeared[idx].appearMs
            }
            GameplayCutMode.EVERY_TWO_LINES -> {
                val idx = appeared.lastIndex / 2
                val segEventIdx = idx * 2
                idx to appeared[segEventIdx].appearMs
            }
            GameplayCutMode.SPEAKER_TURN -> {
                var cuts = 0
                var segStartMs = appeared[0].appearMs
                for (i in 1 until appeared.size) {
                    if (appeared[i].message.sender != appeared[i - 1].message.sender) {
                        cuts++
                        segStartMs = appeared[i].appearMs
                    }
                }
                cuts to segStartMs
            }
            else -> 0 to 0L
        }
    }

    fun openExportSampler(uri: Uri, targetW: Int = 1080, targetH: Int = 1920): ExportVideoSampler {
        return ExportVideoSampler(context, uri, targetW, targetH)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bmp.width, bmp.height)
        if (largest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / largest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            bmp,
            max(1, (bmp.width * ratio).toInt()),
            max(1, (bmp.height * ratio).toInt()),
            true
        )
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }
}

class ExportVideoSampler(
    context: Context,
    uri: Uri,
    private val targetW: Int,
    private val targetH: Int
) {
    private val retriever = MediaMetadataRetriever()
    val durationMs: Long
    private var lastBucketMs: Long = -1L
    private var lastBitmap: Bitmap? = null

    init {
        var dur = 5000L
        try {
            retriever.setDataSource(context, uri)
            dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 5000L
        } catch (_: Throwable) {
        }
        durationMs = dur
    }

    fun getFrameAtSourceMs(sourceMs: Long): Bitmap? {
        // Quantize video sampling to ~15fps (66ms buckets) while DM overlay renders smoothly at 60fps
        val bucketMs = (sourceMs / 66L) * 66L
        if (bucketMs == lastBucketMs && lastBitmap != null) {
            return lastBitmap
        }
        val timeUs = (bucketMs * 1000L).coerceIn(0L, durationMs * 1000L)
        val bmp = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    targetW,
                    targetH
                )
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
            }
        } catch (_: Throwable) {
            null
        }
        if (bmp != null) {
            lastBitmap?.let { if (it !== bmp && !it.isRecycled) it.recycle() }
            lastBitmap = bmp
            lastBucketMs = bucketMs
        }
        return lastBitmap
    }

    fun release() {
        lastBitmap?.let { if (!it.isRecycled) it.recycle() }
        lastBitmap = null
        try {
            retriever.release()
        } catch (_: Throwable) {
        }
    }
}
