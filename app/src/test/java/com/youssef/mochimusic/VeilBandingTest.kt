package com.youssef.mochimusic

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.youssef.mochimusic.components.DarkVeil
import com.youssef.mochimusic.components.LightVeil
import com.youssef.mochimusic.components.Veil
import com.youssef.mochimusic.components.drawVeil
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Guards the veil against banding, where banding can actually be measured.
 *
 * The veil is a full-screen vertical gradient painted over the artwork. Before the fix it was
 * painted as 96 bands of `band + 1f` height, so every seam was painted twice, the alpha doubled
 * in a one-pixel line, and every screen was striped.
 *
 * This used to be a check on the emulator screenshots, and that was the wrong place. The shots
 * carry artwork, and row-mean periodicity on a photograph of a poster scores the poster. It fired
 * on the home screen in one run and passed the same screen in the next with no change to the app,
 * because the recommendations rotated: the ratio moved from 3.94 to 2.20 on the album art alone.
 * A gate that flips on which cover the catalogue returns teaches everyone to ignore red.
 *
 * So the veil is rendered here instead, over one flat colour: no artwork, no content, nothing but
 * the veil. Two renders are compared - the veil as it ships, which must be clean, and the veil as
 * it was before the fix, built on purpose, which must be caught. The second is the point of the
 * test: a guard nobody has ever seen fail is not a guard.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class VeilBandingTest {

    private val width = 1080
    private val height = 1920

    /** The veil as it ships: one vertical brush, interpolated between its stops. */
    private fun clean(veil: Veil): Bitmap = render { drawVeil(veil) }

    /**
     * The veil as it shipped before the fix, reproduced exactly: 96 bands of `band + 1f` height,
     * each painted over the last. The extra pixel is the whole bug - the overlap row is painted
     * twice, so the veil's alpha doubles in a line every `height / 96` rows.
     */
    private fun banded(veil: Veil): Bitmap = render {
        val bands = 96
        val band = size.height / bands
        for (i in 0 until bands) {
            val t = (i + 0.5f) / bands
            drawRect(
                color = veil.at(t),
                topLeft = Offset(0f, i * band),
                size = Size(size.width, band + 1f),
            )
        }
    }

    private fun render(paint: DrawScope.() -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        // One flat colour under the veil, so the only structure in the frame is the veil itself.
        Canvas(bitmap).drawColor(0xFF808080.toInt())
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(bitmap.asImageBitmap()),
            size = Size(width.toFloat(), height.toFloat()),
            block = paint,
        )
        return bitmap
    }

    /**
     * The row luminance of a frame, one entry per row.
     *
     * Averaging across the row is what turns a seam into a number: a seam is a whole row painted
     * brighter, so the mean of the row moves even when the stripe is one pixel tall.
     */
    private fun rowLuminance(bitmap: Bitmap): DoubleArray {
        val means = DoubleArray(height)
        val row = IntArray(width)
        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            var total = 0.0
            var count = 0
            var x = 0
            while (x < width) {
                val p = row[x]
                total += 0.2126 * ((p shr 16) and 0xFF) +
                    0.7152 * ((p shr 8) and 0xFF) +
                    0.0722 * (p and 0xFF)
                count++
                x += 6
            }
            means[y] = total / count
        }
        return means
    }

    /**
     * The period at which the veil's seams repeat, or null when there are none.
     *
     * Banding is a comb, not a wave: rows inside a band are flat, and a bright seam interrupts
     * them at a fixed interval. So the thing to measure is the row-to-row step. A banded veil
     * spends most rows stepping by nothing and then steps hard on the seam, which means one
     * phase of one period accounts for nearly all of the variation in those steps. A clean
     * gradient steps by the same small amount everywhere, and no period accounts for anything.
     *
     * The period is searched rather than assumed, because the seam interval is the screen height
     * divided by the band count: the same bug is a 7-row repeat on a short phone and a 20-row one
     * here. A guard pinned to one number would miss it on the next device.
     */
    private fun seamPeriod(bitmap: Bitmap): Int? {
        val means = rowLuminance(bitmap)
        val steps = DoubleArray(means.size - 1) { means[it + 1] - means[it] }
        val mean = steps.average()
        var spread = 0.0
        for (step in steps) spread += (step - mean) * (step - mean)
        val variance = spread / steps.size
        if (variance < 1e-6) return null // a perfectly even ramp has no steps to explain

        for (period in MIN_PERIOD..MAX_PERIOD) {
            val buckets = List(period) { phase -> steps.filterIndexed { i, _ -> i % period == phase } }
            val bucketMeans = buckets.filter { it.isNotEmpty() }.map { it.average() }
            if (bucketMeans.isEmpty()) continue
            var explained = 0.0
            for (bucket in buckets) {
                if (bucket.isEmpty()) continue
                val d = bucket.average() - mean
                explained += bucket.size * d * d
            }
            explained /= steps.size
            val share = explained / variance
            val seam = bucketMeans.maxOf { abs(it) }
            if (share >= PHASE_SHARE_MIN && seam >= SEAM_MIN_LUMINANCE) {
                // Multiples of a period explain it just as well as the period itself; report the
                // fundamental, which is the smallest one that fits.
                return period
            }
        }
        return null
    }

    @Test
    fun lightVeilHasNoSeams() {
        val period = seamPeriod(clean(LightVeil))
        assertNull("light veil repeats every $period rows: that is banding", period)
    }

    @Test
    fun darkVeilHasNoSeams() {
        val period = seamPeriod(clean(DarkVeil))
        assertNull("dark veil repeats every $period rows: that is banding", period)
    }

    @Test
    fun theGuardCatchesTheBandedVeil() {
        for ((name, veil) in listOf("light" to LightVeil, "dark" to DarkVeil)) {
            val period = seamPeriod(banded(veil))
            assertTrue("$name banded veil read as clean: the guard is blind", period != null)
            assertTrue(
                "$name banded veil caught at period $period, expected about ${height / 96}",
                abs(period!! - height / 96) <= 2,
            )
        }
    }

    private companion object {
        /** Below this the seams are finer than a band edge and read as a gradient anyway. */
        const val MIN_PERIOD = 4

        /** The seam interval is height / bands; 64 rows is 30 bands on this render. */
        const val MAX_PERIOD = 64

        /**
         * A seam has to move the row by half a luminance step to count. Quantisation noise in an
         * eight-bit gradient moves a row mean by a tenth of that, and a seam that cannot move a
         * row by half a step is not a seam anyone can see.
         */
        const val SEAM_MIN_LUMINANCE = 0.5

        /** How much of the row-step variation one period's phases have to explain. */
        const val PHASE_SHARE_MIN = 0.5
    }
}
