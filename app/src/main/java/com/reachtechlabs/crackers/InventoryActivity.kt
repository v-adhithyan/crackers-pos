package com.reachtechlabs.crackers

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class InventoryActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var inventoryAdapter: InventoryAdapter
    private var inventoryList: List<InventoryItem> = emptyList()


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_inventory)

        setSupportActionBar(findViewById(R.id.toolBar))

        recyclerView = findViewById(R.id.inventoryRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        // Fetch and display inventory items
        fetchInventoryItems()

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    override fun onResume() {
        super.onResume()
        fetchInventoryItems()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_inventory, menu)
        val searchItem = menu?.findItem(R.id.action_search)
        val searchView = searchItem?.actionView as SearchView

        val searchEditText = searchView.findViewById<EditText>(androidx.appcompat.R.id.search_src_text)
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
            val toolbar =findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolBar)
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
        val filteredList = if (!query.isNullOrEmpty()) {
            inventoryList.filter {
                it.name.contains(query, ignoreCase = true) || it.id.toString() == query
            }
        } else {
            inventoryList
        }
        inventoryAdapter.updateList(filteredList)
    }
}
