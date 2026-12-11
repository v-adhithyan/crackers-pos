package com.reachtechlabs.crackers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InventoryCsvTest {
    @Test
    fun roundTripsNamesWithCommasQuotesAndLineBreaks() {
        val items = listOf(
            InventoryItem(1, "Mixed Case, 4\"\r\nSecond line", 10.0, 9.5),
            InventoryItem(2, "  தமிழ்\n\"  ", 0.0, 20.0)
        )
        val csv = buildString { writeInventoryCsv(items, this) }
        assertEquals(items, parseInventoryCsv(csv))
    }

    @Test
    fun readsLegacyUnquotedNamesWithInchMarks() {
        assertEquals(
            listOf(InventoryItem(14, "4\" GLD Lakshmi", 0.0, 60.0)),
            parseInventoryCsv("\uFEFF14,4\" GLD Lakshmi,0.0,60.0")
        )
    }

    @Test
    fun rejectsInvalidRowsAfterValidRows() {
        val firstRow = "1,First,4,3\n"
        for (badRow in listOf("2,Second,4,NaN", "bad,Second,4,3", "2,Second,4", "2,\"unclosed,4,3")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                parseInventoryCsv(firstRow + badRow)
            }
            assertEquals(true, error.message.orEmpty().startsWith("CSV row 2"))
        }
    }
}
