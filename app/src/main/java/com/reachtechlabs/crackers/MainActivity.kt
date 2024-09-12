package com.reachtechlabs.crackers

import android.content.Intent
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
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.FileOutputStream
import java.io.IOException


class MainActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private lateinit var inventoryDao: InventoryDao
    private val billItems = mutableListOf<BillItem>()
    //private lateinit var mainText: TextView


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initDb()

        // Find the button by ID
        val billButton = findViewById<Button>(R.id.billButton)

        // Set an OnClickListener to the button
        billButton.setOnClickListener {
            // Open BillActivity
            val intent = Intent(this, BillActivity::class.java)
            startActivity(intent)
        }

        // Find the button by ID
        val inventoryButton = findViewById<Button>(R.id.inventoryButton)

        // Set an OnClickListener to the button
        inventoryButton.setOnClickListener {
            // Open BillActivity
            val intent = Intent(this, InventoryActivity::class.java)
            startActivity(intent)
        }
    }

    private fun printReceipt() {
        // Get the PrintManager
        val printManager = getSystemService(PRINT_SERVICE) as PrintManager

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
                pdfDocument = PrintedPdfDocument(this@MainActivity, newAttributes)

                // Create a new print document info
                val info = PrintDocumentInfo.Builder("receipt")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()

                // Report layout finished
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<PageRange>, destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal, callback: WriteResultCallback
            ) {
                // Start a new page
                val page = pdfDocument!!.startPage(0)
                if (page != null) {
                    // Get the canvas from the page
                    val canvas = page.canvas
                    val paint = Paint()
                    paint.textSize = 36f
                    val xPos = 50
                    var yPos = 50

                    // Draw header
                    canvas.drawText("Shop Name", xPos.toFloat(), yPos.toFloat(), paint)
                    yPos += 30
                    canvas.drawText("Address Line 1", xPos.toFloat(), yPos.toFloat(), paint)
                    yPos += 30
                    canvas.drawText("Address Line 2", xPos.toFloat(), yPos.toFloat(), paint)
                    yPos += 30
                    canvas.drawText(
                        "-------------------------------",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30

                    // Draw items
                    canvas.drawText(
                        "Item 1    2 x 50.00    100.00",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "Item 2    1 x 150.00   150.00",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "-------------------------------",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30

                    // Draw totals
                    canvas.drawText(
                        "Total:               250.00",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "Tax:                   5.00",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "Grand Total:     255.00",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30
                    canvas.drawText(
                        "-------------------------------",
                        xPos.toFloat(),
                        yPos.toFloat(),
                        paint
                    )
                    yPos += 30

                    // Draw footer
                    canvas.drawText(
                        "Thank you for shopping!",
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
            }
        }

        // Print the document
        printManager.print("Receipt", printAdapter, null)
    }

    private fun initDb() {
        db = AppDatabase.getDatabase(this)
        inventoryDao = db.inventoryDao()
        lifecycleScope.launch {
            importCsvFromAssets(this@MainActivity, inventoryDao)
            Toast.makeText(this@MainActivity, "Inventory imported successfully..", Toast.LENGTH_LONG).show()
        }
    }

//    private fun displayInventory() {
//        val db = AppDatabase.getDatabase(this)
//
//        // Fetch the items on a background thread
//        CoroutineScope(Dispatchers.IO).launch {
//            val inventoryItems: List<InventoryItem> = db.inventoryDao().getAllItems() // Ensure this method is defined in your DAO
//
//            // Format the inventory items into a readable string
//            val displayText = formatInventoryItems(inventoryItems)
//
//            // Update the UI on the main thread
//            withContext(Dispatchers.Main) {
//                mainText.text = displayText
//            }
//        }
//    }
//
//    // Function to format the inventory items into a string
//    private fun formatInventoryItems(items: List<InventoryItem>): String {
//        if (items.isEmpty()) {
//            return "No inventory items available."
//        }
//
//        val stringBuilder = StringBuilder()
//        stringBuilder.append("Inventory Items:\n\n")
//
//        for (item in items) {
//            stringBuilder.append("ID: ${item.id}\n")
//            stringBuilder.append("Name: ${item.name}\n")
//            stringBuilder.append("MRP: ₹${item.mrp}\n")
//            stringBuilder.append("Selling Price: ₹${item.sellingPrice}\n")
//            stringBuilder.append("\n----------------------\n")
//        }
//
//        return stringBuilder.toString()
//    }
}