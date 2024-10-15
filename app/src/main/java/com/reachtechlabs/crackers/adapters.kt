package com.reachtechlabs.crackers

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InventoryAdapter(private var items: List<InventoryItem>, private val onItemLongClick: (InventoryItem) -> Unit ) :
    RecyclerView.Adapter<InventoryAdapter.InventoryViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InventoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_inventory, parent, false)
        return InventoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: InventoryViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item)
    }

    override fun getItemCount(): Int = items.size

    inner class InventoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val nameView: TextView = view.findViewById(R.id.itemName)
        private val priceView: TextView = view.findViewById(R.id.itemPrice)

        fun bind(item: InventoryItem) {
            nameView.text = item.name
            "Price: ₹${item.sellingPrice}".also { priceView.text = it }
            itemView.setOnLongClickListener {
                onItemLongClick(item)
                true
            }
        }
    }

    fun updateList(newList: List<InventoryItem>) {
        items = newList
        notifyDataSetChanged()
    }

    fun getItem(position: Int): InventoryItem {
        return items[position]
    }

    fun removeItem(position: Int) {
        items = items.filterIndexed { index, _ -> index != position  }
        notifyItemRemoved(position)
    }
}

class TotalSalesAdapter(private val totalSales: List<DailySales>) : RecyclerView.Adapter<TotalSalesAdapter.BillViewHolder>() {

    // ViewHolder for each Bill item
    class BillViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val billIdTextView: TextView = itemView.findViewById(R.id.billIdTextView)
        val billDetailsTextView: TextView = itemView.findViewById(R.id.billDetailsTextView)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BillViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_bill, parent, false)
        return BillViewHolder(view)
    }

    override fun onBindViewHolder(holder: BillViewHolder, position: Int) {
        val sale = totalSales[position]
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val date = dateFormat.format(Date(sale.date))

        holder.billIdTextView.text = "Date: ${getReadableDateTime(sale.date, true)}"
        holder.billDetailsTextView.text = "Total: ₹${sale.totalSales}"
    }

    override fun getItemCount(): Int = totalSales.size
}