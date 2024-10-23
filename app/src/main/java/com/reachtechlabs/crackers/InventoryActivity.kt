package com.reachtechlabs.crackers

import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.net.URI

class InventoryActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var inventoryAdapter: InventoryAdapter
    private var inventoryList: List<InventoryItem> = emptyList()
    private val IMPORT_CSV_REQUEST_CODE = 1


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_inventory)

        setSupportActionBar(findViewById(R.id.toolBar))

        recyclerView = findViewById(R.id.inventoryRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        // Fetch and display inventory items
        fetchInventoryItems()
        enableSwipeToDeleteItem()

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        AuditLogger.log(this, "Inventory activity", "loaded ..")
    }

    override fun onResume() {
        super.onResume()
        fetchInventoryItems()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_inventory, menu)
        val searchItem = menu?.findItem(R.id.action_search)
        val searchView = searchItem?.actionView as SearchView

        val searchEditText =
            searchView.findViewById<EditText>(androidx.appcompat.R.id.search_src_text)
        searchEditText.hint = "Search item by name/id"
        searchEditText.setTextColor(Color.WHITE)
        searchEditText.setHintTextColor(Color.LTGRAY)

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String?): Boolean {
                filterInventory(newText)
                return false
            }

            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }
        })

        searchView.setOnQueryTextFocusChangeListener { _, hasFocus ->
            val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolBar)
            if (hasFocus) {
                // Change back icon to white when SearchView is focused
                toolbar.navigationIcon?.setTint(Color.WHITE)
            } else {
                // Optionally reset the icon to a different color when not focused
                toolbar.navigationIcon?.setTint(Color.WHITE)
            }
        }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_add -> {
                showItemAddDialog()
                true
            }

            R.id.action_export -> {
                exportCsv()
                true
            }

            R.id.action_import -> {
                importCsv()
                true
            }

            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun fetchInventoryItems() {
        val db = AppDatabase.getDatabase(this)

        CoroutineScope(Dispatchers.IO).launch {
            inventoryList = db.inventoryDao().getAllItems()
            withContext(Dispatchers.Main) {
                // Update UI on main thread
                inventoryAdapter = InventoryAdapter(inventoryList) { item ->
                    val intent = Intent(this@InventoryActivity, EditItemActivity::class.java)
                    intent.putExtra("item_id", item.id)
                    startActivity(intent)
                }
                recyclerView.adapter = inventoryAdapter
            }
        }
    }

    private fun filterInventory(query: String?) {
        AuditLogger.log(this, "Inventory activity", "filter inventory: $query")
        val filteredList = if (!query.isNullOrEmpty()) {
            inventoryList.filter {
                it.name.contains(query, ignoreCase = true) || it.id.toString() == query
            }
        } else {
            inventoryList
        }
        inventoryAdapter.updateList(filteredList)
    }

    private fun showItemAddDialog() {
        val dialogBuilder = AlertDialog.Builder(this)
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_item, null)
        dialogBuilder.setView(dialogView)

        val itemIdEditText = dialogView.findViewById<EditText>(R.id.itemIdEditText)
        val itemNameEditText = dialogView.findViewById<EditText>(R.id.itemNameEditText)
        val itemMrpEditText = dialogView.findViewById<EditText>(R.id.itemMrpEditText)
        val itemSellingPriceEditText =
            dialogView.findViewById<EditText>(R.id.itemSellingPriceEditText)

        dialogBuilder.setTitle("Add New Item")
        dialogBuilder.setPositiveButton("Save") { _: DialogInterface, _: Int ->
            val itemId = itemIdEditText.text.toString()
            val itemName = itemNameEditText.text.toString()
            val mrp = itemMrpEditText.text.toString()
            val sellingPrice = itemSellingPriceEditText.text.toString()

            if (itemId.isNotEmpty() && itemName.isNotEmpty() && mrp.isNotEmpty() && sellingPrice.isNotEmpty()) {
                addItemToInventory(itemId, itemName, mrp, sellingPrice)
            } else {
                Toast.makeText(this, "Please fill all the details", Toast.LENGTH_LONG).show()
            }
        }
        dialogBuilder.setNegativeButton("Cancel", null)

        val alertDialog = dialogBuilder.create()
        alertDialog.show()
    }

    private fun addItemToInventory(
        itemId: String,
        itemName: String,
        mrp: String,
        sellingPrice: String
    ) {
        val db = AppDatabase.getDatabase(this)
        AuditLogger.log(
            this@InventoryActivity,
            "Inventory activity",
            "add item with itemid $itemId, itemName $itemName mrp $mrp, sellingPrice $sellingPrice"
        )
        lifecycleScope.launch {
            val newItem =
                InventoryItem(itemId.toInt(), itemName, mrp.toDouble(), sellingPrice.toDouble())
            val inventoryDao = db.inventoryDao()
            inventoryDao.insert(newItem)
            Toast.makeText(this@InventoryActivity, "Item added successfully..", Toast.LENGTH_LONG)
                .show()
            fetchInventoryItems()
        }
    }

    private fun enableSwipeToDeleteItem() {
        val db = AppDatabase.getDatabase(this)
        val itemTouchHelper = ItemTouchHelper(object :
            ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return false // drag and drop not needed
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val item = inventoryAdapter.getItem(position)

                val builder = AlertDialog.Builder(this@InventoryActivity)
                builder.setTitle("Delete Item ?")
                builder.setMessage("Are you sure you want to delete ${item.name}?")

                builder.setPositiveButton("Yes") { dialog, _ ->
                    AuditLogger.log(
                        this@InventoryActivity,
                        "Inventory activity",
                        "delete item with $item.id"
                    )
                    lifecycleScope.launch {
                        db.inventoryDao().deleteItem(item)
                        inventoryAdapter.removeItem(position)
                        Toast.makeText(this@InventoryActivity, "Item deleted ..", Toast.LENGTH_LONG)
                            .show()
                    }
                    dialog.dismiss()
                }

                builder.setNegativeButton("No") { dialog, _ ->
                    inventoryAdapter.notifyItemChanged(position)
                    dialog.dismiss()
                }

                builder.create().show()
            }
        })
        itemTouchHelper.attachToRecyclerView(recyclerView)
    }

    private fun exportCsv() {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@InventoryActivity)
            val items = db.inventoryDao().getAllItems()

            val csvBuilder = StringBuilder()
            items.forEach { item ->
                csvBuilder.append("${item.id},${item.name},${item.mrp},${item.sellingPrice}\n")
            }

            val inventoryDir = File(getExternalFilesDir(null), "Inventory")
            if(!inventoryDir.exists()) {
                inventoryDir.mkdirs()
            }
            val fileName = "inventory_export.txt"
            val filePath = File(inventoryDir, fileName)
            println("file path $filePath")

            try {
                FileOutputStream(filePath).use { fos ->
                    OutputStreamWriter(fos).use { writer ->
                        writer.write(csvBuilder.toString())
                    }
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@InventoryActivity,
                        "Inventory exported to .. $filePath",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@InventoryActivity,
                        "Export failed .. ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun importCsv() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain"))
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(intent, IMPORT_CSV_REQUEST_CODE)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == IMPORT_CSV_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            data?.data.let { uri ->
                readCsvFile(uri)
            }
        }
    }

    private fun readCsvFile(uri: Uri?) {
        Toast.makeText(this@InventoryActivity, "Importing file", Toast.LENGTH_LONG).show()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if(uri != null) {
                    val inputStream = contentResolver.openInputStream(uri)
                    importNewItemsFromCsv(this@InventoryActivity, AppDatabase.getDatabase(this@InventoryActivity).inventoryDao(), inputStream)
                    inputStream?.close()
                    withContext(Dispatchers.Main) {
                        fetchInventoryItems()
                    }
                } else {
                    throw Exception("File is not valid")
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@InventoryActivity, "Import failed .. ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
