package com.reachtechlabs.crackers

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PreferenceManager(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun setDeviceName(deviceName: String) {
        val editor = prefs.edit()
        editor.putString("device_name", deviceName)
        editor.apply()
    }

    fun getDeviceName(): String? {
        return prefs.getString("device_name", "aid")
    }

    fun isDeviceNameSet(): Boolean {
        return prefs.contains("device_name")
    }
}

fun getReadableDateTime(millis: Long, omitTime: Boolean = false): String {
    val timeFormat = if (omitTime) "" else "HH:mm:ss"
    val formatter = SimpleDateFormat("dd-MM-yyyy $timeFormat", Locale.getDefault())
    return formatter.format(Date(millis))
}

fun convertDateToMillis(dateString: String): Long {
    val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
    val date = dateFormat.parse(dateString)
    if (date != null) {
        return date.time
    } else return 0L
}
internal fun AppCompatActivity.configureToolbar(@IdRes toolbarId: Int) {
    val toolbar = findViewById<Toolbar>(toolbarId)
    setSupportActionBar(toolbar)
    supportActionBar?.setDisplayHomeAsUpEnabled(true)
    toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
}

internal fun formatRupees(amount: Double): String = "₹%,.2f".format(Locale("en", "IN"), amount)
