package com.reachtechlabs.crackers

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class InventoryAdapter(private val items: List<InventoryItem>) :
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

    class InventoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val nameView: TextView = view.findViewById(R.id.itemName)
        private val priceView: TextView = view.findViewById(R.id.itemPrice)

        fun bind(item: InventoryItem) {
            nameView.text = item.name
            "Price: ₹${item.sellingPrice}".also { priceView.text = it }
        }
    }
}

class BillAdapter(private val items: List<BillItem>) : RecyclerView.Adapter<BillAdapter.BillViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BillViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.bill_item_view, parent, false)
        return BillViewHolder(view)
    }

    override fun onBindViewHolder(holder: BillViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item)
    }

    override fun getItemCount(): Int = items.size

    class BillViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameTextView: TextView = itemView.findViewById(R.id.itemNameTextView)
        private val quantityTextView: TextView = itemView.findViewById(R.id.itemQuantityTextView)
        private val priceTextView: TextView = itemView.findViewById(R.id.itemPriceTextView)

        fun bind(item: BillItem) {
            "Qty: ${item.quantity}".also { quantityTextView.text = it }
                .also { nameTextView.text = it }
            "₹${item.price}".also { priceTextView.text = it }
        }
    }
}