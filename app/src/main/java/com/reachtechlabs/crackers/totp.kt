package com.reachtechlabs.crackers

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.content.Context
import android.content.Intent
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

    val dialog = MaterialAlertDialogBuilder(this)
    dialog.setTitle("Verify access")
    dialog.setMessage("Enter the six-digit code from your authenticator app.")

    val form = android.view.LayoutInflater.from(this).inflate(R.layout.dialog_verification, null)
    val input = form.findViewById<EditText>(R.id.verificationCode)
    dialog.setView(form)

    AuditLogger.log(this, "Main activity TOTP", "show totp dialog")
    dialog.setPositiveButton("Verify") { _, _ ->
        val enteredCode = input.text.toString()
        AuditLogger.log(this, "Main activity TOTP", "click verify totp dialog")
        if (TOTPManager.isValidTOTP(enteredCode)) {
            // Grant access to the dashboard or inventory
            AuditLogger.log(this, "Main activity TOTP", "totp correct: proceed to $activity")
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