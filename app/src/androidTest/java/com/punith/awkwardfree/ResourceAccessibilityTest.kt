package com.punith.awkwardfree

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ResourceAccessibilityTest {
    private val resources
        get() = InstrumentationRegistry.getInstrumentation().targetContext.run {
            val config = Configuration(this.resources.configuration)
            config.setLocale(Locale.US)
            createConfigurationContext(config).resources
        }

    @Test
    fun singularAndPluralCountsAreFormatted() {
        assertEquals("1 item", resources.getQuantityString(R.plurals.dues_item_count, 1, 1))
        assertEquals("3 items", resources.getQuantityString(R.plurals.dues_item_count, 3, 3))
        assertEquals("1 open tab", resources.getQuantityString(R.plurals.friend_open_tab_count, 1, 1))
        assertEquals("2 open tabs", resources.getQuantityString(R.plurals.friend_open_tab_count, 2, 2))
    }

    @Test
    fun dynamicActionAndBalanceLabelsRemainDescriptive() {
        assertEquals("Add a due", resources.getString(R.string.nav_add_due))
        assertEquals("More actions for Ananya", resources.getString(R.string.friend_more_actions, "Ananya"))
        assertEquals("Remind Ananya", resources.getString(R.string.common_remind_person, "Ananya"))
        assertEquals(
            "Net balance plus ₹500. You're owed ₹500. You owe ₹0. No active payments.",
            resources.getString(R.string.balance_accessibility_positive, "₹500", "₹500", "₹0", "No active payments"),
        )
    }
}
