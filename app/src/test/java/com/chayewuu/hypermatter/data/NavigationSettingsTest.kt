package com.chayewuu.hypermatter.data

import android.content.Context
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NavigationSettingsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun clearPreferences() {
        context.getSharedPreferences("hypermatter_settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun floatingAndGlassAreIndependentAndPersist() {
        val settings = SettingsStore(context)
        settings.setFloatingBottomBar(true)
        settings.setGlassBottomBar(false)
        val restored = SettingsStore(context)
        assertTrue(restored.floatingBottomBar.value)
        assertFalse(restored.glassBottomBar.value)
        restored.setFloatingBottomBar(false)
        restored.setGlassBottomBar(true)
        assertFalse(SettingsStore(context).floatingBottomBar.value)
        assertTrue(SettingsStore(context).glassBottomBar.value)
    }

    @Test fun legacyStyleSeedsNavigationOnceOnly() {
        context.getSharedPreferences("hypermatter_settings", Context.MODE_PRIVATE)
            .edit().putInt("app_style", SettingsStore.STYLE_LIQUID_GLASS).commit()
        val settings = SettingsStore(context)
        assertTrue(settings.floatingBottomBar.value)
        assertTrue(settings.glassBottomBar.value)
        settings.setAppStyle(SettingsStore.STYLE_CLASSIC)
        assertTrue(SettingsStore(context).floatingBottomBar.value)
        assertTrue(SettingsStore(context).glassBottomBar.value)
    }

    @Test fun laterCardStyleChangesDoNotChangeNavigation() {
        val settings = SettingsStore(context)
        settings.setAppStyle(SettingsStore.STYLE_LIQUID_GLASS)
        val restored = SettingsStore(context)
        assertFalse(restored.floatingBottomBar.value)
        assertFalse(restored.glassBottomBar.value)
    }
}
