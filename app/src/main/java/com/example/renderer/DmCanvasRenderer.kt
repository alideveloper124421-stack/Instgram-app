package com.example.renderer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.BackgroundMode
import com.example.model.ChatMessage
import com.example.model.GameplayCutMode
import com.example.model.Sender
import com.example.model.TimelineEvent
import com.example.model.TimelinePlan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class DmCanvasRenderer(context: Context) {

    companion object {
        const val REF_WIDTH = 1080f
        const val REF_HEIGHT = 1920f

        private const val HORIZ_MARGIN = 64f
        private const val AVATAR_SIZE = 82f
        private const val AVATAR_GAP = 22f
        private const val PERSON2_BUBBLE_LEFT = HORIZ_MARGIN + AVATAR_SIZE + AVATAR_GAP
        private const val PERSON1_BUBBLE_RIGHT = REF_WIDTH - HORIZ_MARGIN

        // Upper-middle safe chat zone leaving bottom space for gameplay overlays
        private const val VIEWPORT_TOP = 240f
        private const val VIEWPORT_BOTTOM = 1240f
        private const val VIEWPORT_HEIGHT = VIEWPORT_BOTTOM - VIEWPORT_TOP

        private const val MAX_BUBBLE_WIDTH_P1 = 680f
        private const val MAX_BUBBLE_WIDTH_P2 = 640f
        private const val BUBBLE_PAD_H = 38f
        private const val BUBBLE_PAD_V = 26f
        private const val IMAGE_CORNER_RADIUS = 38f
        private const val PILL_RADIUS = 48f
        private const val TIGHT_RADIUS = 12f
        private const val SAME_SENDER_GAP = 10f
        private const val DIFF_SENDER_GAP = 28f

        private const val POP_ANIM_MS = 280f
        private const val SCROLL_ANIM_MS = 260f
    }

    private val interTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 44f
        typeface = interTypeface
    }

    private val missingLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(160, 174, 192)
        textSize = 30f
        typeface = interTypeface
        textAlign = Paint.Align.CENTER
    }

    private val p1BubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 149, 246) // #0095F6
        style = Paint.Style.FILL
    }

    private val p2BubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(38, 38, 38) // #262626
        style = Paint.Style.FILL
    }

    private val mediaPlaceholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(28, 32, 42)
        style = Paint.Style.FILL
    }

    private val mediaBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(42, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val avatarFallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, AVATAR_SIZE, AVATAR_SIZE,
            Color.rgb(88, 101, 242),
            Color.rgb(225, 48, 108),
            Shader.TileMode.CLAMP
        )
    }

    private val avatarInitialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
        typeface = Typeface.create(interTypeface, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(212, 212, 216)
        style = Paint.Style.FILL
    }

    private val guideStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(85, 56, 189, 248)
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val guideLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(155, 56, 189, 248)
        textSize = 28f
        typeface = Typeface.create(interTypeface, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private val topFadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        shader = LinearGradient(
            0f, VIEWPORT_TOP,
            0f, VIEWPORT_TOP + 96f,
            Color.argb(255, 0, 0, 0),
            Color.argb(0, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
    }

    private data class MeasuredItem(
        val event: TimelineEvent,
        val width: Float,
        val height: Float,
        val textLayout: StaticLayout?,
        val imageDrawWidth: Float,
        val imageDrawHeight: Float,
        val hasImageTag: Boolean,
        val isImageOnly: Boolean
    )

    private fun measureMessage(
        event: TimelineEvent,
        images: Map<String, Bitmap>
    ): MeasuredItem {
        val msg = event.message
        val maxBubbleW = if (msg.sender == Sender.PERSON1) MAX_BUBBLE_WIDTH_P1 else MAX_BUBBLE_WIDTH_P2
        val imgBitmap = msg.imageKey?.let { images[it] }
        val hasImg = msg.imageKey != null
        val text = msg.text

        if (hasImg && text.isNullOrEmpty()) {
            // Standalone rounded media frame
            val targetW = 540f
            val targetH = if (imgBitmap != null) {
                val aspect = imgBitmap.height.toFloat() / imgBitmap.width.toFloat().coerceAtLeast(1f)
                (targetW * aspect).coerceIn(260f, 580f)
            } else {
                360f
            }
            return MeasuredItem(
                event = event,
                width = targetW,
                height = targetH,
                textLayout = null,
                imageDrawWidth = targetW,
                imageDrawHeight = targetH,
                hasImageTag = true,
                isImageOnly = true
            )
        }

        val maxInnerTextW = (maxBubbleW - BUBBLE_PAD_H * 2f).toInt().coerceAtLeast(100)
        val layout = if (!text.isNullOrEmpty()) {
            val naturalW = textPaint.measureText(text)
            val layoutW = if (hasImg) {
                maxInnerTextW
            } else {
                min(maxInnerTextW.toFloat(), kotlin.math.ceil(naturalW.toDouble()).toFloat() + 4f)
                    .toInt()
                    .coerceAtLeast(1)
            }
            StaticLayout.Builder
                .obtain(text, 0, text.length, textPaint, layoutW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1f)
                .setIncludePad(false)
                .build()
        } else {
            null
        }

        val textMaxLineW = if (layout != null) {
            var maxLine = 0f
            for (i in 0 until layout.lineCount) {
                maxLine = max(maxLine, layout.getLineWidth(i))
            }
            maxLine
        } else {
            0f
        }

        val imgDrawW = if (hasImg) 500f else 0f
        val imgDrawH = if (hasImg) {
            if (imgBitmap != null) {
                val aspect = imgBitmap.height.toFloat() / imgBitmap.width.toFloat().coerceAtLeast(1f)
                (imgDrawW * aspect).coerceIn(220f, 480f)
            } else {
                300f
            }
        } else {
            0f
        }

        val innerW = max(textMaxLineW, imgDrawW)
        val bubbleW = if (hasImg) {
            max(innerW + 24f, BUBBLE_PAD_H * 2f + textMaxLineW).coerceAtMost(maxBubbleW)
        } else {
            (innerW + BUBBLE_PAD_H * 2f).coerceAtLeast(96f).coerceAtMost(maxBubbleW)
        }

        val textH = layout?.height?.toFloat() ?: 0f
        val bubbleH = if (hasImg) {
            val imgTopPad = 12f
            val gapAfterImg = if (layout != null) 20f else 12f
            val bottomPad = if (layout != null) BUBBLE_PAD_V else 12f
            imgTopPad + imgDrawH + gapAfterImg + textH + bottomPad
        } else {
            BUBBLE_PAD_V * 2f + textH
        }

        return MeasuredItem(
            event = event,
            width = bubbleW,
            height = bubbleH,
            textLayout = layout,
            imageDrawWidth = if (hasImg) bubbleW - 24f else 0f,
            imageDrawHeight = imgDrawH,
            hasImageTag = hasImg,
            isImageOnly = false
        )
    }

    fun renderFrame(
        canvas: Canvas,
        outputWidth: Int,
        outputHeight: Int,
        timeMs: Long,
        plan: TimelinePlan,
        backgroundMode: BackgroundMode,
        avatarBitmap: Bitmap?,
        images: Map<String, Bitmap>,
        showSafeZoneGuide: Boolean = false,
        gameplayCutMode: GameplayCutMode = GameplayCutMode.SPEAKER_TURN,
        backgroundVideoFrame: Bitmap? = null
    ) {
        // Clear or fill background
        when (backgroundMode) {
            BackgroundMode.PURE_BLACK -> canvas.drawColor(Color.BLACK)
            BackgroundMode.CHROMA_GREEN -> canvas.drawColor(Color.rgb(0, 255, 0))
            BackgroundMode.TRANSPARENT -> canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            BackgroundMode.GAMEPLAY_CUTS -> canvas.drawColor(Color.rgb(12, 18, 32))
        }

        canvas.save()
        val scaleX = outputWidth.toFloat() / REF_WIDTH
        val scaleY = outputHeight.toFloat() / REF_HEIGHT
        canvas.scale(scaleX, scaleY)

        if (backgroundMode == BackgroundMode.GAMEPLAY_CUTS) {
            if (backgroundVideoFrame != null && !backgroundVideoFrame.isRecycled) {
                drawCenterCroppedVideoFrame(canvas, backgroundVideoFrame)
            } else {
                drawGameplayCutsBackground(canvas, timeMs, plan, gameplayCutMode)
            }
        }

        if (showSafeZoneGuide) {
            val guideRect = RectF(44f, VIEWPORT_TOP - 24f, REF_WIDTH - 44f, VIEWPORT_BOTTOM + 24f)
            canvas.drawRoundRect(guideRect, 28f, 28f, guideStrokePaint)
            canvas.drawText(
                "DM CHAT OVERLAY ZONE (GAMEPLAY SAFE BELOW)",
                REF_WIDTH / 2f,
                VIEWPORT_BOTTOM + 72f,
                guideLabelPaint
            )
        }

        if (plan.events.isEmpty()) {
            canvas.restore()
            return
        }

        // Collect all appeared messages and active typing indicator at timeMs
        val appearedEvents = plan.events.filter { timeMs >= it.appearMs }
        val activeTypingEvent = plan.events.firstOrNull {
            it.typingStartMs != null && timeMs >= it.typingStartMs && timeMs < it.appearMs
        }

        val measuredAppeared = appearedEvents.map { measureMessage(it, images) }

        val typingWidth = 176f
        val typingHeight = 84f

        // Compute stack height & smooth deterministic scroll
        val itemTops = mutableListOf<Float>()
        var yCursor = 0f
        measuredAppeared.forEachIndexed { idx, item ->
            if (idx > 0) {
                val prevSender = measuredAppeared[idx - 1].event.message.sender
                yCursor += if (prevSender == item.event.message.sender) SAME_SENDER_GAP else DIFF_SENDER_GAP
            }
            itemTops.add(yCursor)
            yCursor += item.height
        }

        var typingTop = 0f
        var totalHeight = yCursor
        if (activeTypingEvent != null) {
            if (measuredAppeared.isNotEmpty()) {
                val prevSender = measuredAppeared.last().event.message.sender
                yCursor += if (prevSender == Sender.PERSON2) SAME_SENDER_GAP else DIFF_SENDER_GAP
            }
            typingTop = yCursor
            totalHeight = yCursor + typingHeight
        }

        // Compute smooth deterministic scroll offset so newest items stay cleanly inside viewport
        val currentScroll = computeDeterministicScroll(
            measuredAppeared = measuredAppeared,
            itemTops = itemTops,
            activeTypingEvent = activeTypingEvent,
            typingTotalHeight = totalHeight,
            timeMs = timeMs
        )

        // Vertically anchor chat in the upper-middle zone while content is shorter than viewport
        val baseOriginY = if (totalHeight <= VIEWPORT_HEIGHT) {
            VIEWPORT_TOP + (VIEWPORT_HEIGHT - totalHeight) * 0.42f
        } else {
            VIEWPORT_TOP - currentScroll
        }

        // Clip & apply top-edge fade mask inside a layer so transparent backgrounds stay crisp
        val layerId = canvas.saveLayer(0f, VIEWPORT_TOP - 20f, REF_WIDTH, VIEWPORT_BOTTOM + 20f, null)

        measuredAppeared.forEachIndexed { idx, item ->
            val msg = item.event.message
            val topY = baseOriginY + itemTops[idx]
            val bottomY = topY + item.height
            if (bottomY < VIEWPORT_TOP - 40f || topY > VIEWPORT_BOTTOM + 40f) {
                return@forEachIndexed
            }

            val prevSame = idx > 0 && measuredAppeared[idx - 1].event.message.sender == msg.sender
            val nextSame = idx < measuredAppeared.lastIndex &&
                measuredAppeared[idx + 1].event.message.sender == msg.sender ||
                (idx == measuredAppeared.lastIndex && activeTypingEvent != null && msg.sender == Sender.PERSON2)

            val animElapsed = (timeMs - item.event.appearMs).toFloat()
            val animT = (animElapsed / POP_ANIM_MS).coerceIn(0f, 1f)
            val springScale = if (animT >= 1f) 1f else {
                1f - exp(-7.5f * animT) * cos(11.5f * animT) * 0.26f
            }
            val alpha = (animT / 0.4f).coerceIn(0f, 1f)

            val leftX = if (msg.sender == Sender.PERSON1) {
                PERSON1_BUBBLE_RIGHT - item.width
            } else {
                PERSON2_BUBBLE_LEFT
            }
            val rect = RectF(leftX, topY, leftX + item.width, bottomY)

            val pivotX = if (msg.sender == Sender.PERSON1) rect.right else rect.left
            val pivotY = rect.bottom

            canvas.save()
            canvas.scale(springScale, springScale, pivotX, pivotY)

            drawMessageBubble(
                canvas = canvas,
                rect = rect,
                item = item,
                prevSameSender = prevSame,
                nextSameSender = nextSame,
                alpha = alpha,
                images = images
            )
            canvas.restore()

            // Draw Person 2 avatar beside the last consecutive Person 2 message
            if (msg.sender == Sender.PERSON2 && !nextSame) {
                drawAvatar(
                    canvas = canvas,
                    left = HORIZ_MARGIN,
                    bottom = rect.bottom,
                    avatarBitmap = avatarBitmap,
                    alpha = alpha
                )
            }
        }

        // Draw animated 3-dot Instagram typing indicator before Person 2's bubble
        if (activeTypingEvent != null && activeTypingEvent.typingStartMs != null) {
            val topY = baseOriginY + typingTop
            val rect = RectF(
                PERSON2_BUBBLE_LEFT,
                topY,
                PERSON2_BUBBLE_LEFT + typingWidth,
                topY + typingHeight
            )
            val typingElapsed = (timeMs - activeTypingEvent.typingStartMs).toFloat()
            val typingPop = (typingElapsed / 180f).coerceIn(0f, 1f)
            val typingScale = 0.8f + 0.2f * typingPop

            canvas.save()
            canvas.scale(typingScale, typingScale, rect.left, rect.bottom)
            drawTypingIndicator(canvas, rect, timeMs, typingPop)
            canvas.restore()

            drawAvatar(
                canvas = canvas,
                left = HORIZ_MARGIN,
                bottom = rect.bottom,
                avatarBitmap = avatarBitmap,
                alpha = typingPop
            )
        }

        // Soft top-edge fade only when scrolling
        if (totalHeight > VIEWPORT_HEIGHT && currentScroll > 4f) {
            canvas.drawRect(0f, VIEWPORT_TOP, REF_WIDTH, VIEWPORT_TOP + 96f, topFadePaint)
        }

        canvas.restoreToCount(layerId)
        canvas.restore()
    }

    private fun computeDeterministicScroll(
        measuredAppeared: List<MeasuredItem>,
        itemTops: List<Float>,
        activeTypingEvent: TimelineEvent?,
        typingTotalHeight: Float,
        timeMs: Long
    ): Float {
        if (measuredAppeared.isEmpty()) return 0f

        var prevTargetScroll = 0f
        for (i in measuredAppeared.indices) {
            val itemEnd = itemTops[i] + measuredAppeared[i].height
            val targetForThis = max(0f, itemEnd - VIEWPORT_HEIGHT)
            val isLastAppeared = (i == measuredAppeared.lastIndex && activeTypingEvent == null)
            if (isLastAppeared) {
                val elapsed = (timeMs - measuredAppeared[i].event.appearMs).toFloat()
                val t = (elapsed / SCROLL_ANIM_MS).coerceIn(0f, 1f)
                val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                return prevTargetScroll + (targetForThis - prevTargetScroll) * eased
            }
            prevTargetScroll = targetForThis
        }

        if (activeTypingEvent != null && activeTypingEvent.typingStartMs != null) {
            val targetForTyping = max(0f, typingTotalHeight - VIEWPORT_HEIGHT)
            val elapsed = (timeMs - activeTypingEvent.typingStartMs).toFloat()
            val t = (elapsed / SCROLL_ANIM_MS).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)
            return prevTargetScroll + (targetForTyping - prevTargetScroll) * eased
        }

        return prevTargetScroll
    }

    private fun drawMessageBubble(
        canvas: Canvas,
        rect: RectF,
        item: MeasuredItem,
        prevSameSender: Boolean,
        nextSameSender: Boolean,
        alpha: Float,
        images: Map<String, Bitmap>
    ) {
        val alphaInt = (alpha * 255f).toInt().coerceIn(0, 255)
        val msg = item.event.message

        if (item.isImageOnly) {
            drawRoundedMedia(
                canvas = canvas,
                rect = rect,
                cornerRadius = IMAGE_CORNER_RADIUS,
                bitmap = msg.imageKey?.let { images[it] },
                imageKey = msg.imageKey ?: "img",
                alphaInt = alphaInt
            )
            return
        }

        val isP1 = msg.sender == Sender.PERSON1
        val tl = if (!isP1 && prevSameSender) TIGHT_RADIUS else PILL_RADIUS
        val bl = if (!isP1 && nextSameSender) TIGHT_RADIUS else PILL_RADIUS
        val tr = if (isP1 && prevSameSender) TIGHT_RADIUS else PILL_RADIUS
        val br = if (isP1 && nextSameSender) TIGHT_RADIUS else PILL_RADIUS

        val path = Path().apply {
            addRoundRect(
                rect,
                floatArrayOf(tl, tl, tr, tr, br, br, bl, bl),
                Path.Direction.CW
            )
        }

        val bubblePaint = if (isP1) p1BubblePaint else p2BubblePaint
        val oldBubbleAlpha = bubblePaint.alpha
        bubblePaint.alpha = alphaInt
        canvas.drawPath(path, bubblePaint)
        bubblePaint.alpha = oldBubbleAlpha

        var contentY = rect.top
        if (item.hasImageTag) {
            val imgPad = 12f
            val imgRect = RectF(
                rect.left + imgPad,
                rect.top + imgPad,
                rect.right - imgPad,
                rect.top + imgPad + item.imageDrawHeight
            )
            drawRoundedMedia(
                canvas = canvas,
                rect = imgRect,
                cornerRadius = 36f,
                bitmap = msg.imageKey?.let { images[it] },
                imageKey = msg.imageKey ?: "img",
                alphaInt = alphaInt
            )
            contentY = imgRect.bottom + 20f
        } else {
            contentY += BUBBLE_PAD_V
        }

        val layout = item.textLayout
        if (layout != null) {
            val oldTextAlpha = textPaint.alpha
            textPaint.alpha = alphaInt
            canvas.save()
            canvas.translate(rect.left + BUBBLE_PAD_H, contentY)
            layout.draw(canvas)
            canvas.restore()
            textPaint.alpha = oldTextAlpha
        }
    }

    private fun drawRoundedMedia(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        bitmap: Bitmap?,
        imageKey: String,
        alphaInt: Int
    ) {
        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        if (bitmap != null) {
            // Center-crop scale inside target rect
            val scale = max(
                rect.width() / bitmap.width.toFloat().coerceAtLeast(1f),
                rect.height() / bitmap.height.toFloat().coerceAtLeast(1f)
            )
            val drawnW = bitmap.width * scale
            val drawnH = bitmap.height * scale
            val dx = rect.left + (rect.width() - drawnW) / 2f
            val dy = rect.top + (rect.height() - drawnH) / 2f
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            imagePaint.alpha = alphaInt
            canvas.drawBitmap(bitmap, matrix, imagePaint)
        } else {
            mediaPlaceholderPaint.alpha = alphaInt
            canvas.drawRect(rect, mediaPlaceholderPaint)
            missingLabelPaint.alpha = alphaInt
            canvas.drawText(
                "Add [$imageKey] below",
                rect.centerX(),
                rect.centerY() + 10f,
                missingLabelPaint
            )
        }
        canvas.restore()

        mediaBorderPaint.alpha = (alphaInt * 0.25f).toInt()
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, mediaBorderPaint)
    }

    private fun drawAvatar(
        canvas: Canvas,
        left: Float,
        bottom: Float,
        avatarBitmap: Bitmap?,
        alpha: Float
    ) {
        val alphaInt = (alpha * 255f).toInt().coerceIn(0, 255)
        val top = bottom - AVATAR_SIZE
        val cx = left + AVATAR_SIZE / 2f
        val cy = top + AVATAR_SIZE / 2f
        val r = AVATAR_SIZE / 2f

        if (avatarBitmap != null) {
            val scale = max(
                AVATAR_SIZE / avatarBitmap.width.toFloat().coerceAtLeast(1f),
                AVATAR_SIZE / avatarBitmap.height.toFloat().coerceAtLeast(1f)
            )
            val drawnW = avatarBitmap.width * scale
            val drawnH = avatarBitmap.height * scale
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(left + (AVATAR_SIZE - drawnW) / 2f, top + (AVATAR_SIZE - drawnH) / 2f)
            }
            val shader = BitmapShader(avatarBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(matrix)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
                this.alpha = alphaInt
            }
            canvas.drawCircle(cx, cy, r, p)
        } else {
            canvas.save()
            canvas.translate(left, top)
            avatarFallbackPaint.alpha = alphaInt
            canvas.drawCircle(r, r, r, avatarFallbackPaint)
            avatarInitialPaint.alpha = alphaInt
            canvas.drawText("P2", r, r + 12f, avatarInitialPaint)
            canvas.restore()
        }
    }

    private fun drawTypingIndicator(
        canvas: Canvas,
        rect: RectF,
        timeMs: Long,
        alpha: Float
    ) {
        val alphaInt = (alpha * 255f).toInt().coerceIn(0, 255)
        val oldAlpha = p2BubblePaint.alpha
        p2BubblePaint.alpha = alphaInt
        canvas.drawRoundRect(rect, PILL_RADIUS, PILL_RADIUS, p2BubblePaint)
        p2BubblePaint.alpha = oldAlpha

        val dotSpacing = 34f
        val startX = rect.centerX() - dotSpacing
        val baseY = rect.centerY()
        val phaseBase = (timeMs % 900L) / 900f * (2f * PI.toFloat())

        for (i in 0 until 3) {
            val phase = phaseBase - i * 0.9f
            val bounce = sin(phase).coerceAtLeast(0f)
            val cy = baseY - bounce * 10f
            val dotAlpha = ((0.45f + 0.55f * bounce) * alphaInt).toInt().coerceIn(0, 255)
            dotPaint.alpha = dotAlpha
            canvas.drawCircle(startX + i * dotSpacing, cy, 10f, dotPaint)
        }
    }

    private fun drawCenterCroppedVideoFrame(canvas: Canvas, frame: Bitmap) {
        val fw = frame.width.toFloat().coerceAtLeast(1f)
        val fh = frame.height.toFloat().coerceAtLeast(1f)
        val scale = max(REF_WIDTH / fw, REF_HEIGHT / fh)
        val dw = fw * scale
        val dh = fh * scale
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate((REF_WIDTH - dw) / 2f, (REF_HEIGHT - dh) / 2f)
        }
        imagePaint.alpha = 255
        canvas.drawBitmap(frame, matrix, imagePaint)

        val vigPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, REF_HEIGHT,
                intArrayOf(Color.argb(120, 0, 0, 0), Color.argb(65, 0, 0, 0), Color.argb(20, 0, 0, 0)),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, REF_WIDTH, REF_HEIGHT, vigPaint)
    }

    private fun drawGameplayCutsBackground(
        canvas: Canvas,
        timeMs: Long,
        plan: TimelinePlan,
        cutMode: GameplayCutMode
    ) {
        val appeared = plan.events.filter { timeMs >= it.appearMs }
        val cutIndex = when {
            cutMode == GameplayCutMode.CONTINUOUS_LOOP -> 0
            cutMode == GameplayCutMode.TIMED_SEGMENTS -> (timeMs.coerceAtLeast(0L) / 3500L).toInt()
            appeared.isEmpty() -> 0
            cutMode == GameplayCutMode.EVERY_LINE -> appeared.size - 1
            cutMode == GameplayCutMode.EVERY_TWO_LINES -> (appeared.size - 1) / 2
            else -> {
                var cuts = 0
                for (i in 1 until appeared.size) {
                    if (appeared[i].message.sender != appeared[i - 1].message.sender) cuts++
                }
                cuts
            }
        }

        val palettes = arrayOf(
            intArrayOf(Color.rgb(15, 23, 42), Color.rgb(30, 58, 138), Color.rgb(2, 132, 199)),
            intArrayOf(Color.rgb(30, 27, 75), Color.rgb(109, 40, 217), Color.rgb(219, 39, 119)),
            intArrayOf(Color.rgb(6, 78, 59), Color.rgb(4, 120, 87), Color.rgb(14, 165, 233))
        )
        val pal = palettes[cutIndex % palettes.size]
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, REF_HEIGHT,
                pal,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, REF_WIDTH, REF_HEIGHT, bgPaint)

        // Dynamic parkour horizon lines & blocks in lower gameplay half
        val scrollPhase = ((timeMs * 0.22f) + cutIndex * 240f) % 180f
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(35, 255, 255, 255)
            strokeWidth = 2.5f
        }
        var y = 1280f
        while (y < REF_HEIGHT) {
            val lineY = y + (scrollPhase % 60f)
            canvas.drawLine(0f, lineY, REF_WIDTH, lineY, gridPaint)
            y += 60f
        }

        val blockPaintA = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 56, 189, 248) }
        val blockPaintB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 52, 211, 153) }
        for (b in 0 until 4) {
            val bx = 120f + ((b * 230f + cutIndex * 95f) % 680f)
            val by = 1330f + ((b * 135f + scrollPhase * 1.4f) % 470f)
            val rect = RectF(bx, by, bx + 175f, by + 56f)
            canvas.drawRoundRect(rect, 14f, 14f, if (b % 2 == 0) blockPaintA else blockPaintB)
        }

        // Top readability vignette behind DM overlay
        val vigPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, REF_HEIGHT,
                intArrayOf(Color.argb(135, 0, 0, 0), Color.argb(70, 0, 0, 0), Color.argb(25, 0, 0, 0)),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, REF_WIDTH, REF_HEIGHT, vigPaint)
    }
}
