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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        AuditLogger.log(this, "EditItem activity", "loaded with item id $itemId")
        lifecycleScope.launch {
            loadItemDetails(itemId)
        }
        saveButton.setOnClickListener {
            updateItem()
        }
    }

    private suspend fun loadItemDetails(itemId: Int) {
        val db = AppDatabase.getDatabase(this)
        item = db.inventoryDao().getItemById(itemId)!!
        itemIdTextView.text = "Product $itemId  ·  MRP ${formatRupees(item.mrp)}"
        withContext(Dispatchers.Main) {
            item.let {
                itemNameInput.setText(item.name)
                itemPriceInput.setText(item.sellingPrice.toString())
                saveButton.isEnabled = true
            }
        }
    }

    private fun updateItem() {
        val newName = itemNameInput.text.toString().trim()
        val newPrice = itemPriceInput.text.toString().trim().toDoubleOrNull() ?: 0.0
        AuditLogger.log(this, "EditItem activity", "update item id: $itemId with $newName and $newPrice, old was ${item.name} and ${item.sellingPrice}")
        if (newName.isNotEmpty() && newPrice > 0) {
            val db = AppDatabase.getDatabase(this)
            CoroutineScope(Dispatchers.IO).launch {
                val updatedItem = InventoryItem(itemId, newName, item.mrp, newPrice)
                db.inventoryDao().updateItem(updatedItem)
                runOnUiThread {
                    Toast.makeText(this@EditItemActivity, "Item updated successfully..", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }
}