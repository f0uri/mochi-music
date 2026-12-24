package com.youssef.mochimusic.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What the glass has to look through.
 *
 * Compose has no backdrop filter, so a card cannot ask the system what is painted behind it.
 * The wash can, though: it knows which artwork it is drawing and where on screen it put it. So
 * it publishes a small copy of that artwork, shrunk until the shrinking itself is the blur,
 * together with the rectangle it occupies in root pixels. A card samples the part of that copy
 * sitting under it and stretches it to its own bounds. The colour under the glass is then the
 * colour behind the glass, softened, which is the whole of what a frosted pane does.
 *
 * Shrinking to [WASH_EDGE] pixels and letting the draw stretch it back up is what makes this
 * cheap enough to sit under every card: there is no per-frame blur, one small bitmap per
 * artwork, and the sample is a single texture draw.
 */
internal class Backdrop(
    art: ImageBitmap?,
    val veil: Veil,
    val saturation: Float,
    /**
     * Whether the page this wash belongs to actually paints the veil. The profile page and the
     * player turn it off, and a card on them was painting it anyway: the glass re-applied a veil
     * that was not there, which at the bottom of the light theme is 0.90 of near-white - an
     * opaque surface with a 42% pane on top of it. A card has to reproduce what is behind it, so
     * a page with no veil gives the glass no veil to put back.
     */
    val veilOn: Boolean = true,
) {
    var art: ImageBitmap? by mutableStateOf(art)
    var bounds: Rect by mutableStateOf(Rect.Zero)

    /**
     * The same artwork as an Android bitmap, kept only so its average can be read. The glass needs
     * one number from it - how light the thing behind it is - to decide whether text on the pane
     * should be dark or light. His screenshot: a pale cover under the dark theme gave white text on
     * a pale pane, and nothing on the sheet could be read.
     */
    var pixels: android.graphics.Bitmap? by mutableStateOf(null)
}

/**
 * The tone the glass is looking through: the average of the artwork, veil included if the page
 * paints one. Null when there is no artwork, which leaves the caller on the theme's own tone.
 *
 * A coarse grid is enough: this decides between two inks, not a colour match, and it is computed
 * once per sheet because the page does not move behind a modal one.
 *
 * Only the bottom half of the artwork is averaged, because that is where a sheet sits. The whole
 * cover's average was tried first and it lied on the one case that mattered: a cover that is dark
 * at the top and bright at the bottom averaged dark, so the sheet took white ink while the pane
 * behind it was a mid pink - white on the pale field inside it, unreadable, in the dark-cover
 * light-theme picture.
 */
internal fun Backdrop.averageTone(): Color? {
    val bitmap = pixels ?: return null
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    var r = 0.0
    var g = 0.0
    var b = 0.0
    var n = 0
    val stepX = max(1, bitmap.width / 8)
    val stepY = max(1, bitmap.height / 8)
    var y = bitmap.height / 2
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val p = bitmap.getPixel(x, y)
            r += android.graphics.Color.red(p)
            g += android.graphics.Color.green(p)
            b += android.graphics.Color.blue(p)
            n++
            x += stepX
        }
        y += stepY
    }
    if (n == 0) return null
    var tone = Color((r / n / 255.0).toFloat(), (g / n / 255.0).toFloat(), (b / n / 255.0).toFloat())
    if (veilOn) {
        val v = veil.at(0.5f)
        tone = Color(
            tone.red + (v.red - tone.red) * v.alpha,
            tone.green + (v.green - tone.green) * v.alpha,
            tone.blue + (v.blue - tone.blue) * v.alpha,
        )
    }
    return tone
}

/**
 * The colour in the artwork's bottom half that [ink] reads worst against.
 *
 * The average tone answers "what colour is this pane", which is the right question for the paint
 * and the wrong one for legibility. A pane that inherits the artwork's gradient is not one colour,
 * and a label in the bright corner of it has to be measured there: the dark-cover sheet ran from
 * 0.11 to 0.185 across its own height, and the label at the bottom was the one that failed. This is
 * the sample the sheet has to satisfy, so the scrim it adds is sized by the worst place the ink can
 * land rather than by the middle of the pane.
 */
internal fun Backdrop.worstToneFor(ink: Color): Color? {
    val bitmap = pixels ?: return null
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    val stepX = max(1, bitmap.width / 8)
    val stepY = max(1, bitmap.height / 8)
    val inkLuminance = ink.luminance()
    var worst: Color? = null
    var worstContrast = Float.MAX_VALUE
    var y = bitmap.height / 2
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val p = bitmap.getPixel(x, y)
            var c = Color(
                android.graphics.Color.red(p) / 255f,
                android.graphics.Color.green(p) / 255f,
                android.graphics.Color.blue(p) / 255f,
            )
            if (veilOn) {
                val v = veil.at(0.5f)
                c = Color(
                    c.red + (v.red - c.red) * v.alpha,
                    c.green + (v.green - c.green) * v.alpha,
                    c.blue + (v.blue - c.blue) * v.alpha,
                )
            }
            val l = c.luminance()
            val contrast = (maxOf(l, inkLuminance) + 0.05f) / (minOf(l, inkLuminance) + 0.05f)
            if (contrast < worstContrast) {
                worstContrast = contrast
                worst = c
            }
            x += stepX
        }
        y += stepY
    }
    return worst
}

/**
 * The sheet's veil: a gradient, not a flat dim. The artwork stays readable at the top of the
 * screen and sinks towards the bottom, which is what gives the wash depth and what the glass
 * has to frost. A single alpha for the whole screen is the bottom of this gradient applied
 * everywhere, and it flattens the wash to black in dark mode and to white in light mode.
 */
internal class Veil(private val stops: List<Pair<Float, Color>>) {

    /** The veil colour at [t], where 0 is the top of the wash and 1 the bottom. */
    fun at(t: Float): Color {
        val x = t.coerceIn(0f, 1f)
        var i = 0
        while (i < stops.size - 1 && x > stops[i + 1].first) i++
        val (t0, c0) = stops[i]
        val next = stops.getOrNull(i + 1) ?: return c0
        val (t1, c1) = next
        if (t1 <= t0) return c0
        val f = ((x - t0) / (t1 - t0)).coerceIn(0f, 1f)
        return Color(
            red = c0.red + (c1.red - c0.red) * f,
            green = c0.green + (c1.green - c0.green) * f,
            blue = c0.blue + (c1.blue - c0.blue) * f,
            alpha = c0.alpha + (c1.alpha - c0.alpha) * f,
        )
    }

}

/**
 * Paints the veil over the whole wash.
 *
 * The sheet's stops are not evenly spaced (0, 40%, 100%) and this Compose version's gradient
 * builder only takes evenly spaced colours, so the veil is sampled into a dense set of even
 * colours and handed to one vertical brush. The brush interpolates between neighbours, so there
 * is no seam anywhere: the previous version painted 96 bands of `band + 1f` height, and that one
 * extra pixel per band painted every seam twice, doubling the veil's alpha in a bright line
 * every 6.67px. That banding was visible across every screen.
 */
internal fun DrawScope.drawVeil(veil: Veil) {
    val steps = 32
    val colors = List(steps) { i -> veil.at(i / (steps - 1f)) }
    drawRect(
        brush = Brush.verticalGradient(colors, startY = 0f, endY = size.height),
        size = size,
    )
}

/** tokens.md section 3, dark. */
internal val DarkVeil = Veil(
    listOf(
        0f to Color(0xFF08080E).copy(alpha = 0.30f),
        // The bottom was 0.80 of near-black and killed the wash under it: his screenshot sampled
        // (0,0,0) above the bar, which is the hole he called an empty space. The veil thins
        // towards the bottom now instead of thickening, so the page keeps its surface down there.
        // tokens.md section 3 says otherwise, and PARITY records his instruction.
        0.40f to Color(0xFF05050A).copy(alpha = 0.42f),
        1f to Color(0xFF0A0A12).copy(alpha = 0.50f),
    ),
)

/** tokens.md section 3, light. */
internal val LightVeil = Veil(
    listOf(
        0f to Color(0xFFFCFCFF).copy(alpha = 0.34f),
        0.42f to Color(0xFFF9F9FD).copy(alpha = 0.72f),
        1f to Color(0xFFF6F6FA).copy(alpha = 0.90f),
    ),
)

/** The washes currently on screen, oldest first. The last one is the one on top. */
internal object Backdrops {
    private val stack = mutableStateListOf<Backdrop>()

    fun push(backdrop: Backdrop) {
        stack.add(backdrop)
    }

    fun remove(backdrop: Backdrop) {
        stack.remove(backdrop)
    }

    /** The wash a card should read through: whatever is painted last, which is what it sits on. */
    val top: Backdrop? get() = stack.lastOrNull()
}

/**
 * How wide the sampled copy of the artwork is. 40 was enough for a colour wash and nothing more:
 * the pane was carrying a smear, which is one of the reasons a card read as a tint. 240 gives the
 * pane detail at the size surfaces are actually drawn, and it is still one small bitmap per
 * artwork, decoded once and drawn with one texture sample per card.
 */
private const val WASH_EDGE = 240
private const val WASH_MAX_BYTES = 4 * 1024 * 1024
/** tokens.md section 2: the sheet gives the glass two saturations, one per theme. */
internal const val DARK_GLASS_SATURATION = 1.7f
internal const val LIGHT_GLASS_SATURATION = 1.5f

/**
 * The artwork as a thumbnail, decoded off the main thread. Failures are silent on purpose: no
 * picture means the glass falls back to its flat colour, which is what it did before, and a
 * missing cover must never take a screen down with it.
 */
internal suspend fun loadWashArt(url: String?): Pair<ImageBitmap, android.graphics.Bitmap>? {
    if (url.isNullOrBlank()) return null
    return withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readBytes(url)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return@runCatching null
            var sample = 1
            while (longest / sample > WASH_EDGE * 2) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            ) ?: return@runCatching null
            val wide = decoded.width >= decoded.height
            val w = if (wide) WASH_EDGE else max(1, decoded.width * WASH_EDGE / decoded.height)
            val h = if (wide) max(1, decoded.height * WASH_EDGE / decoded.width) else WASH_EDGE
            val small = Bitmap.createScaledBitmap(decoded, w, h, true)
            small.asImageBitmap() to small
        }.getOrNull()
    }
}

private fun readBytes(url: String): ByteArray {
    val connection = URL(url).openConnection()
    connection.connectTimeout = 8_000
    connection.readTimeout = 8_000
    try {
        connection.getInputStream().use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(32 * 1024)
            while (out.size() < WASH_MAX_BYTES) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    } finally {
        (connection as? HttpURLConnection)?.disconnect()
    }
}

/**
 * Paints the part of the wash that sits under this card, stretched to the card. Call it from a
 * draw block whose position is the card's position in root coordinates.
 */
internal fun DrawScope.drawBackdrop(backdrop: Backdrop?, at: Offset, box: Size) {
    val art = backdrop?.art ?: return
    val bounds = backdrop.bounds
    if (bounds.width <= 0f || bounds.height <= 0f) return
    val src = centreCrop(art, bounds.size)
    // Only the part of the wash that is actually under the card, stretched across the card's
    // own pixels. The previous version drew the whole wash positioned by an offset, so any part
    // of a card that fell outside the wash stayed unpainted and the page colour under it read as
    // a hard edge: a 36dp circle half on the wash and half off it came out split down the middle,
    // near-black on one side and grey on the other. Clamping the source to the intersection means
    // the sample always covers the card, and a card that is entirely off the wash draws nothing
    // and is left to the veil instead of to the page.
    val left = max(at.x, bounds.left)
    val top = max(at.y, bounds.top)
    val right = min(at.x + box.width, bounds.right)
    val bottom = min(at.y + box.height, bounds.bottom)
    if (right <= left || bottom <= top) return
    val nx0 = (left - bounds.left) / bounds.width
    val ny0 = (top - bounds.top) / bounds.height
    val nx1 = (right - bounds.left) / bounds.width
    val ny1 = (bottom - bounds.top) / bounds.height
    val sx = (src.left + nx0 * src.width).roundToInt().coerceIn(0, art.width - 1)
    val sy = (src.top + ny0 * src.height).roundToInt().coerceIn(0, art.height - 1)
    val sw = ((nx1 - nx0) * src.width).roundToInt().coerceIn(1, art.width - sx)
    val sh = ((ny1 - ny0) * src.height).roundToInt().coerceIn(1, art.height - sy)
    drawImage(
        image = art,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize(sw, sh),
        dstOffset = IntOffset((left - at.x).roundToInt(), (top - at.y).roundToInt()),
        dstSize = IntSize((right - left).roundToInt(), (bottom - top).roundToInt()),
        alpha = 1f,
        style = androidx.compose.ui.graphics.drawscope.Fill,
        colorFilter = ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(backdrop.saturation) },
        ),
        filterQuality = FilterQuality.Low,
    )
}

/** The piece of the artwork the wash shows when it is cropped to fill [box]: centre, no stretch. */
private fun centreCrop(art: ImageBitmap, box: Size): IntRect {
    val artAspect = art.width.toFloat() / art.height
    val boxAspect = box.width / box.height
    return if (artAspect > boxAspect) {
        val w = (art.height * boxAspect).roundToInt().coerceIn(1, art.width)
        val left = (art.width - w) / 2
        IntRect(left, 0, left + w, art.height)
    } else {
        val h = (art.width / boxAspect).roundToInt().coerceIn(1, art.height)
        val top = (art.height - h) / 2
        IntRect(0, top, art.width, top + h)
    }
}
