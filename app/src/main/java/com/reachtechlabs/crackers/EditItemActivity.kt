package com.reachtechlabs.crackers

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class EditItemActivity : AppCompatActivity() {
    private lateinit var itemNameInput: EditText
    private lateinit var itemPriceInput: EditText
    private lateinit var itemIdTextView: TextView
    private lateinit var saveButton: Button
    private var itemId: Int = 0
    private lateinit var item: InventoryItem

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_item)
        configureToolbar(R.id.editToolbar)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        itemNameInput = findViewById(R.id.itemNameInput)
        itemPriceInput = findViewById(R.id.itemPriceInput)
        itemIdTextView = findViewById(R.id.itemIdTextView)
        saveButton = findViewById(R.id.saveButton)
        saveButton.isEnabled = false

        itemId = intent.getIntExtra("item_id", 0)
        AuditLogger.log(this, "Edit cracker", "loaded with cracker ID $itemId")
        lifecycleScope.launch {
            loadItemDetails(itemId)
        }
        saveButton.setOnClickListener {
            updateItem()
        }
    }

    private suspend fun loadItemDetails(itemId: Int) {
        val found = AppDatabase.getDatabase(this).inventoryDao().getItemById(itemId)
        if (found == null) {
            closeMissingCracker()
            return
        }
        item = found
        itemIdTextView.text = "Cracker $itemId  ·  MRP ${formatRupees(item.mrp)}"
        itemNameInput.setText(item.name)
        itemPriceInput.setText(item.sellingPrice.toString())
        saveButton.isEnabled = true
    }

    private fun updateItem() {
        val newName = itemNameInput.text.toString().trim()
        val newPrice = itemPriceInput.text.toString().trim().toDoubleOrNull() ?: 0.0
        if (newName.isEmpty() || newPrice <= 0) return

        saveButton.isEnabled = false
        lifecycleScope.launch {
            val dao = AppDatabase.getDatabase(this@EditItemActivity).inventoryDao()
            if (dao.updateItem(item.copy(name = newName, sellingPrice = newPrice)) == 0) {
                closeMissingCracker()
                return@launch
            }
            AuditLogger.log(
                this@EditItemActivity,
                "Edit cracker",
                "Updated cracker ID $itemId with $newName and $newPrice, old was ${item.name} and ${item.sellingPrice}"
            )
            Toast.makeText(this@EditItemActivity, "Cracker updated.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun closeMissingCracker() {
        Toast.makeText(this, R.string.inventory_cracker_unavailable, Toast.LENGTH_SHORT).show()
        finish()
    }
}
