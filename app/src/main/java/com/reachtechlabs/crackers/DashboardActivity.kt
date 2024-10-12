// DashboardActivity.kt
package com.reachtechlabs.crackers

import android.os.Bundle
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DashboardActivity : AppCompatActivity() {

    private lateinit var totalSalesAmountTextView: TextView
    private lateinit var billsRecyclerView: RecyclerView
    private lateinit var billAdapter: BillAdapter
    private var bills = mutableListOf<Bill>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_dashboard)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Initialize views
        totalSalesAmountTextView = findViewById(R.id.totalSalesAmount)
        billsRecyclerView = findViewById(R.id.billsRecyclerView)

        // Set up RecyclerView
        billAdapter = BillAdapter(bills)
        billsRecyclerView.layoutManager = LinearLayoutManager(this)
        billsRecyclerView.adapter = billAdapter

        // Load bills from the database
        loadBills()
        AuditLogger.log(this, "Dashboard activity", "loaded ..")
    }

    private fun loadBills() {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@DashboardActivity)
            val billList = db.billDao().getAllBills()

            // Calculate total sales amount
            val totalSales = billList.sumOf { it.totalAmount }

            // Update UI on the main thread
            withContext(Dispatchers.Main) {
                totalSalesAmountTextView.text = "Total Sales: ₹$totalSales"
                bills.clear()
                bills.addAll(billList)
                billAdapter.notifyDataSetChanged()
            }
        }
    }
}
