package com.reachtechlabs.crackers

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AuditLogger {
    fun log(
        context: Context,
        activityName: String,
        message: String,
    ) {
        val logFilePath = getLogFilePath(context)
        val startTime = getCurrentTime()

        // Log the start message
        val deviceId = PreferenceManager(context).getDeviceName()
        val startLog = formatLogMessage(activityName, deviceId!!, startTime, message)
        appendLog(logFilePath, startLog)
    }

    private fun getCurrentTime(): String {
        val sdf = SimpleDateFormat("dd-mm-yyyy HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun formatLogMessage(activityName: String, deviceName: String, dateTime: String, message: String): String {
        return "[$dateTime] [device: $deviceName] $activityName: $message"
    }

    private fun getLogFilePath(context: Context): String {
        val logDir = File(context.getExternalFilesDir(null), "AuditLogs")
        if(!logDir.exists()) {
            logDir.mkdirs()
        }
        return File(logDir, "audit_log.txt").absolutePath
    }

    private fun appendLog(filePath: String, message: String) {
        println("file path adhi $filePath")
        try {
            FileOutputStream(filePath, true).use { fos ->
                fos.write("$message\n".toByteArray())
            }
        } catch (e: IOException) {
            Log.e("AuditLogger", "Error while writing to log file: ${e.message}")
        }
    }
}
