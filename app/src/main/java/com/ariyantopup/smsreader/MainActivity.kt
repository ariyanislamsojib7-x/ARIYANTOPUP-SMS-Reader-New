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
    var appName by remember { mutableStateOf(prefs.getString("keyauth_app_name", "") ?: "") }
    var ownerId by remember { mutableStateOf(prefs.getString("keyauth_owner_id", "") ?: "") }
    var appVersion by remember { mutableStateOf(prefs.getString("keyauth_app_version", "1.0") ?: "1.0") }
    var showConfig by remember { mutableStateOf(false) }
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
                        TextButton(onClick = { showConfig = !showConfig }) { Text(if (showConfig) "সেটিংস বন্ধ" else "সার্ভার সেটআপ") }
                    }
                    if (showConfig) {
                        HorizontalDivider(color = Color(0xFFE7ECF4))
                        Spacer(Modifier.height(10.dp))
                        Text("KEYAUTH APPLICATION CONFIG", color = Color(0xFF52627A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("KeyAuth App Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = ownerId, onValueChange = { ownerId = it }, label = { Text("KeyAuth Owner ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = appVersion, onValueChange = { appVersion = it }, label = { Text("App Version") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("এই তথ্য KeyAuth Dashboard থেকে নিতে হবে।", color = Color.Gray, fontSize = 10.sp)
                        TextButton(onClick = {
                            prefs.edit().putString("keyauth_app_name", appName.trim()).putString("keyauth_owner_id", ownerId.trim()).putString("keyauth_app_version", appVersion.trim()).apply()
                            message = "KeyAuth সেটিংস এই ফোনে সেভ হয়েছে।"
                            successMessage = true
                        }) { Text("সেটিংস সেভ করুন") }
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
                            } else if (appName.isBlank() || ownerId.isBlank() || appVersion.isBlank()) {
                                message = "সার্ভার সেটআপ খুলে KeyAuth App Name, Owner ID ও Version দিন।"; successMessage = false; showConfig = true
                            } else {
                                prefs.edit().putString("keyauth_app_name", appName.trim()).putString("keyauth_owner_id", ownerId.trim()).putString("keyauth_app_version", appVersion.trim()).apply()
                                loading = true; message = "KeyAuth সার্ভারের সাথে যাচাই করা হচ্ছে…"; successMessage = true
                                scope.launch {
                                    try {
                                        val hwid = prefs.getString("keyauth_hwid", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("keyauth_hwid", it).apply() }
                                        val client = KeyAuthClient(appName.trim(), ownerId.trim(), appVersion.trim(), hwid)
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

private fun seedDemoHistory(prefs: android.content.SharedPreferences) {
    val current = JSONArray(prefs.getString("items", "[]"))
    val alreadySeeded = (0 until current.length()).any { current.optJSONObject(it)?.optBoolean("testOnly") == true }
    if (alreadySeeded) return
    val fixtures = listOf(
        Triple("bKash", "TEST-BKASH-01", 50),
        Triple("bKash", "TEST-BKASH-02", 100),
        Triple("bKash", "TEST-BKASH-03", 200),
        Triple("Nagad", "TEST-NAGAD-01", 300),
        Triple("Nagad", "TEST-NAGAD-02", 500),
        Triple("Nagad", "TEST-NAGAD-03", 1000)
    )
    val now = System.currentTimeMillis()
    fixtures.forEachIndexed { index, item ->
        current.put(JSONObject().apply {
            put("method", item.first)
            put("sender", "DEMO-SMS")
            put("trxId", item.second)
            put("amount", item.third.toString())
            put("time", now - index * 1000L)
            put("status", "DEMO • শুধু পরীক্ষা")
            put("testOnly", true)
        })
    }
    prefs.edit().putString("items", current.toString()).apply()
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
    var firebaseApiKey by remember { mutableStateOf(prefs.getString("firebase_api_key", "") ?: "") }
    var syncEnabled by remember { mutableStateOf(prefs.getBoolean("sync_enabled", false)) }
    var configSaved by remember { mutableStateOf(false) }
    var connectionBusy by remember { mutableStateOf(false) }
    var connectionResult by remember { mutableStateOf("") }
    var connectionGood by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    seedDemoHistory(prefs)
    val rows = remember(refresh) {
        val arr = JSONArray(prefs.getString("items", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(arr.length() - 1 - it) }
    }
    Column(Modifier.fillMaxSize().background(Pale).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ARIYANTOPUP", color = Blue, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                Text("SMS READER DASHBOARD", color = Navy, fontSize = 10.sp, letterSpacing = 1.4.sp)
            }
            TextButton(onClick = onLogout) { Text("Logout") }
        }
        Text("স্বাগতম, $username", color = Color(0xFF64748B), fontSize = 12.sp)
        Spacer(Modifier.height(15.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Payment SMS Detection", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(if (captureEnabled) "bKash / Nagad SMS monitoring চালু — অ্যাপের বাইরে থেকেও চলবে" else "SMS detection বন্ধ আছে", color = Color.White)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onToggleCapture(!captureEnabled) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)) {
                    Text(if (captureEnabled) "পজ করুন" else "SMS Permission দিন ও চালু করুন")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("Website Sync Settings", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Website HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = deviceToken, onValueChange = { deviceToken = it }, label = { Text("Private Device Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = firebaseApiKey, onValueChange = { firebaseApiKey = it }, label = { Text("Firebase API Key (ঐচ্ছিক)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Firebase API Key না দিলেও বর্তমান Website Sync আগের মতো কাজ করবে। শুধু API Key সংরক্ষণ করা হবে; Firebase সংযোগ চালু হবে না।", color = Color.Gray, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = syncEnabled, onCheckedChange = { syncEnabled = it }); Text("শুধু শনাক্ত পেমেন্ট SMS metadata website-এ পাঠান", color = Navy, fontSize = 12.sp) }
                Button(onClick = {
                    val cleanUrl = serverUrl.trim().trimEnd('/')
                    if (!cleanUrl.startsWith("https://") || deviceToken.isBlank()) configSaved = false
                    else { prefs.edit().putString("server_url", cleanUrl).putString("device_token", deviceToken.trim()).putString("firebase_api_key", firebaseApiKey.trim()).putBoolean("sync_enabled", syncEnabled).apply(); configSaved = true }
                }, modifier = Modifier.fillMaxWidth()) { Text("Save Sync Settings") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    enabled = !connectionBusy,
                    onClick = {
                        val cleanUrl = serverUrl.trim().trimEnd('/')
                        val token = deviceToken.trim()
                        if (!cleanUrl.startsWith("https://") || token.isBlank()) {
                            connectionResult = "আগে HTTPS Website URL ও Device Token সেভ/লিখুন।"
                            connectionGood = false
                        } else {
                            connectionBusy = true
                            connectionResult = "সার্ভার ও SMS Reader API পরীক্ষা হচ্ছে…"
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    var conn: HttpURLConnection? = null
                                    try {
                                        conn = (URL("$cleanUrl/api/device/health").openConnection() as HttpURLConnection).apply {
                                            requestMethod = "GET"
                                            connectTimeout = 12000
                                            readTimeout = 12000
                                            setRequestProperty("Authorization", "Bearer $token")
                                            setRequestProperty("Accept", "application/json")
                                        }
                                        val code = conn.responseCode
                                        when (code) {
                                            in 200..299 -> Pair(true, "সংযোগ সফল: SMS Reader API উত্তর দিয়েছে (HTTP $code)।")
                                            401, 403 -> Pair(false, "সার্ভার পাওয়া গেছে, কিন্তু Device Token গ্রহণ করেনি (HTTP $code)।")
                                            404 -> Pair(false, "ওয়েবসাইট চালু, কিন্তু /api/device/payment-sms API পাওয়া যায়নি (HTTP 404)।")
                                            405 -> Pair(false, "সার্ভার/API পাওয়া গেছে, তবে OPTIONS পরীক্ষা সমর্থন করে না (HTTP 405)। Token যাচাই নিশ্চিত নয়।")
                                            else -> Pair(false, "সার্ভার উত্তর দিয়েছে (HTTP $code); API সেটআপ পরীক্ষা করুন।")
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
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (connectionBusy) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                    else Text("Test Server Connection")
                }
                if (connectionResult.isNotBlank()) {
                    Text(connectionResult, color = if (connectionGood) Color(0xFF16834A) else Color(0xFFB36B00), fontSize = 11.sp)
                }
                Text("এই পরীক্ষা /api/device/health-এ Bearer Token যাচাই করে। এতে কোনো টাকা পাঠানো, পেমেন্ট বা Wallet পরিবর্তন হয় না।", color = Color.Gray, fontSize = 10.sp)
                OutlinedButton(
                    enabled = !connectionBusy,
                    onClick = {
                        val cleanUrl = serverUrl.trim().trimEnd('/')
                        val token = deviceToken.trim()
                        if (!cleanUrl.startsWith("https://") || token.isBlank()) {
                            connectionResult = "আগে HTTPS Website URL ও Device Token লিখে Save করুন।"
                            connectionGood = false
                        } else {
                            connectionBusy = true
                            connectionResult = "নিরাপদ Demo Test পাঠানো হচ্ছে…"
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    var conn: HttpURLConnection? = null
                                    try {
                                        conn = (URL("$cleanUrl/api/device/test").openConnection() as HttpURLConnection).apply {
                                            requestMethod = "POST"
                                            connectTimeout = 12000
                                            readTimeout = 12000
                                            doOutput = true
                                            setRequestProperty("Authorization", "Bearer $token")
                                            setRequestProperty("Content-Type", "application/json")
                                            setRequestProperty("Accept", "application/json")
                                        }
                                        val testId = "TEST-" + UUID.randomUUID().toString()
                                        conn.outputStream.use { it.write(JSONObject().put("testId", testId).toString().toByteArray(Charsets.UTF_8)) }
                                        val code = conn.responseCode
                                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                                        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                                        val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                                        if (code in 200..299 && json.optBoolean("testReceived")) {
                                            Pair(true, "সফল! সার্ভার Demo Test গ্রহণ করেছে। কোনো পেমেন্ট বা Wallet পরিবর্তন হয়নি।")
                                        } else if (code == 401 || code == 403) {
                                            Pair(false, "Device Token ভুল অথবা Render-এ SMS_READER_DEVICE_TOKEN সেট করা নেই।")
                                        } else {
                                            Pair(false, "Demo Test ব্যর্থ (HTTP $code): " + json.optString("error", "API উত্তর পরীক্ষা করুন"))
                                        }
                                    } catch (e: Exception) {
                                        Pair(false, "Demo Test ব্যর্থ: ${e.message ?: "নেটওয়ার্ক পরীক্ষা করুন"}")
                                    } finally { conn?.disconnect() }
                                }
                                connectionGood = result.first
                                connectionResult = result.second
                                connectionBusy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Send Demo SMS Test (No Money)") }
                Text(if (configSaved) "Settings saved on this phone." else "Render-এ SMS_READER_DEVICE_TOKEN সেট করে একই Token দিন। Token কাউকে দেবেন না।", color = Color.Gray, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Payment SMS History", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { refresh++ }) { Text("Refresh") }
        }
        Text("নিচে ৬টি স্থায়ী Demo Transaction আছে। ওয়েবসাইটে Package Payment Submit করার পর একই TrxID-সহ Demo SMS সার্ভারে পাঠান। Admin Panel থেকে অনুমোদন না দেওয়া পর্যন্ত অর্ডার সম্পন্ন হবে না।", color = Color(0xFF8A5200), fontSize = 11.sp)
        if (rows.isEmpty()) Text("এখনো কোনো bKash/Nagad SMS ধরা পড়েনি।", color = Color.Gray)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(rows) { item ->
                SmsCard(item, onSendDemo = { demoItem ->
                    val cleanUrl = serverUrl.trim().trimEnd('/')
                    val token = deviceToken.trim()
                    val trxId = demoItem.optString("trxId")
                    val method = demoItem.optString("method")
                    val amount = demoItem.optString("amount").toDoubleOrNull() ?: 0.0
                    if (!cleanUrl.startsWith("https://") || token.isBlank()) {
                        connectionResult = "আগে HTTPS Website URL ও Device Token লিখে Save করুন।"; connectionGood = false
                    } else if (!syncEnabled) {
                        connectionResult = "আগে Website Sync Settings-এ Sync চালু করে Save করুন।"; connectionGood = false
                    } else {
                        connectionBusy = true; connectionResult = "Demo SMS সার্ভারে পাঠানো হচ্ছে…"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                var conn: HttpURLConnection? = null
                                try {
                                    conn = (URL("$cleanUrl/api/device/demo-payment-sms").openConnection() as HttpURLConnection).apply {
                                        requestMethod = "POST"; connectTimeout = 12000; readTimeout = 12000; doOutput = true
                                        setRequestProperty("Authorization", "Bearer $token")
                                        setRequestProperty("Content-Type", "application/json")
                                        setRequestProperty("Accept", "application/json")
                                    }
                                    val payload = JSONObject().put("method", method).put("trxId", trxId).put("amount", amount).toString()
                                    conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                                    val code = conn.responseCode
                                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                                    val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                                    val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                                    if (code in 200..299 && json.optBoolean("success")) Pair(true, json.optString("message", "Demo SMS সার্ভারে পৌঁছেছে।"))
                                    else Pair(false, "Demo SMS পাঠানো যায়নি (HTTP $code): " + json.optString("error", "API পরীক্ষা করুন"))
                                } catch (e: Exception) { Pair(false, "Demo SMS পাঠানো যায়নি: ${e.message ?: "নেটওয়ার্ক পরীক্ষা করুন"}") }
                                finally { conn?.disconnect() }
                            }
                            connectionGood = result.first; connectionResult = result.second; connectionBusy = false
                        }
                    }
                })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Background notification চালু থাকবে। নেট না থাকলে WorkManager তথ্য Queue করে পরে পাঠাবে। Force Stop করলে monitoring বন্ধ হবে। SMS নিজে পেমেন্টের চূড়ান্ত প্রমাণ নয়।", color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable private fun SmsCard(item: JSONObject, onSendDemo: (JSONObject) -> Unit) {
    val method = item.optString("method")
    val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.optLong("time")))
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(method, color = Blue, fontSize = 17.sp, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text(item.optString("status"), color = if (item.optString("status") == "Matched") Color(0xFF16834A) else Color(0xFFB36B00), fontSize = 12.sp)
            }
            Text("৳ ${item.optString("amount", "—")}", color = Navy, fontSize = 23.sp)
            Text("TrxID: ${item.optString("trxId").ifBlank { "শনাক্ত হয়নি" }}", color = Color.DarkGray)
            Text("From: ${item.optString("sender")}  •  $stamp", color = Color.Gray, fontSize = 11.sp)
            if (item.optBoolean("testOnly")) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onSendDemo(item) }, modifier = Modifier.fillMaxWidth(), enabled = true,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309))) {
                    Text("এই Demo Transaction সার্ভারে পাঠান", color = Color.White)
                }
            }
        }
    }
}
