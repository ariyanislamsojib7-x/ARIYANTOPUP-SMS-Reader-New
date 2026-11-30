package com.ariyantopup.smsreader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Captures only payment metadata locally; never uploads message text, OTPs or PINs. */
class PaymentSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val prefs = context.getSharedPreferences("payment_sms", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("capture_enabled", false)) return
        val history = JSONArray(prefs.getString("items", "[]"))
        Telephony.Sms.Intents.getMessagesFromIntent(intent).forEach { sms ->
            val body = sms.messageBody.orEmpty()
            val sender = sms.originatingAddress.orEmpty()
            
            val method = when {
                body.contains("You have received Tk", ignoreCase = true) || 
                body.contains("bKash", ignoreCase = true) || 
                sender.contains("bkash", ignoreCase = true) -> "bKash"

                body.contains("Money Received.", ignoreCase = true) || 
                body.contains("Nagad", ignoreCase = true) || 
                sender.contains("nagad", ignoreCase = true) -> "Nagad"

                else -> null
            } ?: return@forEach

            // Only accept incoming-money confirmations. Ignore send-money, cash-out,
            // payment-out and generic messages even if they contain an amount and TrxID.
            val receivedConfirmation = Regex("(?i)(you\\s+have\\s+received|money\\s+received|received\\s+(?:tk|bdt)|টাকা\\s*পেয়েছেন|টাকা\\s*পেয়েছেন|টাকা\\s*জমা|পেমেন্ট\\s*রিসিভ)").containsMatchIn(body)
            val outgoingOrReversal = Regex("(?i)(cash\\s*out|send\\s+money|sent\\s+(?:tk|bdt)|payment\\s+to|refund|reversed|failed|declined|ক্যাশ\\s*আউট|সেন্ড\\s*মানি|পাঠিয়েছেন|পাঠিয়েছেন|রিফান্ড|ব্যর্থ)").containsMatchIn(body)
            if (!receivedConfirmation || outgoingOrReversal) return@forEach
            
            val trx = Regex("(?i)(?:trx(?:id)?|txn(?:id)?|transaction\\s*id|transaction\\s*no|TxnID)\\s*[:#-]?\\s*([A-Z0-9-]{6,30})")
                .find(body)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
            val amount = Regex("(?i)(?:tk|bdt|৳)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)|([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:tk|bdt|৳)")
                .find(body)?.let { (it.groupValues[1].ifBlank { it.groupValues[2] }).replace(",", "") }.orEmpty()
            val timestamp = sms.timestampMillis
            history.put(JSONObject().apply {
                put("method", method); put("sender", sender); put("trxId", trx)
                put("amount", amount); put("time", timestamp)
                put("status", if (trx.isNotBlank() && amount.isNotBlank()) "Sync queued" else "Review needed")
            })
            if (trx.isNotBlank() && amount.isNotBlank() && prefs.getBoolean("sync_enabled", false)) {
                enqueuePaymentSync(context, method, trx, amount.toDoubleOrNull() ?: 0.0, timestamp, sender)
            }
        }
        while (history.length() > 200) history.remove(0)
        prefs.edit().putString("items", history.toString()).apply()
    }
}

internal fun enqueuePaymentSync(context: Context, method: String, trx: String, amount: Double, timestamp: Long, sender: String) {
    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val data = Data.Builder()
        .putString("method", method).putString("trxId", trx)
        .putDouble("amount", amount).putLong("timestamp", timestamp).putString("sender", sender).build()
    val request = OneTimeWorkRequestBuilder<PaymentSyncWorker>()
        .setInputData(data).setConstraints(constraints)
        .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
    WorkManager.getInstance(context).enqueueUniqueWork("payment-sms-$method-$trx", ExistingWorkPolicy.KEEP, reque
                                                       st)
}
