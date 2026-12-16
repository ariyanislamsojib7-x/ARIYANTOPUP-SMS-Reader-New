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
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.net.HttpURLConnection
import java.net.URL

// Fixed KeyAuth application identity. These values are intentionally not editable in the app UI.
private const val KEYAUTH_APP_NAME = "Ariyanislamsojib7's Application"
private const val KEYAUTH_OWNER_ID = "aBrFIHuaax"
private const val KEYAUTH_APP_VERSION = "1.0"


private val Navy = Color(0xFF091326)
private val Blue = Color(0xFF397BFF)
private val Cyan = Color(0xFF42D7E8)
private val Pale = Color(0xFFF2F6FF)
private val Ink = Color(0xFF17243B)

class MainActivity : ComponentActivity() {
    private var captureState by mutableStateOf(false)

    private val askSms = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        getSharedPreferences("payment_sms", MODE_PRIVATE).edit().putBoolean("capture_enabled", granted).apply()
        captureState = granted
        if (granted) startMonitorService() else stopMonitorService()
    }
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        startMonitorServiceNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("payment_sms", MODE_PRIVATE)
        captureState = prefs.getBoolean("capture_enabled", false)
        setContent {
            var loggedIn by remember { mutableStateOf(false) }
            var loggedUsername by remember { mutableStateOf("") }
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Cyan, background = Pale)) {
                if (!loggedIn) {
                    LoginScreen(
                        prefs = prefs,
                        onLoginSuccess = { username ->
                            loggedUsername = username
                            loggedIn = true
                            if (captureState) startMonitorService()
                        }
                    )
                } else {
                    ReaderDashboard(
                        prefs = prefs,
                        username = loggedUsername,
                        captureEnabled = captureState,
                        onToggleCapture = { turnOn ->
                            if (turnOn) {
                                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED) {
                                    prefs.edit().putBoolean("capture_enabled", true).apply()
                                    captureState = true
                                    startMonitorService()
                                } else askSms.launch(Manifest.permission.RECEIVE_SMS)
                            } else {
                                prefs.edit().putBoolean("capture_enabled", false).apply()
                                captureState = false
                                stopMonitorService()
                            }
                        },
                        onLogout = {
                            // Logout only closes the dashboard session. User-enabled monitoring
                            // remains active in its foreground service until the user pauses it
                            // or Android Force Stop is used.
                            loggedIn = false
                            loggedUsername = ""
                        }
                    )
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
        try { ContextCompat.startForegroundService(this, Intent(this, PaymentMonitorService::class.java)) } catch (_: Exception) { }
    }

    private fun stopMonitorService() { stopService(Intent(this, PaymentMonitorService::class.java)) }
}

@Composable
private fun LoginScreen(
    prefs: android.content.SharedPreferences,
    onLoginSuccess: (String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07101F), Color(0xFF102A52), Color(0xFF07101F))))
    ) {
        Box(Modifier.align(Alignment.TopEnd).padding(top = 42.dp, end = 28.dp).size(150.dp).background(Blue.copy(alpha = .13f), CircleShape))
        Box(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 55.dp).size(210.dp).background(Cyan.copy(alpha = .08f), CircleShape))
        Column(
            modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(76.dp).shadow(18.dp, RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Blue, Cyan)), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) { Text("A", color = Color.White, fontSize = 39.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.height(16.dp))
            Text("ARIYANTOPUP", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            Text("SMS READER  •  SECURE ACCESS", color = Color(0xFF9EBCEB), fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(26.dp))

            Card(
                modifier = Modifier.fillMaxWidth().shadow(24.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFEFF))
            ) {
                Column(Modifier.fillMaxWidth().padding(22.dp)) {
                    Text("স্বাগতম!", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("আপনার অ্যাকাউন্টে লগইন করুন", color = Color(0xFF718096), fontSize = 13.sp)
                    Spacer(Modifier.height(22.dp))
                    Text("USERNAME", color = Color(0xFF52627A), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                    Spacer(Modifier.height(7.dp))
                    OutlinedTextField(
                        value = username, onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("আপনার KeyAuth Username") },
                        shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("PASSWORD", color = Color(0xFF52627A), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                    Spacer(Modifier.height(7.dp))
                    OutlinedTextField(
                        value = password, onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("আপনার পাসওয়ার্ড") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { TextButton(onClick = { showPassword = !showPassword }) { Text(if (showPassword) "লুকান" else "দেখুন") } },
                        shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(Color(0xFF22B981), CircleShape))
                        Spacer(Modifier.width(7.dp))
                        Text("KeyAuth Secure Authentication", color = Color(0xFF718096), fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                    }
                    if (message.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(message, color = if (successMessage) Color(0xFF16834A) else Color(0xFFCC3D4B), fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (username.isBlank() || password.isBlank()) {
                                message = "Username এবং Password লিখুন।"; successMessage = false
                            } else {
                                loading = true; message = "KeyAuth সার্ভারের সাথে যাচাই করা হচ্ছে…"; successMessage = true
                                scope.launch {
                                    try {
                                        val hwid = prefs.getString("keyauth_hwid", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("keyauth_hwid", it).apply() }
                                        val client = KeyAuthClient(KEYAUTH_APP_NAME, KEYAUTH_OWNER_ID, KEYAUTH_APP_VERSION, hwid)
                                        val loggedName = withContext(Dispatchers.IO) { client.initialize(); client.login(username.trim(), password) }
                                        message = "লগইন সফল। স্বাগতম, $loggedName"; successMessage = true
                                        onLoginSuccess(loggedName)
                                    } catch (e: Exception) {
                                        message = e.message ?: "লগইন করা যায়নি। ইন্টারনেট ও KeyAuth সেটিংস পরীক্ষা করুন।"
                                        successMessage = false
                                    } finally { loading = false }
                                }
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue, disabledContainerColor = Blue.copy(alpha = .5f))
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("SECURE LOGIN  →", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("আপনার অ্যাকাউন্ট KeyAuth থেকে তৈরি হতে হবে।", color = Color(0xFF8793A6), fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("PROTECTED BY KEYAUTH  •  ARIYANTOPUP", color = Color(0xFF91A7C7), fontSize = 9.sp, letterSpacing = 1.2.sp)
        }
    }
}

@Composable
private fun ReaderDashboard(
    prefs: android.content.SharedPreferences,
    username: String,
    captureEnabled: Boolean,
    onToggleCapture: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    var refresh by remember { mutableIntStateOf(0) }
    var serverUrl by remember { mutableStateOf(prefs.getString("server_url", "") ?: "") }
    var deviceToken by remember { mutableStateOf(prefs.getString("device_token", "") ?: "") }
    var syncEnabled by remember { mutableStateOf(prefs.getBoolean("sync_enabled", false)) }
    var configSaved by remember {
        mutableStateOf(
            (prefs.getString("server_url", "") ?: "").startsWith("https://") &&
                !(prefs.getString("device_token", "") ?: "").isBlank()
        )
    }
    var selectedTab by remember { mutableStateOf(if (configSaved) "Home" else "Setup") }
    var connectionBusy by remember { mutableStateOf(false) }
    var connectionResult by remember { mutableStateOf("") }
    var connectionGood by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val rows = remember(refresh) {
        val arr = JSONArray(prefs.getString("items", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(arr.length() - 1 - it) }
            .filterNot { it.optBoolean("testOnly") || it.optString("trxId").startsWith("TEST-") }
    }

    fun saveSettings(): Boolean {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        val token = deviceToken.trim()
        if (!cleanUrl.startsWith("https://") || token.isBlank()) {
            connectionResult = "সঠিক HTTPS Website URL এবং Device Token লিখুন।"
            connectionGood = false
            return false
        }
        prefs.edit().putString("server_url", cleanUrl).putString("device_token", token)
            .putBoolean("sync_enabled", syncEnabled).apply()
        serverUrl = cleanUrl
        deviceToken = token
        configSaved = true
        connectionResult = "Settings এই ফোনে সেভ হয়েছে।"
        connectionGood = true
        return true
    }

    fun runDiagnostic(isTest: Boolean) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        val token = deviceToken.trim()
        if (!cleanUrl.startsWith("https://") || token.isBlank()) {
            connectionResult = "আগে Website URL ও Device Token সেভ করুন।"
            connectionGood = false
            return
        }
        connectionBusy = true
        connectionResult = if (isTest) "নিরাপদ Test Request পাঠানো হচ্ছে…" else "সার্ভারের অবস্থা পরীক্ষা হচ্ছে…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                var conn: HttpURLConnection? = null
                try {
                    val endpoint = if (isTest) "$cleanUrl/api/device/test" else "$cleanUrl/api/device/health"
                    conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = if (isTest) "POST" else "GET"
                        connectTimeout = 12000
                        readTimeout = 12000
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Accept", "application/json")
                        if (isTest) {
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json")
                        }
                    }
                    if (isTest) {
                        val testId = "TEST-" + UUID.randomUUID().toString()
                        conn.outputStream.use {
                            it.write(JSONObject().put("testId", testId).toString().toByteArray(Charsets.UTF_8))
                        }
                    }
                    val code = conn.responseCode
                    when {
                        code in 200..299 && isTest -> Pair(true, "Test Request গ্রহণ করেছে (HTTP $code)। কোনো SMS, Deposit বা Wallet পরিবর্তন হয়নি।")
                        code in 200..299 -> Pair(true, "সার্ভার সংযোগ সফল (HTTP $code)।")
                        code == 401 || code == 403 -> Pair(false, "Device Token ভুল অথবা Render-এ SMS_READER_DEVICE_TOKEN সেট করা নেই।")
                        code == 404 -> Pair(false, "API Route পাওয়া যায়নি (HTTP 404)।")
                        else -> Pair(false, "সার্ভার উত্তর দিয়েছে (HTTP $code)।")
                    }
                } catch (e: Exception) {
                    Pair(false, "সংযোগ ব্যর্থ: ${e.message ?: "নেটওয়ার্ক/URL পরীক্ষা করুন"}")
                } finally { conn?.disconnect() }
            }
            connectionGood = result.first
            connectionResult = result.second
            connectionBusy = false
        }
    }

    if (!configSaved) {
        Column(Modifier.fillMaxSize().background(Pale).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Text("ARIYANTOPUP", color = Blue, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("প্রথমবারের Backend Configuration", color = Navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("স্বাগতম, $username। Home পেজে যাওয়ার আগে Website URL এবং Device Token সেভ করুন।", color = Color.Gray, fontSize = 12.sp)
            Spacer(Modifier.height(18.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Website HTTPS URL") }, placeholder = { Text("https://yourwebsite.com") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = deviceToken, onValueChange = { deviceToken = it }, label = { Text("SMS Reader Device Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = syncEnabled, onCheckedChange = { syncEnabled = it })
                        Text("শনাক্ত পেমেন্টের তথ্য Website-এ Sync করুন", color = Navy, fontSize = 12.sp)
                    }
                    Button(onClick = { if (saveSettings()) selectedTab = "Home" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Save Settings এবং Home-এ যান")
                    }
                    if (connectionResult.isNotBlank()) Text(connectionResult, color = if (connectionGood) Color(0xFF16834A) else Color(0xFFB3261E), fontSize = 12.sp)
                    Text("Device Token গোপন রাখুন। GitHub বা অন্য কারও সঙ্গে শেয়ার করবেন না।", color = Color.Gray, fontSize = 11.sp)
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(Pale)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ARIYANTOPUP", color = Blue, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("SMS READER", color = Navy, fontSize = 10.sp, letterSpacing = 1.4.sp)
            }
            TextButton(onClick = onLogout) { Text("Logout") }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        when (selectedTab) {
            "Home" -> LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("স্বাগতম, $username", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("আপনার SMS Reader-এর সারাংশ", color = Color.Gray, fontSize = 12.sp)
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text("Payment SMS Detection", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(7.dp))
                            Text(if (captureEnabled) "bKash / Nagad SMS monitoring চালু" else "SMS detection বন্ধ আছে", color = Color.White)
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { onToggleCapture(!captureEnabled) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)) {
                                Text(if (captureEnabled) "পজ করুন" else "SMS Permission দিন ও চালু করুন")
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(14.dp)) { Text("মোট শনাক্ত", color = Color.Gray, fontSize = 11.sp); Text(rows.size.toString(), color = Navy, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                        }
                        Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(14.dp)) { Text("Sync অবস্থা", color = Color.Gray, fontSize = 11.sp); Text(if (syncEnabled) "চালু" else "বন্ধ", color = if (syncEnabled) Color(0xFF16834A) else Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("Website Connection", color = Navy, fontWeight = FontWeight.Bold)
                            Text(serverUrl, color = Color.Gray, fontSize = 11.sp)
                            Text("Device Token: সংরক্ষিত", color = Color(0xFF16834A), fontSize = 11.sp)
                            TextButton(onClick = { selectedTab = "Settings" }) { Text("Settings পরিবর্তন করুন") }
                        }
                    }
                }
                item { Text("SMS নিজে পেমেন্টের চূড়ান্ত প্রমাণ নয়। Admin-কে আসল bKash/Nagad লেনদেন যাচাই করতে হবে।", color = Color.Gray, fontSize = 11.sp) }
            }
            "Transactions" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Payment SMS History", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { refresh++ }) { Text("Refresh") }
                }
                if (rows.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("এখনো কোনো bKash/Nagad SMS ধরা পড়েনি।", color = Color.Gray) }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) { items(rows) { item -> SmsCard(item) } }
                }
            }
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Settings", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Website ও Device সংযোগ", color = Color.Gray, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Website HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = deviceToken, onValueChange = { deviceToken = it }, label = { Text("Private Device Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = syncEnabled, onCheckedChange = { syncEnabled = it })
                            Text("Payment SMS metadata Sync চালু", color = Navy, fontSize = 12.sp)
                        }
                        Button(onClick = { saveSettings() }, modifier = Modifier.fillMaxWidth()) { Text("Save Settings") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { runDiagnostic(false) }, enabled = !connectionBusy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (connectionBusy) "পরীক্ষা হচ্ছে…" else "Test Server Health")
                        }
                        OutlinedButton(onClick = { runDiagnostic(true) }, enabled = !connectionBusy, modifier = Modifier.fillMaxWidth()) {
                            Text("Send Safe Test Request")
                        }
                        if (connectionResult.isNotBlank()) Text(connectionResult, color = if (connectionGood) Color(0xFF16834A) else Color(0xFFB3261E), fontSize = 12.sp)
                        Text("Test Request শুধু API পরীক্ষা করে; কোনো SMS event, Deposit, Order বা Wallet Balance পরিবর্তন করে না।", color = Color.Gray, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("SMS Permission", color = Navy, fontWeight = FontWeight.Bold)
                        Text(if (captureEnabled) "অনুমতি দেওয়া আছে" else "অনুমতি দেওয়া নেই", color = if (captureEnabled) Color(0xFF16834A) else Color(0xFFB36B00), fontSize = 12.sp)
                        Text("অ্যাপ শুধু অনুমোদিত bKash/Nagad incoming payment SMS থেকে Method, Amount, TrxID ও সময় শনাক্ত করে। সম্পূর্ণ SMS body পাঠায় না।", color = Color.Gray, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Logout") }
            }
        }
        }
        NavigationBar(containerColor = Color.White) {
            listOf("Home", "Transactions", "Settings").forEach { tab ->
                NavigationBarItem(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    icon = { Text(when (tab) { "Home" -> "⌂"; "Transactions" -> "৳"; else -> "⚙" }, fontSize = 19.sp) },
                    label = { Text(tab, fontSize = 10.sp) }
                )
            }
        }
    }
}

@Composable private fun SmsCard(item: JSONObject) {
    val method = item.optString("method")
    val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.optLong("time")))
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(method, color = Blue, fontSize = 17.sp, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text(item.optString("status"), color = if (item.optString("status") == "Synced") Color(0xFF16834A) else Color(0xFFB36B00), fontSize = 12.sp)
            }
            Text("৳ ${item.optString("amount", "—")}", color = Navy, fontSize = 23.sp)
            Text("TrxID: ${item.optString("trxId").ifBlank { "শনাক্ত হয়নি" }}", color = Color.DarkGray)
            Text("$stamp", color = Color.Gray, fontSize = 11.sp)
        }
    }
}
