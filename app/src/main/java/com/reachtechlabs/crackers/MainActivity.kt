package com.reachtechlabs.crackers

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class MainActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private lateinit var inventoryDao: InventoryDao
    private lateinit var preferenceManager: PreferenceManager
    private var tapCount = 0
    private var lastTapTime = 0L
    private val tapThreshold = 1000L
    private val STORAGE_PERMISSION_GRANTED = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById(R.id.mainToolBar))
        configurePrimaryNavigation(R.id.navHome)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        initDb()
        findViewById<Button>(R.id.findBillShortcut).setOnClickListener { showBillLookup() }
        findViewById<Button>(R.id.reprintShortcut).setOnClickListener { showBillLookup(reprint = true) }
        findViewById<Button>(R.id.lastBillShortcut).setOnClickListener {
            lifecycleScope.launch {
                val bill = db.billDao().getLastInsertedBill()
                if (bill == null) {
                    Toast.makeText(this@MainActivity, R.string.home_no_saved_bills, Toast.LENGTH_SHORT).show()
                } else {
                    showSavedBill(bill)
                }
            }
        }
        findViewById<Button>(R.id.priceCheckShortcut).setOnClickListener { showPriceCheck() }
        findViewById<Button>(R.id.inventoryButton).setOnClickListener {
            showTOTPDialog(ProtectedActivity.INVENTORY)
        }
        findViewById<Button>(R.id.dashboardButton).setOnClickListener {
            showTOTPDialog(ProtectedActivity.DASHBOARD)
        }
        preferenceManager = PreferenceManager(this)
        AuditLogger.log(this, this.localClassName, "Main activity loaded ..")

        val mainView = findViewById<android.view.View>(R.id.homeContent)
        mainView.setOnClickListener { handleTap() }
    }

    private fun initDb() {
        db = AppDatabase.getDatabase(this)
        inventoryDao = db.inventoryDao()
        lifecycleScope.launch {
            val csvData = withContext(Dispatchers.IO) {
                assets.open("inventory.csv").bufferedReader().use { it.readText() }
            }
            val csvHash = csvData.hashCode().toString()
            val storedHash = getStoredCsvHash()
            if (csvHash != storedHash) {
                val items = withContext(Dispatchers.Default) {
                    parseInventoryCsv(csvData).map { it.copy(name = it.name.uppercase()) }
                }
                inventoryDao.insertMissing(items)
                saveCsvHash(csvHash)
                Toast.makeText(
                    this@MainActivity,
                    "Inventory imported successfully..",
                    Toast.LENGTH_LONG
                ).show()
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

            R.id.action_about -> {
                showAboutDialog()
                true
            }

            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showDeviceNameInputDialog() {
        if (preferenceManager.isDeviceNameSet()) {
            AuditLogger.log(this, "Main activity", "view device name")
            Toast.makeText(
                this,
                "Device name: ${preferenceManager.getDeviceName()}",
                Toast.LENGTH_LONG
            ).show()
        } else {
            AuditLogger.log(this, "Main activity", "set device name")
            val editText = EditText(this)
            editText.hint = "Enter Device Name"

            MaterialAlertDialogBuilder(this)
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
        if (currentTime - lastTapTime > tapThreshold) {
            tapCount = 0
        }
        tapCount++
        lastTapTime = currentTime

        if (tapCount == 5) {
            showTOTPDialog(ProtectedActivity.TA)
            tapCount = 0
        }
        Toast.makeText(this, tapCount.toString(), Toast.LENGTH_LONG).show()
    }

    private fun checkManageExternalStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                // Permission granted
                Toast.makeText(this, "..", Toast.LENGTH_SHORT).show()
            } else {
                // Request permission by redirecting to Settings
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:${applicationContext.packageName}")
                startActivity(intent)
            }
        } else {
            // Handle legacy external storage permissions for Android versions below R
            requestLegacyStoragePermission()
        }
    }

    private fun requestLegacyStoragePermission() {
        if (ContextCompat.checkSelfPermission(this, WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED) {

            // Request permission
            requestPermissions(arrayOf(WRITE_EXTERNAL_STORAGE), 100)
        }
    }
}
