package com.reachtechlabs.crackers

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import dev.turingcomplete.kotlinonetimepassword.GoogleAuthenticator
import dev.turingcomplete.kotlinonetimepassword.HmacAlgorithm
import dev.turingcomplete.kotlinonetimepassword.TimeBasedOneTimePasswordConfig
import dev.turingcomplete.kotlinonetimepassword.TimeBasedOneTimePasswordGenerator
import java.util.Date
import java.util.concurrent.TimeUnit


object TOTPManager {
    private const val SECRET_KEY = "adhi"
    private val config = TimeBasedOneTimePasswordConfig(
        codeDigits = 6,
        hmacAlgorithm = HmacAlgorithm.SHA1,
        timeStep = 30,
        timeStepUnit = TimeUnit.SECONDS
    )
    private val totp = TimeBasedOneTimePasswordGenerator(SECRET_KEY.toByteArray(), config)

    fun isValidTOTP(code: String): Boolean {
        return totp.isValid(code)
    }

    fun googleAuthCode() {
//        val secret = SECRET_KEY.toByteArray()
//        val base32EncodedSecret = Base32().encodeToString(secret)
//        val googleAuthenticator = GoogleAuthenticator(secret)
//        val code = googleAuthenticator.generate()
    }
}

enum class ProtectedActivity(val value: String) {
    INVENTORY("inventory"),
    DASHBOARD("dashboard"),
    TA("ta")
}

fun Context.showTOTPDialog(activity: ProtectedActivity) {

    val dialog = AlertDialog.Builder(this)
    dialog.setTitle("Enter TOTP: ")

    val input = EditText(this)
    input.inputType = InputType.TYPE_CLASS_NUMBER
    dialog.setView(input)

    AuditLogger.log(this, "Main activity TOTP", "show totp dialog")
    dialog.setPositiveButton("Verify") { _, _ ->
        val enteredCode = input.text.toString()
        AuditLogger.log(this, "Main activity TOTP", "click verify totp dialog")
        if (TOTPManager.isValidTOTP(enteredCode)) {
            // Grant access to the dashboard or inventory
            AuditLogger.log(this, "Main activity TOTP", "totp correct: proceed to $activity")
            Toast.makeText(this, "Access Granted", Toast.LENGTH_LONG).show()
            proceedToActivity(this, activity)
        } else {
            Toast.makeText(this, "Invalid TOTP Code", Toast.LENGTH_LONG).show()
            AuditLogger.log(this, "Main activity TOTP", "wrong totp")
        }
    }

    dialog.setNegativeButton("Cancel") { dialogInterface, _ ->
        AuditLogger.log(this, "Main activity TOTP", "dismiss totp dialog")
        dialogInterface.dismiss()
    }

    dialog.show()

}

private fun proceedToActivity(context: Context, activity: ProtectedActivity) {
    when (activity) {
        ProtectedActivity.DASHBOARD -> {
            val intent = Intent(context, DashboardActivity::class.java)
            context.startActivity(intent)
        }

        ProtectedActivity.INVENTORY -> {
            val intent = Intent(context, InventoryActivity::class.java)
            context.startActivity(intent)
        }

        ProtectedActivity.TA -> {
            val intent = Intent(context, TaActivity::class.java)
            context.startActivity(intent)
        }
    }
}