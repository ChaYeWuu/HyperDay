package com.chayewuu.hypermatter.widget

import com.chayewuu.hypermatter.data.CategoryStore
import com.chayewuu.hypermatter.data.CountdownEvent
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetCountModeTest {
    private val now = LocalDate.of(2026, 12, 7)
    private val anniversary = CountdownEvent(
        id = "anniversary", title = "anniversary", epochDay = LocalDate.of(2020, 12, 21).toEpochDay(),
        category = CategoryStore.ID_ANNIVERSARY, repeatType = 4,
    )

    @Test fun anniversaryDefaultsToRealElapsedDays() {
        val count = widgetCount(anniversary, now = now)
        assertTrue(count.elapsed)
        assertEquals(2177L, count.days)
        assertEquals(14L, widgetCount(anniversary, WidgetCountMode.NEXT_OCCURRENCE, now).days)
    }

    @Test fun futureStartIsNotNegativeElapsed() {
        val future = anniversary.copy(epochDay = now.plusDays(20).toEpochDay())
        val count = widgetCount(future, WidgetCountMode.ELAPSED, now)
        assertFalse(count.elapsed)
        assertEquals(20L, count.days)
        assertEquals(20L, count.difference)
    }

    @Test fun futureAnniversaryNeverOccursBeforeItsActualStart() {
        val start = now.plusYears(2).plusDays(20)
        val future = anniversary.copy(epochDay = start.toEpochDay())
        WidgetCountMode.entries.forEach { mode ->
            val count = widgetCount(future, mode, now)
            assertFalse(count.elapsed)
            assertEquals(start.toEpochDay() - now.toEpochDay(), count.days)
            assertEquals(start.toEpochDay() - now.toEpochDay(), count.difference)
        }
    }

    @Test fun birthdayDefaultRemainsNextOccurrence() {
        val birthday = anniversary.copy(category = CategoryStore.ID_BIRTHDAY)
        assertFalse(widgetCount(birthday, now = now).elapsed)
        assertEquals(14L, widgetCount(birthday, now = now).days)
    }

    @Test fun rectangularContentGetsSymmetricSquareInsets() {
        assertEquals(SquareCardInsets(15f, 0f, 170f), squareCardInsets(200f, 170f))
        assertEquals(SquareCardInsets(0f, 15f, 170f), squareCardInsets(170f, 200f))
        assertEquals(SquareCardInsets(0f, 0f, 170f), squareCardInsets(170f, 170f))
    }

    @Test fun countModeIsIndependentPerInstanceAndClearedOnDelete() {
        val context = RuntimeEnvironment.getApplication()
        val first = 92_001
        val second = 92_002
        try {
            WidgetPrefs.setCountMode(context, first, WidgetCountMode.ELAPSED)
            WidgetPrefs.setCountMode(context, second, WidgetCountMode.NEXT_OCCURRENCE)
            WidgetPrefs.setInstanceBinding(context, first, "new-event")
            assertEquals(WidgetCountMode.ELAPSED, WidgetPrefs.getCountMode(context, first))
            assertEquals(WidgetCountMode.NEXT_OCCURRENCE, WidgetPrefs.getCountMode(context, second))
            WidgetPrefs.clearInstanceBinding(context, first)
            assertEquals(WidgetCountMode.FOLLOW_EVENT, WidgetPrefs.getCountMode(context, first))
        } finally {
            WidgetPrefs.clearInstanceBinding(context, first)
            WidgetPrefs.clearInstanceBinding(context, second)
        }
    }
}
