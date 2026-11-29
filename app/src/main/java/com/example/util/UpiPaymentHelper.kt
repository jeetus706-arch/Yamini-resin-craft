package com.example.util

import android.content.Intent
import android.net.Uri
import java.text.NumberFormat
import java.util.Locale

data class UpiIntentResult(
    val status: String,
    val transactionRef: String,
    val responseCode: String
)

object UpiPaymentHelper {
    private val inrFormatter = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    fun formatInr(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            inrFormatter.format(amount)
        } else {
            NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
                maximumFractionDigits = 2
            }.format(amount)
        }
    }

    fun isValidUpiId(upiId: String): Boolean {
        val trimmed = upiId.trim()
        return trimmed.matches(Regex("^[a-zA-Z0-9.\\-_]{2,60}@[a-zA-Z0-9]{2,30}$"))
    }

    fun isValidPhoneOrUpiNumber(number: String): Boolean {
        val digits = number.filter { it.isDigit() }
        return digits.length in 10..13
    }

    fun resolvePayeeVpa(sellerUpiId: String, sellerUpiNumber: String): String {
        val cleanId = sellerUpiId.trim()
        if (cleanId.isNotEmpty()) return cleanId
        val digits = sellerUpiNumber.filter { it.isDigit() }
        return if (digits.length >= 10) "$digits@upi" else ""
    }

    fun buildUpiPayUri(
        payeeVpa: String,
        payeeName: String,
        amountInr: Double,
        transactionNote: String,
        transactionRefId: String
    ): Uri {
        val formattedAmount = String.format(Locale.US, "%.2f", amountInr)
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", payeeVpa.trim())
            .appendQueryParameter("pn", payeeName.trim().ifEmpty { "ResinCraft Studio" })
            .appendQueryParameter("tr", transactionRefId)
            .appendQueryParameter("tn", transactionNote.take(50))
            .appendQueryParameter("am", formattedAmount)
            .appendQueryParameter("cu", "INR")
            .build()
    }

    fun buildUpiChooserIntent(uri: Uri): Intent {
        val payIntent = Intent(Intent.ACTION_VIEW, uri)
        return Intent.createChooser(payIntent, "Pay via UPI App")
    }

    fun parseUpiResponse(data: Intent?): UpiIntentResult {
        val raw = data?.getStringExtra("response").orEmpty()
        if (raw.isBlank()) {
            val statusExtra = data?.getStringExtra("Status").orEmpty()
            return UpiIntentResult(
                status = statusExtra.uppercase(Locale.US),
                transactionRef = data?.getStringExtra("txnRef") ?: data?.getStringExtra("txnId").orEmpty(),
                responseCode = data?.getStringExtra("responseCode").orEmpty()
            )
        }
        val params = raw.split("&").mapNotNull { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2) parts[0].lowercase(Locale.US) to parts[1] else null
        }.toMap()
        val status = params["status"].orEmpty().uppercase(Locale.US)
        val ref = params["approvalrefno"] ?: params["txnref"] ?: params["txnid"] ?: ""
        val code = params["responsecode"].orEmpty()
        return UpiIntentResult(status = status, transactionRef = ref, responseCode = code)
    }
}
