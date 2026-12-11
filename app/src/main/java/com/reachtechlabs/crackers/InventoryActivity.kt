package com.reachtechlabs.crackers

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.app.Activity
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.Toast
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.reachtechlabs.crackers.databinding.DialogAddItemBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

class InventoryActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var inventoryAdapter: InventoryAdapter
    private var inventoryList: List<InventoryItem> = emptyList()
    private var inventoryQuery = ""
    private val IMPORT_CSV_REQUEST_CODE = 1


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_inventory)

        configureToolbar(R.id.toolBar)
        configurePrimaryNavigation()
        supportActionBar?.title = "Inventory"

        recyclerView = findViewById(R.id.inventoryRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        inventoryAdapter = InventoryAdapter(emptyList()) { item ->
            startActivity(Intent(this, EditItemActivity::class.java).putExtra("item_id", item.id))
        }
        recyclerView.adapter = inventoryAdapter
        findViewById<View>(R.id.addInventoryItem).setOnClickListener { showItemAddDialog() }
        findViewById<SearchView>(R.id.inventorySearch).setOnQueryTextListener(
            object : SearchView.OnQueryTextListener {
                override fun onQueryTextChange(newText: String?): Boolean {
                    inventoryQuery = newText.orEmpty()
                    filterInventory()
                    return true
                }

                override fun onQueryTextSubmit(query: String?): Boolean {
                    findViewById<SearchView>(R.id.inventorySearch).clearFocus()
                    return true
                }
            }
        )
        enableSwipeToDeleteItem()
        val dao = AppDatabase.getDatabase(this).inventoryDao()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                dao.observeAllItems().collect { items ->
                    inventoryList = items
                    filterInventory()
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        AuditLogger.log(this, "Inventory activity", "loaded ..")
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_inventory, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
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

    private fun filterInventory() {
        val query = inventoryQuery.trim()
        val filtered = inventoryList.filter { item ->
            item.name.contains(query, ignoreCase = true) || item.id.toString() == query
        }
        inventoryAdapter.updateList(filtered)
        val empty = findViewById<TextView>(R.id.inventoryEmpty)
        empty.text = if (query.isEmpty()) "No crackers in inventory." else "No crackers match your search."
        empty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showItemAddDialog() {
        val form = DialogAddItemBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.inventory_add_cracker)
            .setView(form.root)
            .setPositiveButton(R.string.inventory_save_cracker, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            save.setOnClickListener {
                val id = form.itemIdEditText.positiveIntOrError(getString(R.string.cracker_id_invalid))
                val name = form.itemNameEditText.text.toString().trim()
                form.itemNameEditText.error =
                    if (name.isEmpty()) getString(R.string.inventory_cracker_name_required) else null
                val mrp = form.itemMrpEditText.readPrice()
                val sellingPrice = form.itemSellingPriceEditText.readPrice()
                if (id == null || name.isEmpty() || mrp == null || sellingPrice == null) {
                    return@setOnClickListener
                }

                save.isEnabled = false
                lifecycleScope.launch {
                    try {
                        val dao = AppDatabase.getDatabase(this@InventoryActivity).inventoryDao()
                        val rowId = dao.insert(InventoryItem(id, name, mrp, sellingPrice))
                        if (rowId == -1L) {
                            form.itemIdEditText.error = getString(R.string.inventory_duplicate_cracker_id)
                            return@launch
                        }
                        AuditLogger.log(
                            this@InventoryActivity,
                            "Inventory activity",
                            "Added cracker with ID $id, name $name, MRP $mrp, selling price $sellingPrice"
                        )
                        dialog.dismiss()
                        Toast.makeText(
                            this@InventoryActivity, R.string.inventory_cracker_added, Toast.LENGTH_SHORT
                        ).show()
                    } catch (error: SQLiteException) {
                        Log.e("InventoryActivity", "Could not add cracker", error)
                        Toast.makeText(
                            this@InventoryActivity, R.string.inventory_save_failed, Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        save.isEnabled = true
                    }
                }
            }
        }
        dialog.show()
    }

    private fun EditText.readPrice(): Double? {
        val price = text.toString().trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
        error = if (price == null) getString(R.string.inventory_price_invalid) else null
        return price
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
                val item = inventoryAdapter.getItem(position) ?: return

                val builder = MaterialAlertDialogBuilder(this@InventoryActivity)
                builder.setTitle("Delete cracker?")
                builder.setMessage("Are you sure you want to delete ${item.name}?")

                builder.setPositiveButton("Yes") { dialog, _ ->
                    AuditLogger.log(
                        this@InventoryActivity,
                        "Inventory activity",
                        "delete cracker with ID ${item.id}"
                    )
                    lifecycleScope.launch {
                        try {
                            db.inventoryDao().deleteItem(item)
                            Toast.makeText(this@InventoryActivity, "Cracker deleted.", Toast.LENGTH_LONG)
                                .show()
                        } catch (error: SQLiteException) {
                            Log.e("InventoryActivity", "Could not delete cracker", error)
                            filterInventory()
                            Toast.makeText(
                                this@InventoryActivity, R.string.inventory_delete_failed, Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    dialog.dismiss()
                }

                builder.setNegativeButton("No") { dialog, _ ->
                    filterInventory()
                    dialog.dismiss()
                }

                builder.setOnCancelListener { filterInventory() }
                builder.create().show()
            }
        })
        itemTouchHelper.attachToRecyclerView(recyclerView)
    }

    private fun exportCsv() {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@InventoryActivity)
            val items = db.inventoryDao().getAllItems()

            val inventoryDir = File(getExternalFilesDir(null), "Inventory")
            if(!inventoryDir.exists()) {
                inventoryDir.mkdirs()
            }
            val fileName = "inventory_export.txt"
            val filePath = File(inventoryDir, fileName)
            println("file path $filePath")

            try {
                filePath.bufferedWriter().use { writer ->
                    writeInventoryCsv(items, writer)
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
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "text/csv"))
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
                requireNotNull(uri) { "No file selected" }
                val stream = requireNotNull(contentResolver.openInputStream(uri)) {
                    "Could not open the selected file"
                }
                val items = stream.bufferedReader().use { parseInventoryCsv(it.readText()) }
                AppDatabase.getDatabase(this@InventoryActivity).inventoryDao().upsertAll(items)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@InventoryActivity, "Import failed .. ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
