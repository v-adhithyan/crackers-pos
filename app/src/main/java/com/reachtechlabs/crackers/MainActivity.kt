package com.reachtechlabs.crackers

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch


class MainActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private lateinit var inventoryDao: InventoryDao
    private lateinit var preferenceManager: PreferenceManager
    private var tapCount = 0
    private var lastTapTime = 0L
    private val tapThreshold = 1000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById(R.id.mainToolBar))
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
            showTOTPDialog(ProtectedActivity.INVENTORY)
        }

        val dashboardButton = findViewById<Button>(R.id.dashboardButton)
        dashboardButton.setOnClickListener {
            showTOTPDialog(ProtectedActivity.DASHBOARD)
        }
        preferenceManager = PreferenceManager(this)
        AuditLogger.log(this, this.localClassName, "Main activity loaded ..")

        val mainView = findViewById<ConstraintLayout>(R.id.main)
        mainView.setOnClickListener { handleTap() }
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
                Toast.makeText(this@MainActivity, "Hello..", Toast.LENGTH_LONG)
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

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_set_device_name -> {
                showDeviceNameInputDialog()
                true
            }

            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showDeviceNameInputDialog() {
        if (preferenceManager.isDeviceNameSet()) {
            AuditLogger.log(this, "Main activity", "view device name")
            Toast.makeText(this, "Device name: ${preferenceManager.getDeviceName()}", Toast.LENGTH_LONG).show()
        } else {
            AuditLogger.log(this, "Main activity", "set device name")
            val editText = EditText(this)
            editText.hint = "Enter Device Name"

            AlertDialog.Builder(this)
                .setTitle("Set Device Name")
                .setView(editText)
                .setPositiveButton("Save") { _, _ ->
                    val deviceName = editText.text.toString()
                    if (deviceName.isNotEmpty()) {
                        preferenceManager.setDeviceName(deviceName)
                        Toast.makeText(this, "Device name saved ..", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "Device name cannot be empty ..", Toast.LENGTH_LONG)
                            .show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun handleTap() {
        val currentTime = System.currentTimeMillis()
        if(currentTime - lastTapTime > tapThreshold) {
            tapCount = 0
        }
        tapCount++
        lastTapTime = currentTime

        if(tapCount == 5) {
            showTOTPDialog(ProtectedActivity.TA)
            tapCount = 0
        }
        Toast.makeText(this, tapCount.toString(), Toast.LENGTH_LONG).show()
    }
}
