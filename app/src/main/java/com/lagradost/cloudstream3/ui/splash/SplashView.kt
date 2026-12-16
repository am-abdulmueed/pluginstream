package com.lagradost.cloudstream3.ui.splash

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import androidx.core.content.res.ResourcesCompat
import com.lagradost.cloudstream3.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Launch animation drawn over the app while it builds its first screen.
 *
 * The same storyboard as the cloud3 splash, drawn with a native [Canvas]
 * instead of Compose so it fits PluginStream's XML/ViewBinding stack: sharp at
 * any density, and the soundtrack comes from res/raw. Tap skips; sound
 * respects silent/priority ringer modes.
 */
class SplashView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onDone: (() -> Unit)? = null

    private val wordPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val letterX = FloatArray(SplashTimeline.WORD_LETTERS)
    private val baseline: Float

    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gradientPaint = Paint()

    private val smile = Path().apply {
        moveTo(134f, 720f)
        cubicTo(268f, 833f, 450f, 836f, 568f, 712f)
        cubicTo(587f, 692f, 601f, 682f, 614f, 678f)
    }
    private val smileMeasure = PathMeasure().apply { setPath(smile, false) }
    private val smileSegment = Path()

    private val particles: List<Particle>

    private var progress = 0f
    private var finished = false

    /** Extra shrink applied to the wordmark so it keeps its authored width ratio on tall screens. */
    private var wordScale = 1f

    private val choreographer = Choreographer.getInstance()
    private var startNanos = 0L
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (startNanos == 0L) startNanos = frameTimeNanos
            progress = ((frameTimeNanos - startNanos) / 1_000_000_000f / SplashTimeline.DISPLAY_SECONDS)
                .coerceIn(0f, 1f)
            invalidate()
            if (progress < 1f) {
                choreographer.postFrameCallback(this)
            } else {
                finish()
            }
        }
    }

    private var audio: SplashAudio? = null

    init {
        gradientPaint.isAntiAlias = true
        wordPaint.typeface = ResourcesCompat.getFont(context, R.font.productsans_bold)
        wordPaint.textSize = WORD_TEXT_SIZE
        wordPaint.style = Paint.Style.FILL
        wordPaint.textScaleX = 1f
        // The preview was scaled to a fixed width; textScaleX does that horizontally.
        wordPaint.textScaleX = WORD_WIDTH / wordPaint.measureText(WORD_TEXT)
        for (i in 0 until SplashTimeline.WORD_LETTERS) {
            letterX[i] = wordPaint.measureText(WORD_TEXT.substring(0, i))
        }
        val bounds = Rect()
        wordPaint.getTextBounds(WORD_TEXT, 0, WORD_TEXT.length, bounds)
        baseline = WORD_TOP + WORD_INK_TOP - bounds.top

        val random = Random(11)
        particles = List(26) {
            Particle(
                x = 30f + random.nextFloat() * (DESIGN_W - 60f),
                startY = random.nextFloat() * DESIGN_H,
                radius = 1f + random.nextFloat() * 1.4f,
                speed = 10f + random.nextFloat() * 16f,
                phase = random.nextFloat() * TAU,
            )
        }

        setOnClickListener { finish() }
    }

    /** Starts the frame clock and the soundtrack; call once the view is attached. */
    fun start() {
        if (finished) return
        audio = SplashAudio(context).also { it.start() }
        startNanos = 0L
        choreographer.postFrameCallback(frameCallback)
    }

    private fun finish() {
        if (finished) return
        finished = true
        choreographer.removeFrameCallback(frameCallback)
        audio?.stop()
        audio = null
        onDone?.invoke()
    }

    override fun onDetachedFromWindow() {
        choreographer.removeFrameCallback(frameCallback)
        audio?.stop()
        audio = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val state = SplashTimeline.state(SplashTimeline.authoredAt(progress))

        val layer = canvas.saveLayerAlpha(
            0f, 0f, w, h,
            (state.exitAlpha * 255f).roundToInt().coerceIn(0, 255)
        )
        // Cover the whole window (including odd aspect ratios) without bars.
        canvas.scale(state.exitScale, state.exitScale, w / 2f, h / 2f)
        val scale = max(w / DESIGN_W, h / DESIGN_H)
        // The cover-scale above zooms in on tall screens, which inflates the
        // wordmark past the screen. Clamp it to its authored width ratio
        // (WORD_WIDTH / DESIGN_W of the screen) so it reads the same everywhere.
        wordScale = (w / (DESIGN_W * scale)).coerceIn(MIN_WORD_SCALE, 1f)
        canvas.save()
        canvas.translate((w - DESIGN_W * scale) / 2f, (h - DESIGN_H * scale) / 2f)
        canvas.scale(scale, scale)
        drawSplash(canvas, state)
        canvas.restore()
        canvas.restoreToCount(layer)
    }

    private fun drawSplash(canvas: Canvas, state: SplashState) {
        drawBackground(canvas, state.time)
        drawAmbient(canvas, state)
        drawFace(canvas, state)
        drawRipples(canvas, state.time)
        drawSparkles(canvas, state.time)
        drawFlash(canvas, state.time)
        drawSweeps(canvas, state.time)
        drawWordmark(canvas, state)
    }

    private fun drawBackground(canvas: Canvas, t: Float) {
        gradientPaint.shader = LinearGradient(
            0f, 0f, 0f, DESIGN_H, BG_COLORS, BG_POSITIONS, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, DESIGN_W, DESIGN_H, gradientPaint)

        // Slow pan on the bloom keeps the plate alive under the face.
        val panX = 10f * sin(TAU * 0.09f * t + 0.5f)
        val panY = 14f * sin(TAU * 0.07f * t)
        canvas.save()
        canvas.scale(1f, 1.35f, 360f, 512f)
        val cx = 360f + panX
        val cy = 512f + panY
        gradientPaint.shader = RadialGradient(
            cx, cy, 480f,
            intArrayOf(0x590C1A60, 0x2E0C1A60, TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, 480f, gradientPaint)
        canvas.restore()

        gradientPaint.shader = RadialGradient(
            360f, 640f, 780f,
            intArrayOf(TRANSPARENT, TRANSPARENT, alphaInt(BLACK, 0.42f)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, DESIGN_W, DESIGN_H, gradientPaint)
    }

    private fun drawAmbient(canvas: Canvas, state: SplashState) {
        val t = state.time
        drawBlob(
            canvas,
            cx = 360f + 130f * sin(0.42f * t + 1.1f),
            cy = 470f + 80f * cos(0.35f * t),
            radius = 380f,
            color = 0xFF3CC8FF.toInt(),
            peak = 0.30f,
        )
        drawBlob(
            canvas,
            cx = 360f - 150f * sin(0.37f * t + 0.2f),
            cy = 780f + 70f * sin(0.31f * t + 2f),
            radius = 350f,
            color = 0xFF6C5CFF.toInt(),
            peak = 0.20f,
        )
        val glowScale = 1f + 0.05f * sin(TAU * 0.26f * t)
        val glowAlpha = 0.34f + 0.07f * sin(TAU * 0.33f * t + 0.6f)
        drawBlob(canvas, 360f, 540f, 460f * glowScale, 0xFF4280FF.toInt(), 0.75f * glowAlpha)
        drawParticles(canvas, t)
    }

    private fun drawBlob(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int, peak: Float) {
        gradientPaint.shader = RadialGradient(
            cx, cy, radius,
            intArrayOf(
                alphaInt(color, peak),
                alphaInt(color, peak * 0.5f),
                alphaInt(color, peak * 0.12f),
                TRANSPARENT,
            ),
            floatArrayOf(0f, 0.45f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, gradientPaint)
    }

    private fun drawParticles(canvas: Canvas, t: Float) {
        val fade = (t / 0.5f).coerceIn(0f, 1f)
        if (fade <= 0f) return
        val span = DESIGN_H + 80f
        for (p in particles) {
            var y = (p.startY - p.speed * t) % span
            if (y < 0f) y += span
            y -= 40f
            val x = p.x + 10f * sin(p.phase + t * 0.9f)
            val alpha = (0.10f + 0.13f * (0.5f + 0.5f * sin(p.phase + t * 1.3f))) * fade
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = alphaInt(WHITE, alpha)
            canvas.drawCircle(x, y, p.radius, shapePaint)
        }
    }

    private fun drawFace(canvas: Canvas, state: SplashState) {
        canvas.save()
        canvas.translate(0f, state.bob)
        canvas.rotate(state.tilt, FACE_CX, FACE_CY)
        canvas.scale(state.scale, state.scale, FACE_CX, FACE_CY)
        drawEye(canvas, 255f, 482f, 168f, 230f, state.eyeAlphaLeft, state.eyeDropLeft, state)
        drawEye(canvas, 468f, 466f, 198f, 272f, state.eyeAlphaRight, state.eyeDropRight, state)
        drawSmile(canvas, state)
        drawSmirk(canvas, state)
        drawMouth(canvas, state)
        drawMarks(canvas, state)
        canvas.restore()
    }

    private fun drawEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        width: Float,
        height: Float,
        alpha: Float,
        drop: Float,
        state: SplashState,
    ) {
        if (alpha <= 0.003f) return
        // Sprite is 540x720 holding a 300x400 oval; only the oval is painted.
        val w = width * state.eyeScale * (300f / 540f)
        val h = height * state.eyeScale * state.blink * (400f / 720f)
        if (w < 1f || h < 1f) return
        val centerX = cx + state.look
        val centerY = cy + drop + state.breath
        val top = centerY - h / 2f
        val left = centerX - w / 2f
        val keep = h * (1f - 0.5f * state.squint)
        // Squint keeps the bottom of the eye, so clip from the top down.
        canvas.save()
        canvas.clipRect(
            -200f,
            if (state.squint > 0.001f) top + h - keep else -200f,
            DESIGN_W + 200f,
            DESIGN_H + 200f,
        )

        shapePaint.style = Paint.Style.FILL
        shapePaint.color = alphaInt(WHITE, 0.02f * alpha)
        canvas.drawOval(left - 18f, top - 18f, left + w + 18f, top + h + 18f, shapePaint)
        shapePaint.color = alphaInt(WHITE, 0.035f * alpha)
        canvas.drawOval(left - 10f, top - 10f, left + w + 10f, top + h + 10f, shapePaint)
        shapePaint.color = alphaInt(WHITE, 0.05f * alpha)
        canvas.drawOval(left - 4f, top - 4f, left + w + 4f, top + h + 4f, shapePaint)

        gradientPaint.shader = LinearGradient(
            0f, top, 0f, top + h,
            intArrayOf(alphaInt(WHITE, alpha), alphaInt(WHITE, alpha), alphaInt(0xFFCBDEFF.toInt(), alpha)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawOval(left, top, left + w, top + h, gradientPaint)

        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = 2f
        shapePaint.color = alphaInt(0xFFA8CAFF.toInt(), 0.55f * alpha)
        canvas.drawOval(left, top, left + w, top + h, shapePaint)

        canvas.restore()
    }

    private fun drawSmile(canvas: Canvas, state: SplashState) {
        if (state.smileAlpha <= 0.004f || state.smile <= 0f) return
        val glow = ((state.smile - 0.45f) / 0.55f).coerceIn(0f, 1f).pow(1.3f) * state.smileAlpha
        if (glow > 0.01f) {
            // Stacked strokes approximate a blur; one wide stroke reads as a gray band.
            drawSmileSegment(canvas, state.smile, alphaInt(WHITE, 0.10f * glow), 56f)
            drawSmileSegment(canvas, state.smile, alphaInt(WHITE, 0.14f * glow), 40f)
            drawSmileSegment(canvas, state.smile, alphaInt(WHITE, 0.18f * glow), 30f)
        }
        drawSmileSegment(canvas, state.smile, alphaInt(WHITE, state.smileAlpha), 23f)
    }

    private fun drawSmileSegment(canvas: Canvas, fraction: Float, color: Int, width: Float) {
        val path = if (fraction >= 0.999f) {
            smile
        } else {
            smileSegment.reset()
            smileMeasure.getSegment(0f, smileMeasure.length * fraction, smileSegment, true)
            smileSegment
        }
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeWidth = width
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.color = color
        canvas.drawPath(path, shapePaint)
    }

    private fun drawSmirk(canvas: Canvas, state: SplashState) {
        val alpha = state.smirkAlpha
        if (alpha <= 0.01f) return
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeJoin = Paint.Join.ROUND
        shapePaint.strokeWidth = 28f
        shapePaint.color = alphaInt(WHITE, 0.45f * alpha)
        canvas.drawPath(SMIRK, shapePaint)
        shapePaint.strokeWidth = 16f
        shapePaint.color = alphaInt(WHITE, alpha)
        canvas.drawPath(SMIRK, shapePaint)
    }

    private fun drawMouth(canvas: Canvas, state: SplashState) {
        val alpha = state.mouthOpenAlpha
        if (alpha <= 0.01f) return
        val w = 118f * state.mouthOpenScale * (140f / 300f)
        val h = 162f * state.mouthOpenScale * (204f / 380f)
        val centerX = 340f + 20f
        val centerY = 481f + 225f + state.breath
        val left = centerX - w / 2f
        val top = centerY - h / 2f

        shapePaint.style = Paint.Style.FILL
        shapePaint.color = alphaInt(WHITE, 0.14f * alpha)
        canvas.drawOval(left - 8f, top - 8f, left + w + 8f, top + h + 8f, shapePaint)

        gradientPaint.shader = LinearGradient(
            0f, top, 0f, top + h,
            intArrayOf(alphaInt(WHITE, alpha), alphaInt(WHITE, alpha), alphaInt(0xFFCBDEFF.toInt(), alpha)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawOval(left, top, left + w, top + h, gradientPaint)
    }

    private fun drawMarks(canvas: Canvas, state: SplashState) {
        val alpha = state.marksAlpha
        if (alpha <= 0.01f) return
        val full = 150f * state.marksScale
        val scale = full / 240f
        val ox = 598f - full / 2f
        val oy = 318f - full / 2f
        val color = alphaInt(WHITE, alpha)
        shapePaint.style = Paint.Style.STROKE
        shapePaint.strokeCap = Paint.Cap.ROUND
        shapePaint.strokeWidth = 24f * scale
        shapePaint.color = color
        canvas.drawLine(ox + 52f * scale, oy + 150f * scale, ox + 96f * scale, oy + 44f * scale, shapePaint)
        canvas.drawLine(ox + 138f * scale, oy + 132f * scale, ox + 196f * scale, oy + 86f * scale, shapePaint)
    }

    private fun drawRipples(canvas: Canvas, t: Float) {
        for (i in 0 until 4) {
            val p = (t - RIPPLE_STARTS[i]) / RIPPLE_LIVES[i]
            if (p <= 0f || p >= 1f) continue
            val radius = RIPPLE_FROM[i] + (RIPPLE_TO[i] - RIPPLE_FROM[i]) * easeOut(p)
            val remain = 1f - p
            val alpha = RIPPLE_ALPHA[i] * remain * sqrt(remain)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 3f
            shapePaint.color = alphaInt(0xFFA0CDFF.toInt(), alpha)
            canvas.drawCircle(360f, 565f, radius, shapePaint)
        }
    }

    private fun drawSparkles(canvas: Canvas, t: Float) {
        for (i in 0 until 5) {
            val p = (t - SPARKLE_STARTS[i]) / 0.55f
            if (p <= 0f || p >= 1f) continue
            val alpha = sin((PI * p).toFloat()).pow(1.2f)
            val size = SPARKLE_SIZES[i] * (0.5f + 0.8f * easeOut(p))
            drawStar(canvas, SPARKLE_X[i], SPARKLE_Y[i], size, alpha)
        }
        for (i in 0 until 3) {
            val p = t - TWINKLE_STARTS[i]
            if (p <= 0f || p >= 1f) continue
            val alpha = sin((PI * p).toFloat()) * 0.8f
            val size = TWINKLE_SIZES[i] * (0.7f + 0.3f * p)
            drawStar(canvas, TWINKLE_X[i], TWINKLE_Y[i], size, alpha)
        }
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, size: Float, alpha: Float) {
        if (alpha <= 0.01f) return
        canvas.save()
        canvas.translate(cx - size / 2f, cy - size / 2f)
        canvas.scale(size / 200f, size / 200f)
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = alphaInt(WHITE, alpha)
        canvas.drawPath(STAR, shapePaint)
        canvas.restore()
    }

    private fun drawFlash(canvas: Canvas, t: Float) {
        val p = (t - 2.22f) / 0.20f
        if (p <= 0f || p >= 1f) return
        val alpha = 0.38f * (1f - p) * (1f - p)
        gradientPaint.shader = RadialGradient(
            750f, 750f, 900f,
            intArrayOf(
                alphaInt(WHITE, alpha),
                alphaInt(WHITE, alpha * 0.45f),
                TRANSPARENT,
            ),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(-100f, -100f, DESIGN_W + 100f, DESIGN_H + 100f, gradientPaint)
    }

    private fun drawSweeps(canvas: Canvas, t: Float) {
        for (start in SWEEP_STARTS) {
            val p = (t - start) / 0.62f
            if (p <= 0f || p >= 1f) continue
            val alpha = sin((PI * p).toFloat()).pow(1.5f) * 0.9f * 0.18f
            val x = -360f + 1450f * easeInOut(p)
            canvas.save()
            canvas.rotate(16f, x + 150f, 640f)
            gradientPaint.shader = LinearGradient(
                x, 0f, x + 300f, 0f,
                intArrayOf(TRANSPARENT, alphaInt(WHITE, alpha), TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(x, -200f, x + 300f, 1480f, gradientPaint)
            canvas.restore()
        }
    }

    private fun drawWordmark(canvas: Canvas, state: SplashState) {
        if (state.wordReveal[0] <= 0f) return
        // Shrink towards the wordmark's own centre so it stays put while scaling to the screen.
        canvas.save()
        if (wordScale < 1f) {
            canvas.scale(wordScale, wordScale, DESIGN_W / 2f, WORD_TOP + WORD_BOX_HEIGHT / 2f)
        }
        val left = 360f - WORD_WIDTH / 2f

        wordPaint.style = Paint.Style.STROKE
        wordPaint.strokeWidth = 10f
        wordPaint.alpha = 255
        val glow = state.wordReveal[SplashTimeline.WORD_LETTERS - 1]
        if (glow > 0.01f) {
            wordPaint.color = alphaInt(0xFF5D9CFF.toInt(), 0.4f * glow)
            canvas.drawText(WORD_TEXT, left, baseline, wordPaint)
        }

        wordPaint.style = Paint.Style.FILL
        for (i in 0 until SplashTimeline.WORD_LETTERS) {
            val p = state.wordReveal[i]
            if (p <= 0f) continue
            val alpha = easeOut(p)
            val dy = 18f * (1f - alpha)
            wordPaint.color = if (i >= WORD_ACCENT_FROM) WORD_ACCENT_COLOR else WORD_COLOR
            wordPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawText(WORD_TEXT, i, i + 1, left + letterX[i], baseline + dy, wordPaint)
        }
        wordPaint.alpha = 255

        val underline = state.underline
        if (underline > 0.001f) {
            val half = 108f * easeOut(underline)
            val y = WORD_TOP + WORD_BOX_HEIGHT + 20f
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeCap = Paint.Cap.ROUND
            shapePaint.strokeWidth = 9f
            shapePaint.color = 0x8C78AAFF.toInt()
            canvas.drawLine(360f - half, y, 360f + half, y, shapePaint)
            shapePaint.strokeWidth = 2.5f
            shapePaint.color = 0xF2DCEBFF.toInt()
            canvas.drawLine(360f - half, y, 360f + half, y, shapePaint)
        }
        canvas.restore()
    }
}

/** Adds a [SplashView] on top of the activity content and removes it when done. */
object SplashOverlay {
    private const val TAG = "pluginstream_splash"

    fun show(activity: Activity, onDone: () -> Unit = {}) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(TAG) != null) return
        val view = SplashView(activity)
        view.tag = TAG
        view.onDone = {
            (view.parent as? ViewGroup)?.removeView(view)
            onDone()
        }
        content.addView(
            view,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        view.start()
    }

    /** True while the launch overlay is actually attached, so startup dialogs can wait for it. */
    fun isShowing(activity: Activity): Boolean =
        activity.findViewById<ViewGroup>(android.R.id.content)?.findViewWithTag<View>(TAG) != null
}

private class Particle(
    val x: Float,
    val startY: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
)

/** Plays the 3 s soundtrack unless the phone is on silent/vibrate. */
private class SplashAudio(private val context: Context) {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null

    fun start() {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    player?.pause()
                }
            }
            .build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        focus = request
        player = runCatching {
            MediaPlayer.create(context, R.raw.splash)?.apply { start() }
        }.getOrNull()
    }

    fun stop() {
        player?.release()
        player = null
        focus?.let { context.getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(it) }
        focus = null
    }
}

private const val DESIGN_W = 720f
private const val DESIGN_H = 1280f
private const val FACE_CX = 360f
private const val FACE_CY = 565f
private const val WORD_TOP = 826f
private const val WORD_INK_TOP = 25f
private const val WORD_BOX_HEIGHT = 147f
private const val WORD_WIDTH = 540f
private const val WORD_TEXT_SIZE = 96f

/** Lower bound for the adaptive wordmark shrink, so extreme aspect ratios cannot make it tiny. */
private const val MIN_WORD_SCALE = 0.6f
private const val TAU = 6.2831855f

private const val WORD_TEXT = "PluginStream"

/** Last letters ("Stream") share the accent, mirroring the reference's "cloud" + highlight. */
private const val WORD_ACCENT_FROM = 6
private const val WORD_COLOR = 0xFFFFFFFF.toInt()
private const val WORD_ACCENT_COLOR = 0xFFBBD5FF.toInt()

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
private const val TRANSPARENT = 0x00000000

private val BG_COLORS = intArrayOf(
    0xFF000010.toInt(),
    0xFF000834.toInt(),
    0xFF011360.toInt(),
    0xFF00229E.toInt(),
    0xFF024EEC.toInt(),
)
private val BG_POSITIONS = floatArrayOf(0.00f, 0.22f, 0.48f, 0.74f, 1.00f)

private val STAR = Path().apply {
    moveTo(100f, 12f)
    cubicTo(105f, 72f, 111f, 91f, 188f, 100f)
    cubicTo(111f, 109f, 105f, 128f, 100f, 188f)
    cubicTo(95f, 128f, 89f, 109f, 12f, 100f)
    cubicTo(89f, 91f, 95f, 72f, 100f, 12f)
    close()
}

private val SMIRK = Path().apply {
    moveTo(322f, 750f)
    cubicTo(405f, 776f, 490f, 762f, 568f, 710f)
    cubicTo(576f, 705f, 583f, 702f, 590f, 701f)
}

private val RIPPLE_STARTS = floatArrayOf(0.70f, 2.24f, 2.33f, 3.98f)
private val RIPPLE_LIVES = floatArrayOf(0.50f, 0.62f, 0.58f, 0.60f)
private val RIPPLE_FROM = floatArrayOf(120f, 210f, 180f, 220f)
private val RIPPLE_TO = floatArrayOf(300f, 520f, 430f, 560f)
private val RIPPLE_ALPHA = floatArrayOf(0.22f, 0.40f, 0.24f, 0.16f)

private val SPARKLE_STARTS = floatArrayOf(2.22f, 2.30f, 2.24f, 2.34f, 2.28f)
private val SPARKLE_X = floatArrayOf(640f, 700f, 92f, 262f, 618f)
private val SPARKLE_Y = floatArrayOf(250f, 360f, 330f, 212f, 470f)
private val SPARKLE_SIZES = floatArrayOf(110f, 72f, 82f, 56f, 50f)

private val TWINKLE_STARTS = floatArrayOf(3.32f, 3.52f, 3.72f)
private val TWINKLE_X = floatArrayOf(148f, 618f, 520f)
private val TWINKLE_Y = floatArrayOf(300f, 392f, 980f)
private val TWINKLE_SIZES = floatArrayOf(44f, 52f, 38f)

private val SWEEP_STARTS = floatArrayOf(1.10f, 3.28f)

private fun easeOut(t: Float): Float {
    val u = 1f - t.coerceIn(0f, 1f)
    return 1f - u * u * u
}

private fun easeInOut(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    if (c < 0.5f) return 4f * c * c * c
    val u = 2f - 2f * c
    return 1f - u * u * u / 2f
}

/** Rebuilds an ARGB color with a new alpha (0..1). */
private fun alphaInt(color: Int, alpha: Float): Int =
    (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f).roundToInt() shl 24)
