package com.reachtechlabs.crackers

import android.app.Activity
import android.content.Context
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
import androidx.appcompat.app.AppCompatActivity
import java.io.FileOutputStream
import java.io.IOException

internal fun AppCompatActivity.printReceipt(bill: Bill, onFinished: () -> Unit = {}) {
    showReceiptFeed(bill) { openPrintScreen(bill, onFinished) }
}

private fun Activity.openPrintScreen(bill: Bill, onFinished: () -> Unit) {
    val printManager = this.getSystemService(Context.PRINT_SERVICE) as PrintManager

    val deviceId = PreferenceManager(this).getDeviceName()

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
            pdfDocument = PrintedPdfDocument(this@openPrintScreen, newAttributes)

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
                val billId = bill.id
                val billDate = getReadableDateTime(bill.date)
                canvas.drawText(
                    "Bill no: $billId ($billDate) - d$deviceId",
                    xPos.toFloat(),
                    yPos.toFloat(),
                    paint
                )
                yPos += 40


                // Draw bill items
                val billLines = bill.items.split("\n")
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
            onFinished()
        }
    }

    // Print the document
    printManager.print("Receipt", printAdapter, null)
}
