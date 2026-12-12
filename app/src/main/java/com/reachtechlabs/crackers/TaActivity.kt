package com.reachtechlabs.crackers

import android.app.DatePickerDialog
import android.database.sqlite.SQLiteException
import android.util.Log
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.util.Calendar

class TaActivity : AppCompatActivity() {
    private lateinit var etDate: Button
    private lateinit var etAm: EditText
    private lateinit var buttonSave: Button
    private lateinit var tvTa: TextView
    private var selectedDate: Calendar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_ta)
        configureToolbar(R.id.taToolbar)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        etDate = findViewById(R.id.et_date)
        etAm = findViewById(R.id.et_am)
        buttonSave = findViewById(R.id.btn_save)
        tvTa = findViewById(R.id.ta_text)

        savedInstanceState?.takeIf { it.containsKey(SELECTED_DATE) }?.let {
            displayDate(Calendar.getInstance().apply { timeInMillis = it.getLong(SELECTED_DATE) })
        }
        etDate.setOnClickListener {
            val date = selectedDate ?: Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    displayDate(Calendar.getInstance().apply { set(year, month, day) })
                },
                date.get(Calendar.YEAR),
                date.get(Calendar.MONTH),
                date.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
        buttonSave.setOnClickListener { saveTaEntry() }
        loadAdjustments()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedDate?.let { outState.putLong(SELECTED_DATE, it.timeInMillis) }
    }

    private fun displayDate(date: Calendar) {
        selectedDate = date
        etDate.text = getReadableDateTime(date.timeInMillis, omitTime = true).trim()
    }

    private fun saveTaEntry() {
        val date = selectedDate
        if (date == null) {
            Toast.makeText(this, R.string.ta_date_required, Toast.LENGTH_SHORT).show()
            return
        }
        val amount = etAm.text.toString().trim().toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0) {
            etAm.error = getString(R.string.ta_amount_invalid)
            return
        }
        trySaveAdjustment(date, amount)
    }

    private fun trySaveAdjustment(date: Calendar, amount: Double, confirmed: Ta? = null) {
        buttonSave.isEnabled = false
        lifecycleScope.launch {
            val result = try {
                AppDatabase.getDatabase(this@TaActivity).saveTaAdjustment(date, amount, confirmed)
            } catch (error: SQLiteException) {
                Log.e("TaActivity", "Could not save TA adjustment", error)
                Toast.makeText(this@TaActivity, R.string.ta_save_failed, Toast.LENGTH_LONG).show()
                return@launch
            } finally {
                buttonSave.isEnabled = true
            }
            when (result) {
                TaSaveResult.NoBills -> MaterialAlertDialogBuilder(this@TaActivity)
                    .setMessage(getString(R.string.ta_no_bills, getReadableDateTime(date.timeInMillis, true).trim()))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()

                TaSaveResult.Saved -> {
                    Toast.makeText(this@TaActivity, R.string.ta_saved, Toast.LENGTH_SHORT).show()
                    finish()
                }

                is TaSaveResult.ConfirmReplacement -> MaterialAlertDialogBuilder(this@TaActivity)
                    .setTitle(R.string.ta_replace_title)
                    .setMessage(
                        getString(
                            R.string.ta_replace_message,
                            getReadableDateTime(date.timeInMillis, true).trim(),
                            formatRupees(result.previous.am),
                            formatRupees(amount)
                        )
                    )
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.ta_replace) { _, _ ->
                        trySaveAdjustment(date, amount, result.previous)
                    }
                    .show()
            }
        }
    }

    private fun loadAdjustments() {
        lifecycleScope.launch {
            val adjustments = AppDatabase.getDatabase(this@TaActivity).taDao().getAllTa()
            tvTa.text = if (adjustments.isEmpty()) {
                getString(R.string.ta_empty)
            } else {
                adjustments.joinToString("\n") { "${it.date.trim()} · ${formatRupees(it.am)}" }
            }
        }
    }

    private companion object {
        const val SELECTED_DATE = "selected_date"
    }
}
