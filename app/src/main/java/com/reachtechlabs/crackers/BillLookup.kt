package com.reachtechlabs.crackers

import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

internal fun AppCompatActivity.showBillLookup(reprint: Boolean = false) {
    val form = layoutInflater.inflate(R.layout.dialog_view_bill, null)
    val number = form.findViewById<EditText>(R.id.billIdInput)
    val result = form.findViewById<TextView>(R.id.billDetailsTextView)
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(if (reprint) R.string.home_reprint else R.string.home_find_bill)
        .setView(form)
        .setPositiveButton(if (reprint) R.string.home_print else R.string.home_find, null)
        .setNegativeButton(android.R.string.cancel, null)
        .create()

    dialog.setOnShowListener {
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        submit.setOnClickListener {
            val id = number.positiveIntOrError(getString(R.string.home_invalid_bill_number))
                ?: return@setOnClickListener
            submit.isEnabled = false
            lifecycleScope.launch {
                val bill = AppDatabase.getDatabase(this@showBillLookup).billDao().getBillById(id)
                if (!dialog.isShowing) return@launch
                submit.isEnabled = true
                if (bill != null && reprint) {
                    dialog.dismiss()
                    printReceipt(bill)
                } else {
                    result.text = bill?.let { billSummary(it) } ?: getString(R.string.home_bill_not_found)
                    result.visibility = View.VISIBLE
                }
            }
        }
    }
    dialog.show()
}

internal fun AppCompatActivity.showSavedBill(bill: Bill) {
    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.home_last_bill_title)
        .setMessage(billSummary(bill))
        .setPositiveButton(R.string.home_print) { _, _ -> printReceipt(bill) }
        .setNegativeButton(android.R.string.cancel, null)
        .show()
}

private fun AppCompatActivity.billSummary(bill: Bill): String = getString(
    R.string.home_bill_summary,
    bill.id,
    getReadableDateTime(bill.date).trim(),
    bill.items.trimEnd(),
    formatRupees(bill.totalAmount)
)

internal fun EditText.positiveIntOrError(message: String): Int? {
    val value = text.toString().trim().toIntOrNull()?.takeIf { it > 0 }
    error = if (value == null) message else null
    return value
}
