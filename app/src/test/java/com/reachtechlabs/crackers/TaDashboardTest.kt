package com.reachtechlabs.crackers

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class TaDashboardTest {
    @Test
    fun onlyDaysWithBillsContributeToNetSales() {
        val zone = TimeZone.getTimeZone("Asia/Kolkata")
        val firstDay = Calendar.getInstance(zone).apply {
            clear()
            set(2026, Calendar.DECEMBER, 10)
        }.timeInMillis
        val nextDay = firstDay + 86_400_000
        val bills = listOf(
            DailySales(firstDay + 1000, 100.0),
            DailySales(firstDay + 2000, 50.0),
            DailySales(nextDay, 70.0)
        )
        val adjustments = listOf(
            Ta(1, "١٠-١٢-٢٠٢٦ ", 0.75),
            Ta(2, "11-12-2026 ", 20.0),
            Ta(3, "12-12-2026 ", 200.0)
        )

        val rows = netDailySales(bills, adjustments, zone)

        assertEquals(listOf(DailySales(nextDay, 50.0), DailySales(firstDay, 149.25)), rows)
        assertEquals(199.25, rows.sumOf { it.totalSales }, 0.0)
    }
}
