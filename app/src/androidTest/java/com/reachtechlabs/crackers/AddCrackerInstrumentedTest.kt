package com.reachtechlabs.crackers

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddCrackerInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val automation = instrumentation.uiAutomation

    @Test
    fun invalidValuesAndDuplicateIdKeepTheFormOpenWithoutChangingInventory() {
        val info = automation.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        automation.serviceInfo = info
        val dao = AppDatabase.getDatabase(context).inventoryDao()
        val existing = InventoryItem(2147100003, "Existing cracker", 15.0, 10.0)
        val previous = runBlocking { dao.getItemById(existing.id) }
        try {
            runBlocking { dao.upsertAll(listOf(existing)) }
            ActivityScenario.launch(InventoryActivity::class.java).use { scenario ->
                scenario.onActivity { it.findViewById<View>(R.id.addInventoryItem).performClick() }
                enter(R.id.itemIdEditText, "2147483648")
                enter(R.id.itemNameEditText, "Replacement cracker")
                enter(R.id.itemMrpEditText, "1..2")
                enter(R.id.itemSellingPriceEditText, "20.00")
                save()

                awaitError(R.id.itemIdEditText, R.string.cracker_id_invalid)
                awaitError(R.id.itemMrpEditText, R.string.inventory_price_invalid)

                enter(R.id.itemIdEditText, existing.id.toString())
                enter(R.id.itemMrpEditText, "25.00")
                save()
                awaitError(R.id.itemIdEditText, R.string.inventory_duplicate_cracker_id)

                assertTrue(awaitNode("android:id/button1").isVisibleToUser)
                assertEquals(existing, runBlocking { dao.getItemById(existing.id) })
            }
        } finally {
            runBlocking {
                if (previous == null) dao.deleteItem(existing) else dao.updateItem(previous)
            }
        }
    }

    private fun enter(viewId: Int, text: String) {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val field = awaitNode(context.resources.getResourceName(viewId))
        assertTrue(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
    }

    private fun save() {
        val button = awaitNode("android:id/button1") { it.isEnabled }
        assertTrue(button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun awaitError(viewId: Int, message: Int) {
        awaitNode(context.resources.getResourceName(viewId)) {
            it.error?.toString() == context.getString(message)
        }
    }

    private fun awaitNode(
        viewId: String,
        matches: (AccessibilityNodeInfo) -> Boolean = { true }
    ): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < deadline) {
            automation.rootInActiveWindow?.findAccessibilityNodeInfosByViewId(viewId)
                ?.firstOrNull(matches)?.let { return it }
            SystemClock.sleep(25)
        }
        error("Expected state not reached for $viewId")
    }
}
