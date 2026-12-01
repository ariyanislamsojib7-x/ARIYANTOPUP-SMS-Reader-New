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

class PaymentSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val prefs = context.getSharedPreferences("payment_sms", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("capture_enabled", false)) return

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isEmpty()) return

        val grouped = parts.groupBy { Pair(it.originatingAddress.orEmpty(), it.timestampMillis) }
        val history = JSONArray(prefs.getString("items", "[]"))

        grouped.values.forEach { smsParts ->
            val body = smsParts.joinToString(separator = "") { it.messageBody.orEmpty() }.trim()
            val sender = smsParts.firstOrNull()?.originatingAddress.orEmpty()
            val senderAndBody = "$sender $body".lowercase()

            val method = when {
                "bkash" in senderAndBody || "বিকাশ" in senderAndBody -> "bKash"
                "nagad" in senderAndBody || "নগদ" in senderAndBody -> "Nagad"
                Regex("(?is)you\\s+have\\s+received\\s+(?:tk|bdt|৳)\\s*[0-9,.]+\\s+from\\s+[0-9+(). -]+").containsMatchIn(body) -> "bKash"
                Regex("(?is)money\\s+received.*?\\bamount\\s*:").containsMatchIn(body) -> "Nagad"
                else -> null
            } ?: return@forEach

            val receivedConfirmation = Regex(
                "(?i)(you\\s+have\\s+received|money\\s+received|received\\s+(?:tk|bdt)|টাকা\\s*পেয়েছেন|টাকা\\s*পেয়েছেন|টাকা\\s*জমা|পেমেন্ট\\s*রিসিভ)"
            ).containsMatchIn(body)
            val outgoingOrReversal = Regex(
                "(?i)(cash\\s*out|send\\s+money|sent\\s+(?:tk|bdt)|payment\\s+to|refund|reversed|failed|declined|ক্যাশ\\s*আউট|সেন্ড\\s*মানি|পাঠিয়েছেন|পাঠিয়েছেন|রিফান্ড|ব্যর্থ)"
            ).containsMatchIn(body)
            if (!receivedConfirmation || outgoingOrReversal) return@forEach

            val trx = Regex("(?i)\\b(?:trx\\s*id|trxid|txn\\s*id|txnid|transaction\\s*id)\\s*[:#-]?\\s*([A-Z0-9-]{6,30})")
                .find(body)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()

            val amountText = when (method) {
                "bKash" -> Regex("(?i)you\\s+have\\s+received\\s+(?:tk|bdt|৳)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)")
                    .find(body)?.groupValues?.getOrNull(1)
                else -> Regex("(?i)\\bamount\\s*:\\s*(?:tk|bdt|৳)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)")
                    .find(body)?.groupValues?.getOrNull(1)
            } ?: Regex("(?i)(?:tk|bdt|৳)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)|([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:tk|bdt|৳)")
                .find(body)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }
            val amount = amountText.orEmpty().replace(",", "").toDoubleOrNull() ?: 0.0
            val timestamp = smsParts.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()

            val alreadySaved = (0 until history.length()).any { i ->
                val old = history.optJSONObject(i)
                old?.optString("method") == method && old?.optString("trxId") == trx && trx.isNotBlank()
            }
            if (alreadySaved) return@forEach

            history.put(JSONObject().apply {
                put("method", method)
                put("sender", sender)
                put("trxId", trx)
                put("amount", if (amount > 0) amount.toString() else "")
                put("time", timestamp)
                put("status", if (trx.isNotBlank() && amount > 0) "Sync queued" else "Review needed")
            })

            if (trx.isNotBlank() && amount > 0 && prefs.getBoolean("sync_enabled", false)) {
                enqueuePaymentSync(context, method, trx, amount, timestamp, sender)
            }
        }

        while (history.length() > 200) history.remove(0)
        prefs.edit().putString("items", history.toString()).apply()
    }
}

internal fun enqueuePaymentSync(context: Context, method: String, trx: String, amount: Double, timestamp: Long, sender: String) {
    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val data = Data.Builder()
        .putString("method", method)
        .putString("trxId", trx)
        .putDouble("amount", amount)
        .putLong("timestamp", timestamp)
        .putString("sender", sender)
        .build()
    val request = OneTimeWorkRequestBuilder<PaymentSyncWorker>()
        .setInputData(data)
        .setConstraints(constraints)
        .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork("payment-sms-$method-$trx", ExistingWorkPolicy.KEEP, request)
}
