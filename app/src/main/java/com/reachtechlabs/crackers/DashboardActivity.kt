package com.reachtechlabs.crackers

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.lifecycle.lifecycleScope
import androidx.room.withTransaction
import kotlinx.coroutines.launch

class DashboardActivity : AppCompatActivity() {

    private lateinit var totalSalesAmountTextView: TextView
    private lateinit var billsRecyclerView: RecyclerView
    private lateinit var totalSalesAdapter: TotalSalesAdapter
    private var sales = mutableListOf<DailySales>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_dashboard)
        configureToolbar(R.id.dashboardToolbar)
        configurePrimaryNavigation()
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Initialize views
        totalSalesAmountTextView = findViewById(R.id.totalSalesAmount)
        billsRecyclerView = findViewById(R.id.billsRecyclerView)

        // Set up RecyclerView
        totalSalesAdapter = TotalSalesAdapter(sales)
        billsRecyclerView.layoutManager = LinearLayoutManager(this)
        billsRecyclerView.adapter = totalSalesAdapter

        // Load bills from the database
        loadBills()
        AuditLogger.log(this, "Dashboard activity", "loaded ..")
    }

    private fun loadBills() {
        lifecycleScope.launch {
            val db = AppDatabase.getDatabase(this@DashboardActivity)
            val dailySales = db.withTransaction {
                netDailySales(db.billDao().getTotalSalesByDate(), db.taDao().getAllTa())
            }
            sales.clear()
            sales.addAll(dailySales)
            totalSalesAmountTextView.text = formatRupees(sales.sumOf { it.totalSales })
            findViewById<View>(R.id.salesEmpty).visibility = if (sales.isEmpty()) View.VISIBLE else View.GONE
            totalSalesAdapter.notifyDataSetChanged()
        }
    }
}
