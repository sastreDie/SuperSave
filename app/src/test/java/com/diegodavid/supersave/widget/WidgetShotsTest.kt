package com.diegodavid.supersave.widget

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.R
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import java.io.File
import kotlin.math.roundToInt

/** Draws the widget to build/screenshots at many sizes, and checks no number is cut off. */
@RunWith(AndroidJUnit4::class)
class WidgetShotsTest {

    @Test
    fun wholeDollarsAlwaysRoundDown() {
        assertEquals("$0", formatWholeMoney(0))
        assertEquals("$0", formatWholeMoney(99))
        assertEquals("$2,945", formatWholeMoney(294_599))
        assertEquals("$123,456", formatWholeMoney(12_345_699))
        assertEquals("-$1", formatWholeMoney(-1))
        assertEquals("-$120", formatWholeMoney(-12_000))
        assertEquals("-$121", formatWholeMoney(-12_050))
    }

    private val amounts = listOf(294_579L, 38_500L, -12_050L, 0L, 12_345_699L, -12_345_699L)
    private val smallSizes = listOf(180 to 88, 85 to 88, 64 to 64, 110 to 50, 280 to 88, 372 to 88, 180 to 200)


    private val sizes = listOf(
        64 to 64, 82 to 95, 110 to 50, 85 to 200, // one cell, low or tall
        180 to 95, 280 to 95, 372 to 95, 400 to 150, // one row
        180 to 200, 280 to 200, 372 to 200, 372 to 312,
    )

    @Test fun light() = sheet("widget-light", dark = false)
    @Test fun dark() = sheet("widget-dark", dark = true)

    private fun money(week: Long?) = week?.let {
        WidgetMoney(
            it, 360_000, 360_000, if (it > 10_000_000) it else if (it < -10_000) 95_050 else 624_768, 1_070_000,
            if (it in 0..10_000_000) 1_121_867 else 12_345_699,
        )
    }

    @Test
    fun theBarIsWhatsLeft() {
        assertEquals(0.75f, barShare(75_000, 100_000))
        assertEquals(0f, barShare(0, 100_000))
        assertEquals("over: the part that didn't fit", 0.2f, barShare(-25_000, 100_000))
        assertEquals("nothing to compare with", 0f, barShare(0, 0))
        assertEquals(1f, barShare(-5_000, 0))
        assertEquals("never more than full", 1f, barShare(150_000, 100_000))
    }

    /** One row per size, one column per amount; the last column is before setup. */
    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun sheet(name: String, dark: Boolean) {
        RuntimeEnvironment.setQualifiers("en-rUS-w412dp-h892dp-${if (dark) "night" else "notnight"}-xhdpi")
        // Big text must not break a widget.
        RuntimeEnvironment.setFontScale(1.3f)
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        fun px(dp: Int) = (dp * density).roundToInt()
        val columns = amounts + null
        val bitmap = Bitmap.createBitmap(
            px(sizes.maxOf { it.first + 12 } * columns.size + 12), px(sizes.sumOf { it.second + 12 } + 12), Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap).apply { drawColor(Color.parseColor(if (dark) "#39444B" else "#9DB0BA")) }
        val cutOff = mutableListOf<String>()
        var y = 12
        for ((w, h) in sizes) {
            columns.forEachIndexed { i, amount ->
                val views = runBlocking { TestWidget { WidgetContent(money(amount)) }.compose(activity, size = DpSize(w.dp, h.dp)) }
                val frame = FrameLayout(activity)
                activity.setContentView(frame, ViewGroup.LayoutParams(px(w), px(h)))
                frame.addView(views.apply(activity, frame))
                // Twice: autosizing text picks its size after the first layout.
                repeat(2) {
                    frame.measure(View.MeasureSpec.makeMeasureSpec(px(w), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(px(h), View.MeasureSpec.EXACTLY))
                    frame.layout(0, 0, px(w), px(h))
                }
                canvas.save()
                canvas.translate(px(12 + i * (w + 12)).toFloat(), px(y).toFloat())
                frame.draw(canvas)
                canvas.restore()
                for (text in frame.numbers()) {
                    val room = text.width - text.paddingLeft - text.paddingRight
                    // The ink, without the empty space at the sides of the first and last character.
                    val ink = Rect().also { text.paint.getTextBounds(text.text.toString(), 0, text.text.length, it) }
                    val needs = ink.width()
                    if (needs > room || text.layout.height > text.height || text.layout.lineCount != 1)
                        cutOff += "${text.text} at $w×$h: needs $needs×${text.layout.height}, has $room×${text.height}, ${text.layout.lineCount} lines"
                }
            }
            y += h + 12
        }
        File("build/screenshots").mkdirs()
        File("build/screenshots/$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(cutOff.joinToString("\n", "Cut off:\n"), cutOff.isEmpty())
    }

    private fun View.numbers(): List<TextView> = when {
        this is TextView && id == R.id.widget_number -> listOf(this)
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).numbers() }
        else -> emptyList()
    }
}

private class TestWidget(private val content: @Composable () -> Unit) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { content() }
}
