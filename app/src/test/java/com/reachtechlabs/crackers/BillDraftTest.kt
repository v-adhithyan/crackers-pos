package com.reachtechlabs.crackers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillDraftTest {
    private val sparklers = InventoryItem(1, "Sparklers", 15.0, 10.0)
    private val fountains = InventoryItem(2, "Fountains", 30.0, 25.0)

    @Test
    fun sameProductAndPriceAddsToFirstRowAfterOtherItems() {
        val draft = BillDraft()
        draft.add(sparklers, 5)
        draft.add(fountains, 2)

        assertTrue(draft.add(sparklers, 1))

        assertEquals(listOf(BillLine(sparklers, 6), BillLine(fountains, 2)), draft.lines)
        assertEquals(110.0, draft.total, 0.0)
    }

    @Test
    fun sameProductAtDifferentPriceKeepsSeparateRows() {
        val draft = BillDraft()
        val repriced = sparklers.copy(sellingPrice = 12.0)
        draft.add(sparklers, 5)
        draft.add(repriced, 1)
        draft.add(sparklers, 1)

        assertEquals(listOf(BillLine(sparklers, 6), BillLine(repriced, 1)), draft.lines)
        assertEquals(72.0, draft.total, 0.0)
    }

    @Test
    fun editingReplacesQuantityAndDeletingUpdatesTheSavedBill() {
        val draft = BillDraft()
        draft.add(sparklers, 5)
        draft.add(fountains, 1)
        assertTrue(draft.setQuantity(1, 3))
        draft.remove(0)

        val bill = draft.toBill(date = 1000, discountRate = 0.2)

        assertEquals(listOf(BillLine(fountains, 3)), draft.lines)
        assertEquals(75.0, draft.total, 0.0)
        assertEquals("1. Fountains: ₹25.0 * 3 = ₹75.0\n", bill.items)
        assertEquals(60.0, bill.totalAmount, 0.0)
        assertEquals(15.0, bill.discount, 0.0)

        draft.remove(0)
        assertTrue(draft.lines.isEmpty())
        assertEquals(0.0, draft.total, 0.0)
    }

    @Test
    fun rejectsInvalidQuantitiesAndOverflowWithoutChangingDraft() {
        val draft = BillDraft()
        assertFalse(draft.add(sparklers, 0))
        assertTrue(draft.add(sparklers, Int.MAX_VALUE))
        assertFalse(draft.add(sparklers, 1))
        assertFalse(draft.setQuantity(0, -1))

        assertEquals(listOf(BillLine(sparklers, Int.MAX_VALUE)), draft.lines)
    }
}
