package com.reachtechlabs.crackers

import android.os.SystemClock
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BillQuantityInstrumentedTest {
    private val sparklers = InventoryItem(2147100001, "Test sparklers", 15.0, 10.0)
    private val fountains = InventoryItem(2147100002, "Test fountains", 30.0, 25.0)

    @Test
    fun mergeEditCancelAndDeleteUpdateTheVisibleBill() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dao = AppDatabase.getDatabase(context).inventoryDao()
        val products = listOf(sparklers, fountains)
        val previous = runBlocking { products.map { dao.getItemById(it.id) } }
        try {
            runBlocking { dao.upsertAll(products) }
            ActivityScenario.launch(BillActivity::class.java).use { scenario ->
                addItem(scenario, sparklers, 5)
                addItem(scenario, fountains, 2)
                addItem(scenario, sparklers, 1)

                scenario.onActivity { activity ->
                    val rows = activity.findViewById<LinearLayout>(R.id.billItems)
                    assertEquals(2, rows.childCount)
                    assertEquals("6 × ₹10.00 · ₹60.00", rows.getChildAt(0).summary())
                    assertTotal(activity, "₹110.00")

                    val first = rows.getChildAt(0)
                    first.findViewById<View>(R.id.editBillLine).performClick()
                    val input = first.findViewById<EditText>(R.id.draftQuantity)
                    assertEquals("6", input.text.toString())
                    input.setText("3")
                    first.findViewById<View>(R.id.cancelBillQuantity).performClick()
                    assertFalse(first.findViewById<View>(R.id.draftQuantityEditor).isVisible)
                    assertEquals("6 × ₹10.00 · ₹60.00", first.summary())
                    assertTotal(activity, "₹110.00")

                    first.findViewById<View>(R.id.editBillLine).performClick()
                    input.setText("0")
                    first.findViewById<View>(R.id.saveBillQuantity).performClick()
                    assertTrue(first.findViewById<View>(R.id.draftQuantityEditor).isVisible)
                    assertNotNull(first.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.draftQuantityField).error)
                    input.setText("3")
                    first.findViewById<View>(R.id.saveBillQuantity).performClick()
                    assertEquals("3 × ₹10.00 · ₹30.00", rows.getChildAt(0).summary())
                    assertTotal(activity, "₹80.00")

                    rows.getChildAt(0).findViewById<View>(R.id.deleteBillLine).performClick()
                    assertEquals(1, rows.childCount)
                    assertEquals("2 × ₹25.00 · ₹50.00", rows.getChildAt(0).summary())
                    assertTotal(activity, "₹50.00")

                    rows.getChildAt(0).findViewById<View>(R.id.deleteBillLine).performClick()
                    assertEquals(0, rows.childCount)
                    assertTotal(activity, "₹0.00")
                    assertTrue(activity.findViewById<View>(R.id.billEmpty).isVisible)
                    assertFalse(activity.findViewById<View>(R.id.printBillButton).isEnabled)
                }
            }
        } finally {
            runBlocking {
                products.zip(previous).forEach { (product, original) ->
                    if (original == null) dao.deleteItem(product) else dao.updateItem(original)
                }
            }
        }
    }

    private fun addItem(scenario: ActivityScenario<BillActivity>, product: InventoryItem, quantity: Int) {
        scenario.onActivity { activity ->
            activity.findViewById<EditText>(R.id.itemIdInput).setText(product.id.toString())
            activity.findViewById<View>(R.id.searchButton).performClick()
        }
        val deadline = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < deadline) {
            var added = false
            scenario.onActivity { activity ->
                if (activity.findViewById<View>(R.id.quantityRow).isVisible) {
                    activity.findViewById<EditText>(R.id.quantityInput).setText(quantity.toString())
                    activity.findViewById<View>(R.id.addItemButton).performClick()
                    added = true
                }
            }
            if (added) return
            SystemClock.sleep(25)
        }
        error("Product lookup did not complete for ${product.id}")
    }

    private fun View.summary() = findViewById<TextView>(R.id.draftItemSummary).text.toString()

    private fun assertTotal(activity: BillActivity, expected: String) {
        assertEquals("Total  $expected", activity.findViewById<TextView>(R.id.billTotal).text.toString())
    }
}
