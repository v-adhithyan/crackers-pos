package com.reachtechlabs.crackers

import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.reachtechlabs.crackers.databinding.DialogPriceCheckBinding
import kotlinx.coroutines.launch

internal fun MainActivity.showPriceCheck() {
    val form = DialogPriceCheckBinding.inflate(layoutInflater)
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(R.string.home_price_check)
        .setView(form.root)
        .setPositiveButton(R.string.home_check_price, null)
        .setNegativeButton(android.R.string.cancel, null)
        .create()

    form.priceCheckQuantity.setText("1")
    listOf(form.priceCheckProduct, form.priceCheckQuantity).forEach { field ->
        field.doOnTextChanged { _, _, _, _ -> form.priceCheckResult.visibility = View.GONE }
    }
    dialog.setOnShowListener {
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        submit.setOnClickListener {
            val product = form.priceCheckProduct
            val quantity = form.priceCheckQuantity
            val id = product.positiveIntOrError(getString(R.string.home_invalid_product_number))
                ?: return@setOnClickListener
            val count = quantity.positiveIntOrError(getString(R.string.bill_quantity_invalid))
                ?: return@setOnClickListener
            submit.isEnabled = false
            lifecycleScope.launch {
                val item = AppDatabase.getDatabase(this@showPriceCheck).inventoryDao().getItemById(id)
                if (!dialog.isShowing) return@launch
                submit.isEnabled = true
                if (product.text.toString().trim().toIntOrNull() != id ||
                    quantity.text.toString().trim().toIntOrNull() != count
                ) return@launch
                form.priceCheckResult.text = if (item == null) {
                    getString(R.string.home_product_not_found)
                } else {
                    getString(
                        R.string.home_price_result,
                        item.name,
                        count,
                        formatRupees(item.sellingPrice),
                        formatRupees(count * item.sellingPrice)
                    )
                }
                form.priceCheckResult.visibility = View.VISIBLE
            }
        }
    }
    dialog.show()
}
