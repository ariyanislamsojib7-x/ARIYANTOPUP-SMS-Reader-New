package com.ariyantopup.smsreader

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF101B3D)
private val Blue = Color(0xFF1769E0)
private val Pale = Color(0xFFF2F6FF)

class MainActivity : ComponentActivity() {
    private val askSms = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        getSharedPreferences("payment_sms", MODE_PRIVATE).edit().putBoolean("capture_enabled", granted).apply()
        if (granted) startMonitorService() else stopMonitorService()
package com.ariyantopup.smsreader

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF101B3D)
private val Blue = Color(0xFF1769E0)
private val Pale = Color(0xFFF2F6FF)

class MainActivity : ComponentActivity() {
    private val askSms = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        getSharedPreferences("payment_sms", MODE_PRIVATE).edit().putBoolean("capture_enabled", granted).apply()
        if (granted) startMonitorService() else stopMonitorService()
        recreate()
    }
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        startMonitorServiceNow()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("payment_sms", MODE_PRIVATE)
        if (prefs.getBoolean("capture_enabled", false)) startMonitorService()
        setContent {
            var enabled by remember { mutableStateOf(prefs.getBoolean("capture_enabled", false)) }
            var refresh by remember { mutableIntStateOf(0) }
            var serverUrl by remember { mutableStateOf(prefs.getString("server_url", "https://ariyan-3.onrender.com") ?: "https://ariyan-3.onrender.com") }
            var deviceToken by remember { mutableStateOf(prefs.getString("device_token", "") ?: "") }
            var syncEnabled by remember { mutableStateOf(prefs.getBoolean("sync_enabled", false)) }
            var configSaved by remember { mutableStateOf(false) }
            val rows = remember(refresh) {
                val arr = JSONArray(prefs.getString("items", "[]"))
                (0 until arr.length()).map { arr.getJSONObject(arr.length() - 1 - it) }
            }
            MaterialTheme {
                Column(Modifier.fillMaxSize().background(Pale).padding(18.dp)) {
                    Text("ARIYANTOPUP", color = Blue, fontSize = 25.sp)
                    Text("SMS READER", color = Navy, fontSize = 14.sp)
                    Spacer(Modifier.height(18.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text("Payment SMS Detection", color = Color.White, fontSize = 18.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(if (enabled) "bKash / Nagad SMS monitoring চালু — অ্যাপের বাইরে থেকেও চলবে" else "SMS detection বন্ধ আছে", color = Color.White)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = {
                                if (!enabled) {
                                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED) {
                                        prefs.edit().putBoolean("capture_enabled", true).apply(); enabled = true; startMonitorService()
                                    } else askSms.launch(Manifest.permission.RECEIVE_SMS)
                                } else { prefs.edit().putBoolean("capture_enabled", false).apply(); enabled = false; stopMonitorService() }
                            }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)) {
                                Text(if (enabled) "পজ করুন" else "SMS Permission দিন ও চালু করুন")
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("Website Sync Settings", color = Navy, fontSize = 17.sp)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Website HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = deviceToken, onValueChange = { deviceToken = it }, label = { Text("Private Device Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = syncEnabled, onCheckedChange = { syncEnabled = it }); Text("শুধু শনাক্ত পেমেন্ট SMS metadata website-এ পাঠান", color = Navy, fontSize = 12.sp) }
                            Button(onClick = {
                                val cleanUrl = serverUrl.trim().trimEnd('/')
                                if (!cleanUrl.startsWith("https://") || deviceToken.isBlank()) { configSaved = false }
                                else { prefs.edit().putString("server_url", cleanUrl).putString("device_token", deviceToken.trim()).putBoolean("sync_enabled", syncEnabled).apply(); configSaved = true }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Save Sync Settings") }
                            Text(if (configSaved) "Settings saved on this phone." else "Render-এ SMS_READER_DEVICE_TOKEN সেট করে একই Token দিন। Token কাউকে দেবেন না।", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Payment SMS History", color = Navy, fontSize = 19.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { refresh++ }) { Text("Refresh") }
                    }
                    if (rows.isEmpty()) Text("এখনো কোনো bKash/Nagad SMS ধরা পড়েনি।", color = Color.Gray)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(rows) { item -> SmsCard(item) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Background notification চালু থাকবে। নেট না থাকলে WorkManager তথ্য Queue করে পরে পাঠাবে। Force Stop করলে monitoring বন্ধ হবে। SMS নিজে পেমেন্টের চূড়ান্ত প্রমাণ নয়।", color = Color.Gray, fontSize = 11.sp)
                }
            }
        }
    }

    private fun startMonitorService() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else startMonitorServiceNow()
    }

    private fun startMonitorServiceNow() {
        try {
            ContextCompat.startForegroundService(this, Intent(this, PaymentMonitorService::class.java))
        } catch (_: Exception) { }
    }

    private fun stopMonitorService() {
        stopService(Intent(this, PaymentMonitorService::class.java))
    }
}

@Composable private fun SmsCard(item: JSONObject) {
    val method = item.optString("method")
    val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.optLong("time")))
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(method, color = Blue, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text(item.optString("status"), color = if (item.optString("status") == "Matched") Color(0xFF16834A) else Color(0xFFB36B00), fontSize = 12.sp)
            }
            Text("৳ ${item.optString("amount", "—")}", color = Navy, fontSize = 23.sp)
            Text("TrxID: ${item.optString("trxId").ifBlank { "শনাক্ত হয়নি" }}", color = Color.DarkGray)
            Text("From: ${item.optString("sender")}  •  $stamp", color = Color.Gray, fontSize = 11.sp)
        }
    }
}
