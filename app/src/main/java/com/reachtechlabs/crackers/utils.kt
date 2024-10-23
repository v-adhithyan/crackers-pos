package com.reachtechlabs.crackers

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Function to import CSV data from the assets folder into the Room database
suspend fun importCsvFromAssets(context: Context, inventoryDao: InventoryDao) {
    withContext(Dispatchers.IO) { // Run on the IO thread
        try {
            // Open the CSV file from assets
            val inputStream = context.assets.open("inventory.csv")
            val reader = BufferedReader(InputStreamReader(inputStream))
            reader.useLines { lines ->
                lines.forEach { line ->
                    val tokens = line.split(",")
                    if (tokens.size == 4) {
                        println("import csv: tokens " +
                                 tokens);
                        val inventoryItem = InventoryItem(
                            id = tokens[0].toInt(),
                            name = tokens[1],
                            mrp = tokens[2].toDouble(),
                            sellingPrice = tokens[3].toDouble()
                        )
                        // Insert the inventory item into the database
                        inventoryDao.insert(inventoryItem)
                    }
                }
            }
            reader.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

suspend fun importNewItemsFromCsv(context: Context, inventoryDao: InventoryDao, ins: InputStream? = null) {
    val inputStream = ins ?: context.assets.open("inventory.csv")
    inputStream.bufferedReader().useLines { lines ->
        lines.forEach { line ->
            val tokens = line.split(",")
            if (tokens.size == 4) {
                println("new items: tokens " +
                        tokens);
                val itemId = tokens[0].toInt()
                val existingItem = inventoryDao.getItemById(itemId)
                if(existingItem == null) {
                    val inventoryItem = InventoryItem(
                        id = tokens[0].toInt(),
                        name = tokens[1].uppercase(),
                        mrp = tokens[2].toDouble(),
                        sellingPrice = tokens[3].toDouble()
                    );
                    // Insert the inventory item into the database
                    inventoryDao.insert(inventoryItem)
                }
            }
        }
    }
}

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