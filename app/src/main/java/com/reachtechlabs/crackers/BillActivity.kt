package com.reachtechlabs.crackers

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.graphics.Paint
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BillActivity : AppCompatActivity() {

    private lateinit var itemIdInput: EditText
    private lateinit var searchButton: Button
    private lateinit var itemDetailsTextView: TextView
    private lateinit var quantityInput: EditText
    private lateinit var addItemButton: Button
    private lateinit var billItemsTextView: TextView
    private lateinit var printBillButton: Button
    private lateinit var quantityRow: View
    private lateinit var deviceId: String
    private var currentItem: InventoryItem? = null
    private var billDetails = StringBuilder()
    private val previewLines = mutableListOf<String>()
    private var totalBillValue = 0.0
    private var itemCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_bill)

        configureToolbar(R.id.billToolbar)
        supportActionBar?.title = "New bill"

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        itemIdInput = findViewById(R.id.itemIdInput)
        searchButton = findViewById(R.id.searchButton)
        itemDetailsTextView = findViewById(R.id.itemDetailsTextView)
        quantityRow = findViewById(R.id.quantityRow)
        quantityInput = findViewById(R.id.quantityInput)
        addItemButton = findViewById(R.id.addItemButton)
        billItemsTextView = findViewById(R.id.billItemsTextView)
        printBillButton = findViewById(R.id.printBillButton)

        itemIdInput.doOnTextChanged { _, _, _, _ ->
            currentItem = null
            quantityRow.visibility = View.GONE
            itemDetailsTextView.visibility = View.GONE
        }

        searchButton.setOnClickListener {
            val itemId = itemIdInput.text.toString().trim().toIntOrNull()
            if (itemId == null) {
                itemIdInput.error = "Enter a valid product ID"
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

        printBillButton.setOnClickListener {
            // Handle print action here
            if (billDetails.toString().isNotEmpty()) {
                Toast.makeText(this@BillActivity, "Printing bill ..", Toast.LENGTH_LONG).show()
                printReceipt()
            } else {
                Toast.makeText(this@BillActivity, "No items added to bill..", Toast.LENGTH_LONG)
                    .show()
            }
        }
        deviceId = PreferenceManager(this).getDeviceName()!!
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_bill, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.view_bill -> {
                viewBill()
                true
            }

            R.id.reprint_bill -> {
                reprintBill()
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
            itemDetailsTextView.text = "No product found for ID $itemId."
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
        val quantity = quantityInput.text.toString().toIntOrNull() ?: 0
        if (quantity <= 0) {
            Toast.makeText(this, "Quantity should be greater than 0", Toast.LENGTH_LONG).show()
        } else {
            currentItem?.let {
                val totalPrice = quantity * it.sellingPrice
                totalBillValue += totalPrice
                itemCount++

                // Update the bill details with numbering and formatted string
                billDetails.append("$itemCount. ${if (it.name.length > 11) it.name.slice(0..11) else it.name}: ₹${it.sellingPrice} * $quantity = ₹$totalPrice\n")
                previewLines.add("${it.name}\n$quantity × ${formatRupees(it.sellingPrice)}  ·  ${formatRupees(totalPrice)}")
                updateBillPreview()

                // Reset input fields
                itemIdInput.isEnabled = true
                itemIdInput.text.clear()
                quantityInput.text.clear()
                itemDetailsTextView.text = ""
                itemDetailsTextView.visibility = View.GONE
                quantityRow.visibility = View.GONE
                currentItem = null
            }
        }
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

    private fun print(bill: Bill) {
        val printManager = this.getSystemService(PRINT_SERVICE) as PrintManager

        // Create a custom PrintDocumentAdapter
        val printAdapter: PrintDocumentAdapter = object : PrintDocumentAdapter() {
            private var pdfDocument: PrintedPdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal,
                callback: LayoutResultCallback,
                extras: Bundle
            ) {
                // Create the PrintedPdfDocument
                pdfDocument = PrintedPdfDocument(this@BillActivity, newAttributes)

                // Create a new print document info
                val info = PrintDocumentInfo.Builder("receipt")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()

                // Report layout finished
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal,
                callback: WriteResultCallback
            ) {
                // Start a new page
                val page = pdfDocument!!.startPage(0)
                if (page != null) {
                    val canvas = page.canvas
                    val paint = Paint().apply {
                        textSize = 30f
                    }
                    val xPos = 50
                    var yPos = 50

                    // Draw header
                    canvas.drawText(
                        "Arulmigu Masaniamman Agenies",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 40
                    canvas.drawText(
                        "-------------------------------",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 40
                    // Draw bill ID
                    val billId = bill?.id
                    val billDate = getReadableDateTime(bill?.date!!)
                    canvas.drawText(
                        "Bill no: $billId ($billDate) - d$deviceId",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 40


                    // Draw bill items
                    val billLines = bill?.items.toString().split("\n")
                    billLines.forEach { line ->
                        if (line.isNotBlank()) {
                            canvas.drawText(line, xPos.toFloat(), yPos.toFloat(), paint)
                            yPos += 30
                        }
                    }

                    // Draw total amount
                    canvas.drawText(
                        "-------------------------------",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "Total: ₹${bill.totalAmount}",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 40

                    if (bill.discount > 0) {
                        canvas.drawText(
                            "Original Total: ₹${bill.totalAmount + bill.discount}, Discount ₹${bill.discount} ",
                            xPos.toFloat(),
                            yPos.toFloat(),
                            paint
                        )
                        yPos += 40
                    }

                    // Draw footer
                    canvas.drawText(
                        "-------------------------------",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "Wish you a safe & Happy Deepavali :)",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )

                    // Finish the page
                    pdfDocument!!.finishPage(page)

                    // Write the document to the destination
                    try {
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            pdfDocument!!.writeTo(out)
                        }
                    } catch (e: IOException) {
                        e.printStackTrace()
                    } finally {
                        pdfDocument!!.close()
                        pdfDocument = null
                    }

                    // Finish writing
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }
            }

            override fun onFinish() {
                super.onFinish()
                resetBill()
            }
        }

        // Print the document
        printManager.print("Receipt", printAdapter, null)
    }

    private fun saveBillToDatabase(twentyPercentDiscount: Boolean = false) {
        lateinit var bill: Bill
        if (twentyPercentDiscount) {
            val discount = totalBillValue * 0.2
            bill = Bill(
                items = billDetails.toString(),
                totalAmount = totalBillValue - discount,
                discount = discount,
                date = System.currentTimeMillis()
            )
        } else {
            bill = Bill(
                items = billDetails.toString(),
                totalAmount = totalBillValue,
                date = System.currentTimeMillis()
            )
        }
        // Save the bill to the database
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@BillActivity)
            db.billDao().insertBill(bill)
            val lastBill = db.billDao().getLastInsertedBill()
            withContext(Dispatchers.Main) {
                lastBill?.let {
                    print(it)
                }
            }

        }
    }

    private fun viewBill() {
        // Create an AlertDialog Builder
        val builder = MaterialAlertDialogBuilder(this)
        builder.setTitle("View Bill")

        // Inflate the custom layout for the dialog
        val dialogView = layoutInflater.inflate(R.layout.dialog_view_bill, null)
        builder.setView(dialogView)

        // Initialize dialog UI elements
        val billIdInput = dialogView.findViewById<EditText>(R.id.billIdInput)
        val billDetailsTextView = dialogView.findViewById<TextView>(R.id.billDetailsTextView)

        // Set the positive button
        builder.setPositiveButton("View") { dialog, _ ->
            // This callback will not be used for dismissing the dialog
        }
        builder.setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
        // Create the dialog
        val dialog = builder.create()
        dialog.setOnShowListener {
            val positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positiveButton.setOnClickListener {
                val billId = billIdInput.text.toString().trim()
                if (billId.isNotEmpty()) {
                    CoroutineScope(Dispatchers.IO).launch {
                        val db = AppDatabase.getDatabase(this@BillActivity)
                        val bill = db.billDao()
                            .getBillById(billId.toInt()) // Fetch the bill from the database

                        withContext(Dispatchers.Main) {
                            if (bill != null) {
                                // Format the bill details to display
                                val billDate = getReadableDateTime(bill.date)
                                val billDetails = "Bill ID: ${bill.id}\n" +
                                        "Items:\n${bill.items}\n" +
                                        "Total Amount: ₹${bill.totalAmount}\n" +
                                        "Date: $billDate"

                                billDetailsTextView.text = billDetails
                                billDetailsTextView.visibility =
                                    View.VISIBLE // Make TextView visible
                            } else {
                                billDetailsTextView.text = "Bill not found."
                                billDetailsTextView.visibility =
                                    View.VISIBLE // Make TextView visible
                            }
                        }
                    }
                } else {
                    Toast.makeText(this, "Please enter a valid Bill ID.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        // Show the dialog
        dialog.show()
    }


    private fun reprintBill() {
        // Create an AlertDialog Builder
        val builder = MaterialAlertDialogBuilder(this)
        builder.setTitle("Reprint Bill")

        // Inflate the custom layout for the dialog
        val dialogView = layoutInflater.inflate(R.layout.dialog_reprint_bill, null)
        builder.setView(dialogView)

        // Initialize dialog UI elements
        val billIdInput = dialogView.findViewById<EditText>(R.id.reprintBillIdInput)

        // Set the positive button
        builder.setPositiveButton("Print") { dialog, _ ->
            val billId = billIdInput.text.toString().trim()
            if (billId.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    val db = AppDatabase.getDatabase(this@BillActivity)
                    val bill =
                        db.billDao().getBillById(billId.toInt()) // Fetch the bill from the database

                    withContext(Dispatchers.Main) {
                        if (bill != null) {
                            print(bill)
                        } else {
                            Toast.makeText(
                                this@BillActivity,
                                "Bill not found ..",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
        builder.setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
        builder.show()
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
        val hasItems = itemCount > 0
        billItemsTextView.text = previewLines.joinToString("\n\n")
        billItemsTextView.visibility = if (hasItems) View.VISIBLE else View.GONE
        findViewById<View>(R.id.billEmpty).visibility = if (hasItems) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.billTotal).text = "Total  ${formatRupees(totalBillValue)}"
        printBillButton.isEnabled = hasItems
    }

    private fun resetBill() {
        itemIdInput.text.clear()
        quantityInput.text.clear()

        itemDetailsTextView.text = ""
        billItemsTextView.text = ""
        billItemsTextView.visibility = View.GONE
        itemDetailsTextView.visibility = View.GONE
        quantityRow.visibility = View.GONE

        billDetails = StringBuilder()
        previewLines.clear()
        totalBillValue = 0.0
        itemCount = 0
        currentItem = null
        updateBillPreview()

        itemIdInput.isEnabled = true
    }
}
