package com.reachtechlabs.crackers

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.reachtechlabs.crackers.databinding.ItemBillDraftBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BillActivity : AppCompatActivity() {

    private lateinit var itemIdInput: EditText
    private lateinit var searchButton: Button
    private lateinit var itemDetailsTextView: TextView
    private lateinit var quantityInput: EditText
    private lateinit var addItemButton: Button
    private lateinit var billItems: LinearLayout
    private lateinit var printBillButton: Button
    private lateinit var quantityRow: View
    private var currentItem: InventoryItem? = null
    private val draft = BillDraft()
    private var closeQuantityEditor: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_bill)

        configureToolbar(R.id.billToolbar)
        supportActionBar?.title = "New bill"
        configurePrimaryNavigation(R.id.navBill)
        val navigation = findViewById<View>(R.id.primaryNavigation)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            navigation.isVisible = !insets.isVisible(WindowInsetsCompat.Type.ime())
            insets
        }

        itemIdInput = findViewById(R.id.itemIdInput)
        searchButton = findViewById(R.id.searchButton)
        itemDetailsTextView = findViewById(R.id.itemDetailsTextView)
        quantityRow = findViewById(R.id.quantityRow)
        quantityInput = findViewById(R.id.quantityInput)
        addItemButton = findViewById(R.id.addItemButton)
        billItems = findViewById(R.id.billItems)
        printBillButton = findViewById(R.id.printBillButton)

        itemIdInput.doOnTextChanged { _, _, _, _ ->
            currentItem = null
            quantityRow.visibility = View.GONE
            itemDetailsTextView.visibility = View.GONE
        }

        searchButton.setOnClickListener {
            val itemId = itemIdInput.text.toString().trim().toIntOrNull()
            if (itemId == null) {
                itemIdInput.error = getString(R.string.cracker_id_invalid)
            } else {
                lifecycleScope.launch { searchItemById(itemId) }
            }
        }

        quantityInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateTotalPrice()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        addItemButton.setOnClickListener {
            addItemToBill()
        }

        printBillButton.setOnClickListener { printReceipt() }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_bill, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.view_bill -> {
                showBillLookup()
                true
            }

            R.id.reprint_bill -> {
                showBillLookup(reprint = true)
                true
            }

            R.id.discount_bill -> {
                discountBill()
                true
            }

            else -> super.onOptionsItemSelected(item)
        }
    }

    private suspend fun searchItemById(itemId: Int) {
        val item = AppDatabase.getDatabase(this).inventoryDao().getItemById(itemId)
        if (itemIdInput.text.toString().trim().toIntOrNull() != itemId) return
        currentItem = item
        itemDetailsTextView.visibility = View.VISIBLE
        if (item == null) {
            quantityRow.visibility = View.GONE
            itemDetailsTextView.text = getString(R.string.cracker_id_not_found, itemId)
            return
        }
        quantityRow.visibility = View.VISIBLE
        quantityInput.setText("1")
        updateTotalPrice()
    }

    private fun updateTotalPrice() {
        currentItem?.let {
            val quantity = quantityInput.text.toString().toIntOrNull() ?: 0
            itemDetailsTextView.text =
                "${it.name}\n${formatRupees(it.sellingPrice)} each · ${formatRupees(quantity * it.sellingPrice)} for $quantity"
        }
    }

    private fun addItemToBill() {
        val item = currentItem ?: return
        val quantity = quantityInput.text.toString().trim().toIntOrNull()
        if (quantity == null || quantity <= 0) {
            quantityInput.error = getString(R.string.bill_quantity_invalid)
            return
        }
        if (!draft.add(item, quantity)) {
            quantityInput.error = getString(R.string.bill_quantity_too_large)
            return
        }

        itemIdInput.text.clear()
        quantityInput.text.clear()
        updateBillPreview()
    }

    private fun printReceipt() {
        val builder = MaterialAlertDialogBuilder(this@BillActivity)
        builder.setTitle("Print bill")
        builder.setMessage("Apply a 20% discount before printing?")

        builder.setPositiveButton("Apply discount") { dialog, _ ->
            saveBillToDatabase(twentyPercentDiscount = true)
            dialog.dismiss()
        }

        builder.setNegativeButton("Print as is") { dialog, _ ->
            saveBillToDatabase(twentyPercentDiscount = false)
            dialog.dismiss()
        }

        builder.create().show()
    }

    private fun saveBillToDatabase(twentyPercentDiscount: Boolean = false) {
        val discountRate = if (twentyPercentDiscount) 0.2 else 0.0
        val bill = draft.toBill(System.currentTimeMillis(), discountRate)
        // Save the bill to the database
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@BillActivity)
            db.billDao().insertBill(bill)
            val lastBill = db.billDao().getLastInsertedBill()
            withContext(Dispatchers.Main) {
                lastBill?.let {
                    printReceipt(it, onFinished = ::resetBill)
                }
            }

        }
    }

    private fun discountBill() {
        // Create an AlertDialog to get the Bill ID
        val builder = MaterialAlertDialogBuilder(this)
        builder.setTitle("Find a bill to discount")

        // Create an EditText for the user to input the Bill ID
        val form = layoutInflater.inflate(R.layout.dialog_reprint_bill, null)
        val input = form.findViewById<EditText>(R.id.reprintBillIdInput)
        builder.setView(form)

        builder.setPositiveButton("OK") { dialog, _ ->
            val billId = input.text.toString().toIntOrNull()
            if (billId != null) {
                // Fetch the bill by ID
                fetchBillAndShowDiscountDialog(billId)
            } else {
                Toast.makeText(this, "Please enter a valid Bill ID.", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }

        builder.setNegativeButton("Cancel") { dialog, _ -> dialog.cancel() }
        builder.show()
    }

    private fun fetchBillAndShowDiscountDialog(billId: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@BillActivity)
            val bill = db.billDao().getBillById(billId)

            withContext(Dispatchers.Main) {
                if (bill != null && bill.discount == 0.0) {
                    // Show discount input dialog
                    showDiscountInputDialog(bill)
                } else if (bill != null && bill.discount > 0.0) {
                    Toast.makeText(this@BillActivity, "Already discount is applied to this bill", Toast.LENGTH_LONG).show()
                }
                else {
                    Toast.makeText(this@BillActivity, "Bill not found.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showDiscountInputDialog(bill: Bill) {
        val builder = MaterialAlertDialogBuilder(this)
        builder.setTitle("Apply discount")
        builder.setMessage("Bill total: ${formatRupees(bill.totalAmount)}")
        val form = layoutInflater.inflate(R.layout.dialog_discount_bill, null)
        val discountInput = form.findViewById<EditText>(R.id.discountAmount)
        val dialog = builder.setView(form)
            .setPositiveButton("Apply", null)
            .setNegativeButton("Cancel", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val discount = discountInput.text.toString().trim().toDoubleOrNull()
                if (discount == null || !discount.isFinite() || discount <= 0 || discount >= bill.totalAmount) {
                    discountInput.error = "Enter an amount above zero and below the bill total"
                } else {
                    updateBillWithDiscount(bill, discount)
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun updateBillWithDiscount(bill: Bill, discount: Double) {
        val updatedBill = bill.copy(discount = discount, totalAmount = bill.totalAmount - discount)

        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@BillActivity)
            db.billDao().updateBill(updatedBill) // You need to implement this method in your DAO

            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@BillActivity,
                    "Discount applied successfully.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun updateBillPreview() {
        closeQuantityEditor?.invoke()
        billItems.removeAllViews()
        draft.lines.forEachIndexed { index, line ->
            val row = ItemBillDraftBinding.inflate(layoutInflater, billItems, false)
            bindBillLine(row, index, line)
            billItems.addView(row.root)
        }
        val hasItems = draft.lines.isNotEmpty()
        billItems.isVisible = hasItems
        findViewById<View>(R.id.billEmpty).isVisible = !hasItems
        findViewById<TextView>(R.id.billTotal).text = "Total  ${formatRupees(draft.total)}"
        printBillButton.isEnabled = hasItems
    }

    private fun bindBillLine(row: ItemBillDraftBinding, index: Int, line: BillLine) {
        val name = line.product.name
        row.draftItemName.text = name
        row.draftItemSummary.text = getString(
            R.string.bill_line_summary,
            line.quantity,
            formatRupees(line.product.sellingPrice),
            formatRupees(line.total)
        )
        row.editBillLine.contentDescription = getString(R.string.bill_edit_line, name)
        row.deleteBillLine.contentDescription = getString(R.string.bill_delete_line, name)
        row.saveBillQuantity.contentDescription = getString(R.string.bill_save_quantity, name)
        row.cancelBillQuantity.contentDescription = getString(R.string.bill_cancel_quantity, name)

        row.editBillLine.setOnClickListener {
            closeQuantityEditor?.invoke()
            val input = row.draftQuantity
            val field = row.draftQuantityField
            field.error = null
            input.setText(line.quantity.toString())
            row.draftLineActions.isVisible = false
            row.draftQuantityEditor.isVisible = true
            input.requestFocus()
            input.selectAll()
            input.post {
                if (input.hasFocus()) {
                    ViewCompat.getWindowInsetsController(input)?.show(WindowInsetsCompat.Type.ime())
                }
            }
            closeQuantityEditor = {
                ViewCompat.getWindowInsetsController(input)?.hide(WindowInsetsCompat.Type.ime())
                input.clearFocus()
                row.draftQuantityEditor.isVisible = false
                row.draftLineActions.isVisible = true
                closeQuantityEditor = null
            }
        }
        row.deleteBillLine.setOnClickListener {
            draft.remove(index)
            updateBillPreview()
        }
        row.saveBillQuantity.setOnClickListener {
            val quantity = row.draftQuantity.text.toString().trim().toIntOrNull()
            if (quantity == null || !draft.setQuantity(index, quantity)) {
                row.draftQuantityField.error = getString(R.string.bill_quantity_invalid)
            } else {
                updateBillPreview()
            }
        }
        row.cancelBillQuantity.setOnClickListener { closeQuantityEditor?.invoke() }
    }

    private fun resetBill() {
        itemIdInput.text.clear()
        quantityInput.text.clear()
        currentItem = null
        draft.clear()
        updateBillPreview()
    }
}
