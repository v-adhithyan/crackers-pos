package com.reachtechlabs.crackers

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaAdjustmentsInstrumentedTest {
    @Test
    fun requiresABillOnTheSelectedDayAndConfirmationToReplace() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val day = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 12)
        }
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            db.billDao().insertBill(Bill(items = "Test", totalAmount = 20.0, date = day.timeInMillis - 1))
            assertEquals(TaSaveResult.NoBills, db.saveTaAdjustment(day, 0.75))
            assertEquals(emptyList<Ta>(), db.taDao().getAllTa())

            db.billDao().insertBill(Bill(items = "Test", totalAmount = 20.0, date = day.timeInMillis))
            assertEquals(TaSaveResult.Saved, db.saveTaAdjustment(day, 0.75))
            val original = db.taDao().getAllTa().single()

            assertEquals(TaSaveResult.ConfirmReplacement(original), db.saveTaAdjustment(day, 2.0))
            assertEquals(original, db.taDao().getAllTa().single())
            assertEquals(TaSaveResult.Saved, db.saveTaAdjustment(day, 2.0, original))
            assertEquals(original.copy(am = 2.0), db.taDao().getAllTa().single())
            assertEquals(
                TaSaveResult.ConfirmReplacement(original.copy(am = 2.0)),
                db.saveTaAdjustment(day, 3.0, original)
            )
        } finally {
            db.close()
        }
    }
}
