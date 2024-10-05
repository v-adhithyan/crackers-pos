package com.reachtechlabs.crackers

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch


class MainActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private lateinit var inventoryDao: InventoryDao


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initDb()

        // Find the button by ID
        val billButton = findViewById<Button>(R.id.billButton)

        // Set an OnClickListener to the button
        billButton.setOnClickListener {
            // Open BillActivity
            val intent = Intent(this, BillActivity::class.java)
            startActivity(intent)
        }

        // Find the button by ID
        val inventoryButton = findViewById<Button>(R.id.inventoryButton)

        // Set an OnClickListener to the button
        inventoryButton.setOnClickListener {
            // Open BillActivity
            val intent = Intent(this, InventoryActivity::class.java)
            startActivity(intent)
        }

        val dashboardButton = findViewById<Button>(R.id.dashboardButton)
        dashboardButton.setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            startActivity(intent)
        }
    }

    private fun initDb() {
        db = AppDatabase.getDatabase(this)
        inventoryDao = db.inventoryDao()
        lifecycleScope.launch {
            val csvHash = generateCsvHash()
            val storedHash = getStoredCsvHash()
            if (csvHash != storedHash) {
                importNewItemsFromCsv(this@MainActivity, inventoryDao)
                saveCsvHash(csvHash)
                Toast.makeText(
                    this@MainActivity,
                    "Inventory imported successfully..",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(this@MainActivity, "Inventory already imported..", Toast.LENGTH_LONG)
                    .show()
            }
        }
    }

    private fun getStoredCsvHash(): String {
        val sharedPreferences = getSharedPreferences("app_prefs", MODE_PRIVATE)
        return sharedPreferences.getString("csv_hash", "") ?: ""
    }

    private fun saveCsvHash(hash: String) {
        val sharedPreferences = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val editor = sharedPreferences.edit()
        editor.putString("csv_hash", hash)
        editor.apply()
    }

    private fun generateCsvHash(): String {
        val inputStream = assets.open("inventory.csv")
        val csvData = inputStream.bufferedReader().use { it.readText() }
        return csvData.hashCode().toString()
    }
}
