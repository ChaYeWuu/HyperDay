package com.chayewuu.hypermatter.widget

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.chayewuu.hypermatter.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetCardLayoutTest {
    @Test fun numberAndDirectionOwnSeparateFullWidthRows() {
        val context = RuntimeEnvironment.getApplication()
        val root = LayoutInflater.from(context).inflate(R.layout.widget_card, FrameLayout(context), false)
        val number = root.findViewById<TextView>(R.id.widget_days)
        val unit = root.findViewById<TextView>(R.id.widget_days_unit)
        assertSame(number.parent, unit.parent)
        assertEquals(LinearLayout.VERTICAL, (number.parent as LinearLayout).orientation)
        assertEquals(android.view.ViewGroup.LayoutParams.MATCH_PARENT, number.layoutParams.width)
        assertEquals(android.view.ViewGroup.LayoutParams.MATCH_PARENT, unit.layoutParams.width)
        assertEquals(1, number.maxLines)
        assertEquals(1, unit.maxLines)
        assertTrue(number.includeFontPadding)
    }

    @Test fun compactSquaresFitFullLunarDateAndCountsAtEnlargedFontScales() {
        val context = RuntimeEnvironment.getApplication()
        val density = context.resources.displayMetrics.density
        for (side in listOf(130f, 149f, 170f, 220f)) {
            for (fontScale in listOf(1f, 1.3f, 1.5f)) {
                for (count in listOf("487", "8054", "12345", "123456", "今天")) {
                    for (dateText in listOf("始于 2025年8月7日", "始于 农历2004年十月廿九", "始于 农历2004年闰十一月廿九")) {
                    val root = LayoutInflater.from(context).inflate(R.layout.widget_card, FrameLayout(context), false)
                    val sizes = cardTextSizes(side, density, density * fontScale, count, dateText)
                    val card = root.findViewById<LinearLayout>(R.id.widget_card_box)
                    card.setPadding(sizes.paddingPx, sizes.paddingPx, sizes.paddingPx, sizes.paddingPx)
                    val number = root.findViewById<TextView>(R.id.widget_days)
                    val unit = root.findViewById<TextView>(R.id.widget_days_unit)
                    val title = root.findViewById<TextView>(R.id.widget_title)
                    val date = root.findViewById<TextView>(R.id.widget_date)
                    title.text = "My birthday"
                    date.text = dateText
                    number.text = count
                    unit.text = "天 · 已过"
                    listOf(title to sizes.titlePx, date to sizes.datePx,
                        number to sizes.numberPx, unit to sizes.unitPx).forEach { (view, size) ->
                        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                    }
                    val sidePx = (side * density).toInt()
                    val spec = View.MeasureSpec.makeMeasureSpec(sidePx, View.MeasureSpec.EXACTLY)
                    root.measure(spec, spec)
                    root.layout(0, 0, sidePx, sidePx)
                    val label = "side=$side scale=$fontScale number=$count date=$dateText"
                    assertTrue(label, date.lineCount in 1..2)
                    assertEquals(label, dateText.length, date.layout.getLineEnd(date.lineCount - 1))
                    for (line in 0 until date.lineCount) {
                        assertEquals(label, 0, date.layout.getEllipsisCount(line))
                        assertTrue(label, date.layout.getLineWidth(line) <= date.width + 1f)
                    }
                    assertEquals(label, 1, number.lineCount)
                    assertEquals(label, 1, unit.lineCount)
                    assertTrue(label, number.paint.measureText(count) <= number.width + 1f)
                    assertTrue(label, unit.paint.measureText(unit.text.toString()) <= unit.width + 1f)
                    val group = number.parent as LinearLayout
                    assertTrue(label, title.top >= card.paddingTop)
                    assertTrue(label, group.bottom <= card.height - card.paddingBottom)
                    val metrics = number.paint.fontMetrics
                    val fontBounds = "$label baseline=${number.baseline} top=${metrics.top} bottom=${metrics.bottom} height=${number.height} size=${number.textSize}"
                    assertTrue(fontBounds, number.baseline + metrics.top >= -1f)
                    assertTrue(fontBounds, number.baseline + metrics.bottom <= number.height + 1f)
                    }
                }
            }
        }
    }

    @Test fun longCountsOnlyReduceNumberWidthNotEventTitle() {
        val ordinary = cardTextSizes(170f, 1f, 1f, "487")
        val longCount = cardTextSizes(170f, 1f, 1f, "123456789")
        assertEquals(ordinary.titlePx, longCount.titlePx, 0f)
        assertEquals(ordinary.datePx, longCount.datePx, 0f)
        assertEquals(ordinary.unitPx, longCount.unitPx, 0f)
        assertTrue(longCount.numberPx <= ordinary.numberPx)
    }
}
