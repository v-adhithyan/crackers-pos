package com.reachtechlabs.crackers

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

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

suspend fun importNewItemsFromCsv(context: Context, inventoryDao: InventoryDao) {
    val inputStream = context.assets.open("inventory.csv")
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
                        name = tokens[1],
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
