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
     * A seam is one row painted twice, so that row is brighter - or, on the dark veil, darker -
     * than the rows either side of it. That is the signature, and it is deliberately narrow: an
     * eight-bit ramp also steps, by one unit every dozen or so rows, and a 32-stop gradient
     * changes slope where the stops are. Both are monotone, so no row in either is on the wrong
     * side of both of its neighbours, and neither counts. Only a row that beats both neighbours
     * by [SEAM_MIN_LUMINANCE] is a seam.
     *
     * Then the seams have to repeat, which is what makes it banding rather than a coincidence:
     * at least [MIN_SEAMS] of them, with [GAP_CONSISTENCY] of the gaps between them agreeing on
     * one interval. The interval is measured rather than assumed, because it is the screen height
     * divided by the band count - the same bug is a 7-row repeat on a short phone and a 20-row one
     * here.
     */
    private fun inspect(bitmap: Bitmap): Inspection {
        val means = rowLuminance(bitmap)
        val spikes = ArrayList<Int>()
        var strongest = 0.0
        for (y in 1 until means.size - 1) {
            val above = means[y] - maxOf(means[y - 1], means[y + 1])
            val below = minOf(means[y - 1], means[y + 1]) - means[y]
            val spike = maxOf(above, below)
            if (spike >= SEAM_MIN_LUMINANCE) {
                spikes.add(y)
                strongest = maxOf(strongest, spike)
            }
        }
        if (spikes.size < MIN_SEAMS) return Inspection(spikes.size, strongest, null)
        val gaps = (1 until spikes.size).map { spikes[it] - spikes[it - 1] }
        val period = gaps.sorted()[gaps.size / 2]
        val agreeing = gaps.count { abs(it - period) <= 1 }
        val seams = if (agreeing.toDouble() / gaps.size < GAP_CONSISTENCY) null
        else Seams(period, spikes.size, strongest)
        return Inspection(spikes.size, strongest, seams)
    }

    private data class Seams(val period: Int, val count: Int, val amplitude: Double) {
        override fun toString(): String =
            "period $period, $count seams, strongest %.2f luminance units".format(amplitude)
    }

    /**
     * What the guard saw, whether or not it called it banding. Written to
     * build/outputs/veil-report.txt so the job log carries the numbers: a green tick with no
     * measurement behind it is the same thing this guard replaced.
     */
    private data class Inspection(val spikes: Int, val strongest: Double, val seams: Seams?) {
        override fun toString(): String =
            "$spikes rows stand out from both neighbours, strongest %.2f units, %s".format(
                strongest,
                seams?.let { "banded at $it" } ?: "no repeating interval",
            )
    }

    private fun record(line: String) {
        val file = java.io.File("build/outputs/veil-report.txt")
        file.parentFile?.mkdirs()
        file.appendText(line + "\n")
    }

    @Test
    fun lightVeilHasNoSeams() {
        val seen = inspect(clean(LightVeil))
        record("light veil as it ships: $seen")
        assertNull("light veil is banded: ${seen.seams}", seen.seams)
    }

    @Test
    fun darkVeilHasNoSeams() {
        val seen = inspect(clean(DarkVeil))
        record("dark veil as it ships: $seen")
        assertNull("dark veil is banded: ${seen.seams}", seen.seams)
    }

    @Test
    fun theGuardCatchesTheBandedVeil() {
        for ((name, veil) in listOf("light" to LightVeil, "dark" to DarkVeil)) {
            val seen = inspect(banded(veil))
            record("$name veil as it was before the fix: $seen")
            assertTrue("$name banded veil read as clean: the guard is blind", seen.seams != null)
            assertTrue(
                "$name banded veil caught at ${seen.seams}, expected a period near ${height / 96}",
                abs(seen.seams!!.period - height / 96) <= 2,
            )
        }
    }

    private companion object {
        /**
         * How far a row has to stand out from both neighbours to count as a seam.
         *
         * One luminance unit is what an eight-bit ramp does to a row by itself; two is more than
         * that, and the veil's own seams are far above it - the doubled alpha is a visible line,
         * which is how the bug was found in the first place.
         */
        const val SEAM_MIN_LUMINANCE = 2.0

        /** One seam is an accident; a veil banded in 96 bands leaves dozens. */
        const val MIN_SEAMS = 8

        /** How many of the gaps between seams have to agree on one interval. */
        const val GAP_CONSISTENCY = 0.8
    }
}
