package com.reachtechlabs.crackers

import android.app.DatePickerDialog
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TaActivity : AppCompatActivity() {
    private lateinit var etDate: Button
    private lateinit var etAm: EditText
    private lateinit var buttonSave: Button
    private lateinit var tvTa: TextView
    private val calendar = Calendar.getInstance()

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
        etDate.text = getReadableDateTime(calendar.time.time, omitTime = true).trim()
        etAm = findViewById(R.id.et_am)
        buttonSave = findViewById(R.id.btn_save)
        tvTa = findViewById(R.id.ta_text)

        etDate.setOnClickListener {
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                calendar.set(year, month, dayOfMonth)
                val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
                etDate.setText(dateFormat.format(calendar.time))
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }
        buttonSave.setOnClickListener {
            saveTaEntry()
        }
        setTa()
    }

    private fun saveTaEntry() {
        val amValue = etAm.text.toString().toDoubleOrNull()
        val dateValue = getReadableDateTime(calendar.time.time, omitTime = true)
        if(amValue == null || amValue.toInt() == 0) {
            Toast.makeText(this, "Amount should be greater than 0", Toast.LENGTH_LONG).show()
        } else {
            lifecycleScope.launch {
                val db = AppDatabase.getDatabase(this@TaActivity)
                val ta = Ta(date = dateValue, am = amValue)
                db.taDao().insertTa(ta)
                CoroutineScope(Dispatchers.Main).launch {
                    Toast.makeText(this@TaActivity, "Done", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    private fun setTa() {
        lifecycleScope.launch {
            val tas = AppDatabase.getDatabase(this@TaActivity).taDao().getAllTa()
            val sb = StringBuilder();
            tas.forEach { t ->
                sb.append("${t.date} - ₹${t.am}\n")
            }
            CoroutineScope(Dispatchers.Main).launch {
                tvTa.text = if (tas.isEmpty()) "No adjustments recorded yet." else sb.toString()
            }
        }
    }
}