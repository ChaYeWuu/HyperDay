package com.chayewuu.hypermatter.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** All bindings are per instance; obsolete global preferences are ignored. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetBindingTest {

    @Test
    fun unconfiguredAndExplicitAutoResolveToAuto() {
        assertNull(WidgetPrefs.resolveInstanceBinding(null))
        assertNull(WidgetPrefs.resolveInstanceBinding(WidgetPrefs.BINDING_AUTO))
        assertEquals("own-event", WidgetPrefs.resolveInstanceBinding("own-event"))
    }

    @Test
    fun obsoleteGlobalPreferenceIsIgnoredByBothWidgetKinds() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("hypermatter_widgets", android.content.Context.MODE_PRIVATE)
        val id = 91_003
        WidgetPrefs.clearInstanceBinding(context, id)
        prefs.edit().putString("single_event_id", "obsolete-event")
            .putBoolean("instance_binding_migrated", true).apply()
        try {
            assertNull(WidgetPrefs.resolveCardEventId(context, id))
            assertNull(WidgetPrefs.resolveMinimalEventId(context, id))
            WidgetPrefs.setInstanceBinding(context, id, "own-event")
            assertEquals("own-event", WidgetPrefs.resolveCardEventId(context, id))
            assertEquals("own-event", WidgetPrefs.resolveMinimalEventId(context, id))
        } finally {
            WidgetPrefs.clearInstanceBinding(context, id)
            prefs.edit().remove("single_event_id").apply()
        }
    }

    @Test
    fun oldGlobalMigratesOnlyToExistingUnconfiguredCardsOnce() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("hypermatter_widgets", android.content.Context.MODE_PRIVATE)
        val old = 91_004
        val own = 91_005
        val auto = 91_006
        val fresh = 91_007
        val ids = intArrayOf(old, own, auto, fresh)
        ids.forEach { WidgetPrefs.clearInstanceBinding(context, it) }
        prefs.edit().remove("instance_binding_migrated").putString("single_event_id", "old-event").apply()
        WidgetPrefs.setInstanceBinding(context, own, "own-event")
        WidgetPrefs.setInstanceBinding(context, auto, null)
        try {
            WidgetPrefs.migrateLegacyCardBindings(context, intArrayOf(old, own, auto))
            assertEquals("old-event", WidgetPrefs.resolveCardEventId(context, old))
            assertEquals("own-event", WidgetPrefs.resolveCardEventId(context, own))
            assertNull(WidgetPrefs.resolveCardEventId(context, auto))
            assertNull(WidgetPrefs.resolveCardEventId(context, fresh))
            assertNull(prefs.getString("single_event_id", null))
            // A stale old key appearing later must not affect new instances.
            prefs.edit().putString("single_event_id", "later-event").apply()
            WidgetPrefs.migrateLegacyCardBindings(context, intArrayOf(fresh))
            assertNull(WidgetPrefs.resolveCardEventId(context, fresh))
            assertEquals("old-event", WidgetPrefs.resolveCardEventId(context, old))
        } finally {
            ids.forEach { WidgetPrefs.clearInstanceBinding(context, it) }
            prefs.edit().remove("single_event_id").remove("instance_binding_migrated").apply()
        }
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
