package com.reachtechlabs.crackers

import androidx.room.withTransaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun netDailySales(
    bills: List<DailySales>,
    adjustments: List<Ta>,
    timeZone: TimeZone = TimeZone.getDefault()
): List<DailySales> {
    val formatter = taDateFormat(timeZone)
    val adjustmentsByDate = adjustments.byDay()
    return bills.groupBy { formatter.format(Date(it.date)) }
        .map { (day, entries) ->
            DailySales(
                date = checkNotNull(formatter.parse(day)).time,
                totalSales = entries.sumOf { it.totalSales } - (adjustmentsByDate[day]?.am ?: 0.0)
            )
        }
        .sortedByDescending { it.date }
}

internal sealed interface TaSaveResult {
    data object NoBills : TaSaveResult
    data object Saved : TaSaveResult
    data class ConfirmReplacement(val previous: Ta) : TaSaveResult
}

internal suspend fun AppDatabase.saveTaAdjustment(
    day: Calendar,
    amount: Double,
    confirmed: Ta? = null
): TaSaveResult = withTransaction {
    require(amount.isFinite() && amount > 0)
    val start = (day.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
    if (!billDao().hasBillsBetween(start.timeInMillis, end.timeInMillis)) {
        return@withTransaction TaSaveResult.NoBills
    }
    val date = taDateFormat(day.timeZone).format(day.time)
    val dao = taDao()
    val previous = dao.getAllTa().byDay()[date]
    if (previous != null && previous != confirmed) {
        return@withTransaction TaSaveResult.ConfirmReplacement(previous)
    }
    if (previous == null) {
        dao.insertTa(Ta(date = date, am = amount))
    } else {
        dao.updateTa(previous.copy(am = amount))
    }
    TaSaveResult.Saved
}

private fun taDateFormat(timeZone: TimeZone) =
    SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { this.timeZone = timeZone }

// Older entries can have a trailing space and locale-specific digits.
private fun List<Ta>.byDay(): Map<String, Ta> = sortedBy { it.id }.associateBy { entry ->
    entry.date.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
}
