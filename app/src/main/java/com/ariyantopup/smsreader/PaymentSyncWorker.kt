package com.ariyantopup.smsreader

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Persisted WorkManager task: retries automatically when network returns. */
class PaymentSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("payment_sms", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("sync_enabled", false)) return@withContext Result.failure()
        val base = prefs.getString("server_url", "")?.trim().orEmpty().trimEnd('/')
        val token = prefs.getString("device_token", "")?.trim().orEmpty()
        val method = inputData.getString("method") ?: return@withContext Result.failure()
        val trx = inputData.getString("trxId") ?: return@withContext Result.failure()
        val amount = inputData.getDouble("amount", 0.0)
        val timestamp = inputData.getLong("timestamp", 0L)
        val sender = inputData.getString("sender")?.trim().orEmpty()
        if (!base.startsWith("https://") || token.isBlank() || amount <= 0 || timestamp <= 0 || sender.isBlank()) return@withContext Result.retry()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$base/api/device/payment-sms").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 15000; readTimeout = 15000; doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            val payload = JSONObject().put("method", method).put("trxId", trx)
                .put("amount", amount).put("timestamp", timestamp).put("sender", sender).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            when (val code = conn.responseCode) {
                in 200..299 -> Result.success()
                409 -> Result.success() // duplicate TrxID is already recorded; do not retry forever
                in 500..599, 408, 429 -> Result.retry()
                else -> Result.failure()
            }
        } catch (_: Exception) {
            Result.retry()
        } finally { conn?.disconnect() }
    }

}
