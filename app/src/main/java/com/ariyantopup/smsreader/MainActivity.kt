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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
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
        captureState = granted
        if (granted) {
            prefsForPermission().edit().putBoolean("capture_enabled", true).apply()
            captureState = true
        } else {
            prefsForPermission().edit().putBoolean("capture_enabled", false).apply()
            captureState = false
            stopMonitorService()
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else if (granted) startMonitorServiceNow()
    }
    private fun prefsForPermission() = getSharedPreferences("payment_sms", MODE_PRIVATE)
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (captureState) startMonitorServiceNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep Android status-bar icons bright white and provide a dark area behind them.
        // This also works with Android 15+ edge-to-edge enforcement.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        window.statusBarColor = android.graphics.Color.rgb(9, 19, 38)
        val prefs = getSharedPreferences("payment_sms", MODE_PRIVATE)
        captureState = prefs.getBoolean("capture_enabled", false)
        setContent {
            LaunchedEffect(Unit) {
                // Ask for the runtime permissions on the first app launch, before login.
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
                    askSms.launch(Manifest.permission.RECEIVE_SMS)
                } else if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            var loggedIn by remember { mutableStateOf(false) }
            var loggedUsername by remember { mutableStateOf("") }
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Cyan, background = Pale)) {
                // Keep the status-bar inset dark while the dashboard content starts below it.
                Box(Modifier.fillMaxSize().background(Navy)) {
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
    var configSaved by remember { mutableStateOf(
        (prefs.getString("server_url", "") ?: "").startsWith("https://") &&
            !(prefs.getString("device_token", "") ?: "").isBlank()
    ) }
    var selectedTab by remember { mutableStateOf("Home") }
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("সব") }
    var connectionBusy by remember { mutableStateOf(false) }
    var connectionResult by remember { mutableStateOf("") }
    var connectionGood by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val rows = remember(refresh) {
        val arr = JSONArray(prefs.getString("items", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(arr.length() - 1 - it) }
            .filterNot { it.optBoolean("testOnly") || it.optString("trxId").startsWith("TEST-") }
    }
    val usedCount = rows.count { it.optString("status").equals("Synced", true) }
    val unusedCount = (rows.size - usedCount).coerceAtLeast(0)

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
        serverUrl = cleanUrl; deviceToken = token; configSaved = true
        connectionResult = "সেটিংস সেভ হয়েছে।"; connectionGood = true
        return true
    }
    fun runDiagnostic(isTest: Boolean) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        val token = deviceToken.trim()
        if (!cleanUrl.startsWith("https://") || token.isBlank()) {
            connectionResult = "আগে Website URL ও Device Token সেভ করুন।"; connectionGood = false; return
        }
        connectionBusy = true
        connectionResult = "সার্ভারের অবস্থা পরীক্ষা হচ্ছে…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                var conn: HttpURLConnection? = null
                try {
                    val endpoint = if (isTest) "$cleanUrl/api/device/test" else "$cleanUrl/api/device/health"
                    conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = if (isTest) "POST" else "GET"; connectTimeout = 12000; readTimeout = 12000
                        setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Accept", "application/json")
                        if (isTest) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
                    }
                    if (isTest) conn.outputStream.use { it.write(JSONObject().put("testId", "TEST-" + UUID.randomUUID()).toString().toByteArray()) }
                    val code = conn.responseCode
                    when {
                        code in 200..299 && isTest -> Pair(true, "নিরাপদ Test Request গ্রহণ করেছে (HTTP $code)।")
                        code in 200..299 -> Pair(true, "সার্ভার সংযোগ সফল (HTTP $code)।")
                        code == 401 || code == 403 -> Pair(false, "Device Token সঠিক নয়।")
                        code == 404 -> Pair(false, "API Route পাওয়া যায়নি (HTTP 404)।")
                        else -> Pair(false, "সার্ভার উত্তর দিয়েছে (HTTP $code)।")
                    }
                } catch (e: Exception) { Pair(false, "সংযোগ ব্যর্থ: ${e.message ?: "নেটওয়ার্ক পরীক্ষা করুন"}") }
                finally { conn?.disconnect() }
            }
            connectionGood = result.first; connectionResult = result.second; connectionBusy = false
        }
    }
    fun openAppDetails() {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:" + context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
    fun openBatterySettings() {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(android.net.Uri.parse("package:" + context.packageName))
            else Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:" + context.packageName))
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { openAppDetails() }
    }
    if (!configSaved) {
        Column(Modifier.fillMaxSize().background(Color(0xFFF4F5F9)).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Text("ARIYANTOPUP", color = Color(0xFF0867D9), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("প্রথমবারের Backend Configuration", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Website HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = deviceToken, onValueChange = { deviceToken = it }, label = { Text("SMS Reader Device Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = syncEnabled, onCheckedChange = { syncEnabled = it })
                        Text("শনাক্ত পেমেন্টের তথ্য Website-এ Sync করুন", fontSize = 12.sp)
                    }
                    Button(onClick = { if (saveSettings()) selectedTab = "Home" }, modifier = Modifier.fillMaxWidth()) { Text("Save Settings") }
                    if (connectionResult.isNotBlank()) Text(connectionResult, color = if (connectionGood) Color(0xFF16834A) else Color.Red)
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().background(Color(0xFFF4F5F9))) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(when (selectedTab) { "Home" -> "শুভ দুপুর"; "Transactions" -> "লেনদেন"; else -> "সেটিংস" },
                    color = Color(0xFF101116), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                if (selectedTab == "Home") Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(Color(0xFF18A957), CircleShape))
                    Spacer(Modifier.width(7.dp)); Text("SMS READER • Online", color = Color.DarkGray, fontSize = 12.sp)
                }
            }
            TextButton(onClick = onLogout) { Text("লগআউট", color = Color(0xFF0872DF)) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                "Home" -> LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp)
                ) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1268EE)),
                            shape = RoundedCornerShape(25.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("আজকের লেনদেন", color = Color(0xFFDCEBFF), fontSize = 13.sp)
                                    Text(rows.size.toString(), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                                    Surface(color = Color(0xFF367FEF), shape = RoundedCornerShape(20.dp)) {
                                        Text("ব্যবহারের হার", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                    }
                                }
                                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(progress = { if (rows.isEmpty()) 0f else usedCount.toFloat() / rows.size.coerceAtLeast(1) },
                                        modifier = Modifier.fillMaxSize(), color = Color(0xFF9ABEFF), trackColor = Color(0xFF397DEB), strokeWidth = 10.dp)
                                    Text("${if (rows.isEmpty()) 0 else (usedCount * 100 / rows.size.coerceAtLeast(1))}%", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SummaryTile("অব্যবহৃত SMS", unusedCount.toString(), Color(0xFFE39B18), Modifier.weight(1f))
                            SummaryTile("ব্যবহৃত SMS", usedCount.toString(), Color(0xFF159B50), Modifier.weight(1f))
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Text("এই সপ্তাহ", color = Color(0xFF15171C), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(18.dp))
                                val days = listOf("শ", "র", "সো", "ম", "বু", "বৃ", "শু")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                                    days.forEachIndexed { index, day ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Box(Modifier.width(13.dp).height(if (index == 6) 34.dp else 12.dp).background(
                                                if (index == 6) Color(0xFF0872E8) else Color(0xFFD9E8F8), RoundedCornerShape(8.dp)))
                                            Text(day, color = Color.DarkGray, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SummaryTile("আজকের টাকা", "৳ 0", Color(0xFF111827), Modifier.weight(1f))
                            SummaryTile("মোট আয় (আনুমানিক)", "৳ 0", Color(0xFF0872D8), Modifier.weight(1f))
                        }
                    }
                    item {
                        Text("সর্বশেষ SMS: ${rows.firstOrNull()?.optString("trxId") ?: "এখনো কোনো SMS আসেনি"}",
                            color = Color.Gray, fontSize = 11.sp)
                        Text("SMS তথ্য শুধু লেনদেন শনাক্ত করতে ব্যবহৃত হয়; টাকা পাওয়ার চূড়ান্ত প্রমাণ নয়।",
                            color = Color.Gray, fontSize = 10.sp)
                    }
                }
                "Transactions" -> Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                    OutlinedTextField(value = search, onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("TrxID বা পরিমাণ খুঁজুন") },
                        shape = RoundedCornerShape(14.dp))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("সব", "অব্যবহৃত", "ব্যবহৃত").forEach { option ->
                            FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) })
                        }
                    }
                    Text("মোট ${rows.size} টি", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(vertical = 5.dp))
                    val visibleRows = rows.filter {
                        val matchesSearch = it.optString("trxId").contains(search, true) || it.optString("amount").contains(search, true) || it.optString("method").contains(search, true)
                        val isUsed = it.optString("status").equals("Synced", true)
                        matchesSearch && when (filter) { "ব্যবহৃত" -> isUsed; "অব্যবহৃত" -> !isUsed; else -> true }
                    }
                    if (visibleRows.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(if (rows.isEmpty()) "এখনো কোনো bKash/Nagad SMS ধরা পড়েনি।" else "কোনো লেনদেন পাওয়া যায়নি।", color = Color.Gray)
                    } else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 14.dp)) {
                        items(visibleRows) { SmsCard(it) }
                    }
                }
                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                    SettingsRow("SMS পারমিশন", "bKash / Nagad / Rocket SMS পড়ার জন্য", if (captureEnabled) "চালু" else "বন্ধ", Color(0xFF168C4A)) {
                        onToggleCapture(true)
                    }
                    SettingsRow("ব্যাটারি অপ্টিমাইজেশন বন্ধ", "অ্যাপ ব্যাকগ্রাউন্ডে চলতে সাহায্য করে", "Unrestricted") { openBatterySettings() }
                    SettingsRow("নোটিফিকেশন", "চালু থাকলে নোটিফিকেশন দেখাবে", "চালু করুন") { openAppDetails() }
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("সব সময় চালু রাখুন", color = Color(0xFF15171C), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Foreground Service / SMS Monitoring", color = Color.Gray, fontSize = 11.sp)
                                Text(if (captureEnabled) "চালু আছে" else "বন্ধ আছে",
                                    color = if (captureEnabled) Color(0xFF168C4A) else Color.Gray, fontSize = 11.sp)
                            }
                            Switch(checked = captureEnabled, onCheckedChange = { onToggleCapture(it) })
                        }
                    }
                    SettingsRow("Autostart / অ্যাপ সেটিংস", "কিছু ফোনে আলাদা Autostart চালু করতে হয়", "খুলুন") { openAppDetails() }
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("সার্ভার পারমিশন একসাথে দিন", color = Color(0xFF0872D8), fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Website HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = deviceToken, onValueChange = { deviceToken = it }, label = { Text("Private Device Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = syncEnabled, onCheckedChange = { syncEnabled = it })
                                Text("Payment SMS metadata Sync চালু", fontSize = 12.sp)
                            }
                            Button(onClick = { saveSettings() }, modifier = Modifier.fillMaxWidth()) { Text("সব পারমিশন একসাথে দিন") }
                            OutlinedButton(onClick = { runDiagnostic(false) }, enabled = !connectionBusy, modifier = Modifier.fillMaxWidth()) {
                                Text(if (connectionBusy) "পরীক্ষা হচ্ছে…" else "সার্ভার সংযোগ পরীক্ষা")
                            }
                            OutlinedButton(onClick = { runDiagnostic(true) }, enabled = !connectionBusy, modifier = Modifier.fillMaxWidth()) { Text("নিরাপদ Test Request") }
                            if (connectionResult.isNotBlank()) Text(connectionResult, color = if (connectionGood) Color(0xFF16834A) else Color(0xFFB3261E), fontSize = 12.sp)
                        }
                    }
                    TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("লগআউট") }
                    Text("SMS READER • V1.1\nশুধু bKash / Nagad / Rocket-এর SMS শনাক্ত করা হয়; অন্য কোনো SMS পড়া বা সংরক্ষণ করা হয় না।",
                        color = Color.Gray, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp))
                }
            }
        }
        NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
            listOf("Home", "Transactions", "Settings").forEach { tab ->
                NavigationBarItem(selected = selectedTab == tab, onClick = { selectedTab = tab },
                    icon = {
                        Icon(
                            imageVector = when (tab) {
                                "Home" -> Icons.Filled.Home
                                "Transactions" -> Icons.Filled.ReceiptLong
                                else -> Icons.Filled.Settings
                            },
                            contentDescription = when (tab) {
                                "Home" -> "হোম"
                                "Transactions" -> "লেনদেন"
                                else -> "সেটিংস"
                            },
                            modifier = Modifier.size(23.dp)
                        )
                    },
                    label = { Text(when (tab) { "Home" -> "হোম"; "Transactions" -> "লেনদেন"; else -> "সেটিংস" }, fontSize = 11.sp, fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium) })
            }
        }
    }
}

@Composable
private fun SummaryTile(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text(value, color = valueColor, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String, status: String, statusColor: Color = Color(0xFF168C4A), onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 14.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color(0xFF15171C), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Color.Gray, fontSize = 11.sp)
            }
            Surface(color = Color(0xFFE7F7EC), shape = RoundedCornerShape(8.dp)) {
                Text(status, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
            }
            Text("›", color = Color.Gray, fontSize = 22.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable private fun SmsCard(item: JSONObject) {
    val method = item.optString("method")
    val stamp = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date(item.optLong("time")))
    val isBkash = method.contains("bkash", true)
    val accent = if (isBkash) Color(0xFFD5005B) else Color(0xFFE58A00)
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                Text(if (isBkash) "B" else "N", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(method, color = Color(0xFF15171C), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("TrxID: ${item.optString("trxId").ifBlank { "শনাক্ত হয়নি" }}", color = Color.DarkGray, fontSize = 12.sp)
                Text(stamp, color = Color.Gray, fontSize = 11.sp)
                Text("লাহান: ${item.optString("status", "অব্যবহৃত")}", color = Color(0xFF0872D8), fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("৳ ${item.optString("amount", "—")}", color = Color(0xFF111827), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(if (item.optString("status").equals("Synced", true)) "ব্যবহৃত" else "অব্যবহৃত",
                    color = Color(0xFF0872D8), fontSize = 10.sp)
            }
        }
    }
}
