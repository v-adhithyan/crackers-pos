package com.reachtechlabs.crackers

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class PreferenceManager(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun setDeviceName(deviceName: String) {
        val editor = prefs.edit()
        editor.putString("device_name", deviceName)
        editor.apply()
    }

    fun getDeviceName(): String {
        val savedName = prefs.getString("device_name", null)
        if (!savedName.isNullOrBlank()) return savedName

        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        return "pos-${androidId?.takeIf { it.isNotBlank() } ?: getFallbackDeviceId()}"
    }

    private fun getFallbackDeviceId(): String = synchronized(PreferenceManager::class.java) {
        prefs.getString("fallback_device_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("fallback_device_id", it).apply()
        }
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

internal fun AppCompatActivity.configureToolbar(@IdRes toolbarId: Int) {
    val toolbar = findViewById<Toolbar>(toolbarId)
    setSupportActionBar(toolbar)
    supportActionBar?.setDisplayHomeAsUpEnabled(true)
    toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
}

internal fun formatRupees(amount: Double): String = "₹%,.2f".format(Locale("en", "IN"), amount)
