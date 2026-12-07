package com.chayewuu.hypermatter.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Binding compatibility rules:
 *  - old card widgets (no per-instance key) keep the legacy global default;
 *  - explicit per-instance auto is stored as a sentinel and never follows
 *    the legacy global afterwards;
 *  - minimal widgets never inherit the card-only global default;
 *  - the card direction unit is 天后 / 天前 / 今天.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetBindingTest {

    @Test
    fun unboundCardUsesLegacyGlobal() {
        assertEquals(
            "legacy-event",
            WidgetPrefs.resolveCardBinding(null, "legacy-event"),
        )
        assertNull(WidgetPrefs.resolveCardBinding(null, null))
    }

    @Test
    fun configuredAutoDoesNotFollowLegacyGlobal() {
        assertNull(
            WidgetPrefs.resolveCardBinding(WidgetPrefs.BINDING_AUTO, "legacy-event"),
        )
    }

    @Test
    fun configuredEventWinsOverLegacyGlobal() {
        assertEquals(
            "own-event",
            WidgetPrefs.resolveCardBinding("own-event", "legacy-event"),
        )
    }

    @Test
    fun minimalNeverInheritsLegacyGlobal() {
        assertNull(WidgetPrefs.resolveMinimalBinding(null))
        assertNull(WidgetPrefs.resolveMinimalBinding(WidgetPrefs.BINDING_AUTO))
        assertEquals("own-event", WidgetPrefs.resolveMinimalBinding("own-event"))
    }

    @Test
    fun dayDirectionClassifiesPastTodayAndFuture() {
        assertEquals(DayDirection.BEFORE, dayDirection(-12))
        assertEquals(DayDirection.TODAY, dayDirection(0))
        assertEquals(DayDirection.AFTER, dayDirection(12))
    }

    @Test
    fun perInstanceBindingsAreIsolatedAndCleared() {
        val context = RuntimeEnvironment.getApplication()
        val first = 91_001
        val second = 91_002
        WidgetPrefs.clearInstanceBinding(context, first)
        WidgetPrefs.clearInstanceBinding(context, second)
        try {
            WidgetPrefs.setInstanceBinding(context, first, "event-a")
            WidgetPrefs.setInstanceBinding(context, second, null)

            assertEquals("event-a", WidgetPrefs.getInstanceBinding(context, first))
            assertEquals(
                WidgetPrefs.BINDING_AUTO,
                WidgetPrefs.getInstanceBinding(context, second),
            )
            assertEquals(
                "event-a",
                WidgetPrefs.resolveCardEventId(context, first),
            )
            assertNull(WidgetPrefs.resolveCardEventId(context, second))
            assertNull(WidgetPrefs.resolveMinimalEventId(context, second))

            WidgetPrefs.clearInstanceBinding(context, first)
            assertNull(WidgetPrefs.getInstanceBinding(context, first))
        } finally {
            WidgetPrefs.clearInstanceBinding(context, first)
            WidgetPrefs.clearInstanceBinding(context, second)
        }
    }
}
