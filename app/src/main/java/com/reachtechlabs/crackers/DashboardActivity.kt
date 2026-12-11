// DashboardActivity.kt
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@DashboardActivity)
            val dailySalesList = db.billDao().getTotalSalesByDate()

            val taList = db.billDao().getAllTaAmounts()
            val taMap = taList.associateBy({ it.date }, { it.taAmount })
            val totalSalesAmount = dailySalesList.sumOf { it.totalSales } - taList.sumOf { it.taAmount }

            val groupedSales = dailySalesList.groupBy { dailySales ->
                // Convert the date to just the day, ignoring the time
                getReadableDateTime(dailySales.date, true)  // Ensure this returns only the date part (e.g. "yyyy-MM-dd")
            }

            // Update UI on the main thread
            withContext(Dispatchers.Main) {
                totalSalesAmountTextView.text =
                    formatRupees(totalSalesAmount)

                // Clear the list and display the daily sales instead of individual bills
                sales.clear()
                groupedSales.forEach { sale ->
                    val date = sale.key
                    val amount = sale.value.sumOf { it.totalSales } - taMap.getOrDefault(date, 0).toDouble()
                    sales.add(DailySales(convertDateToMillis(date), amount))
                }
                findViewById<View>(R.id.salesEmpty).visibility = if (sales.isEmpty()) View.VISIBLE else View.GONE
                totalSalesAdapter.notifyDataSetChanged()
            }
        }

    }
}
