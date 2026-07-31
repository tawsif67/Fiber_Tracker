package com.example.fibertracker

import android.app.DatePickerDialog
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fibertracker.models.FiberIncident
import com.example.fibertracker.models.FiberHistory
import com.example.fibertracker.network.CloudRequest
import com.example.fibertracker.network.RetrofitClient
import com.example.fibertracker.ui.theme.FiberTrackerTheme
import com.example.fibertracker.utils.NotificationHelper
import com.example.fibertracker.utils.NotificationParser
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.OutputStream
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            FiberTrackerTheme {
                AppNavigator()
            }
        }
    }
}

enum class Screen { Login, Dashboard, FiberTracker, Analytics }

@Composable
fun AppNavigator() {
    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("fiber_tracker_prefs", android.content.Context.MODE_PRIVATE) }
    val isLoggedInInitial = remember { sharedPrefs.getBoolean("is_logged_in", false) }
    
    var currentScreen by remember { mutableStateOf(if (isLoggedInInitial) Screen.Dashboard else Screen.Login) }
    var selectedHopForAnalytics by remember { mutableStateOf<Pair<String, String>?>(null) } // HopName, Database
    
    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "ScreenTransition"
    ) { screen ->
        when (screen) {
            Screen.Login -> LoginScreen(onLoginSuccess = { 
                sharedPrefs.edit().putBoolean("is_logged_in", true).apply()
                currentScreen = Screen.Dashboard 
            })
            Screen.Dashboard -> DashboardScreen(
                onModuleSelect = { module ->
                    if (module == "Fiber Tracker") currentScreen = Screen.FiberTracker
                },
                onLogout = { 
                    sharedPrefs.edit().putBoolean("is_logged_in", false).apply()
                    currentScreen = Screen.Login 
                }
            )
            Screen.FiberTracker -> FiberTrackerScreen(
                onBack = { currentScreen = Screen.Dashboard },
                onHopClick = { hop, db ->
                    selectedHopForAnalytics = hop to db
                    currentScreen = Screen.Analytics
                }
            )
            Screen.Analytics -> selectedHopForAnalytics?.let { (hop, db) ->
                AnalyticsScreen(
                    hopName = hop,
                    database = db,
                    onBack = { currentScreen = Screen.FiberTracker }
                )
            }
        }
    }
}

@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)))),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.85f).padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Secure Login", style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Text("Optical Transmission Tracker", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF00E5FF))
                Spacer(modifier = Modifier.height(40.dp))
                OutlinedTextField(
                    value = username, onValueChange = { username = it },
                    label = { Text("User ID", color = Color.White.copy(alpha = 0.6f)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = Color.White, focusedTextColor = Color.White, focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color.White.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(modifier = Modifier.height(20.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("Password", color = Color.White.copy(alpha = 0.6f)) },
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = Color.White, focusedTextColor = Color.White, focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color.White.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(modifier = Modifier.height(40.dp))
                Button(
                    onClick = {
                        if (username == "tawsif" && password == "1234") onLoginSuccess()
                        else Toast.makeText(context, "Access Denied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(16.dp),
                    elevation = ButtonDefaults.buttonElevation(8.dp)
                ) {
                    Text("SIGN IN", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFF0D1B2A))
                }
                TextButton(onClick = onLoginSuccess, modifier = Modifier.padding(top = 16.dp)) {
                    Text("Continue as Guest", color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(onModuleSelect: (String) -> Unit, onLogout: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF1B2735), Color(0xFF090A0F)), radius = 2000f))
            .padding(24.dp)
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Command Center", style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.Black)
                Text("Operational Modules", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onLogout, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))) {
                Icon(Icons.Default.Logout, "Logout", tint = Color.White)
            }
        }
        Spacer(modifier = Modifier.height(48.dp))
        DashboardCard("Fiber Tracker", "Live monitoring & reporting", Icons.Default.Router, Color(0xFF2196F3), onModuleSelect)
        Spacer(modifier = Modifier.height(20.dp))
        DashboardCard("Patrolling", "Field team geolocation", Icons.Default.Explore, Color(0xFF00C853), onModuleSelect)
        Spacer(modifier = Modifier.height(20.dp))
        DashboardCard("Maintenance POCs", "Critical contact directory", Icons.Default.Contacts, Color(0xFFFFAB00), onModuleSelect)
    }
}

@Composable
fun DashboardCard(title: String, subtitle: String, icon: ImageVector, color: Color, onClick: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().height(130.dp).clickable { onClick(title) },
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Row(modifier = Modifier.fillMaxSize().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(64.dp).background(color.copy(alpha = 0.15f), RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(36.dp))
            }
            Spacer(modifier = Modifier.width(24.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.5f))
            }
            Spacer(modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = 0.3f))
        }
    }
}

@Composable
fun FiberTrackerScreen(onBack: () -> Unit, onHopClick: (String, String) -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    
    val activeIncidents = remember { mutableStateListOf<FiberIncident>() }
    val archivedIncidents = remember { mutableStateListOf<FiberIncident>() }
    
    var showEntryTypeDialog by remember { mutableStateOf(false) }
    var showParseDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedIncident by remember { mutableStateOf<FiberIncident?>(null) }
    
    var showArchive by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }

    val graphicsLayer = rememberGraphicsLayer()
    var isCapturing by remember { mutableStateOf(false) }

    var currentTime by remember { 
        val sdf = SimpleDateFormat("h:mm a", Locale.ENGLISH)
        mutableStateOf(sdf.format(Date()))
    }

    val sentNotifications = remember { mutableStateListOf<String>() }

    LaunchedEffect(showArchive) {
        while(true) {
            if (!showArchive) {
                isRefreshing = true
                fetchCloudIncidents("OSN") { osnList ->
                    fetchCloudIncidents("Dark") { darkList ->
                        val combined = (osnList.map { cleanGibberish(it) } + darkList.map { cleanGibberish(it) })
                        activeIncidents.clear()
                        activeIncidents.addAll(combined)
                        isRefreshing = false

                        // Check for thresholds
                        combined.forEach { incident ->
                            val hours = incident.age.substringBefore(" hr").trim().toIntOrNull() ?: 0
                            val hop = incident.hop
                            listOf(3, 4, 5).forEach { threshold ->
                                if (hours >= threshold) {
                                    val key = "${hop}_$threshold"
                                    if (!sentNotifications.contains(key)) {
                                        NotificationHelper.showSlaAlert(context, hop, threshold)
                                        sentNotifications.add(key)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            delay(30000)
        }
    }

    LaunchedEffect(Unit) {
        while(true) {
            val sdf = SimpleDateFormat("h:mm a", Locale.ENGLISH)
            currentTime = sdf.format(Date())
            delay(60000)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A1929))) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Spacer(modifier = Modifier.height(32.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(text = if (showArchive) "Archive" else "Fiber Tracker", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { showArchive = !showArchive }) {
                    Icon(if (showArchive) Icons.Default.FormatListBulleted else Icons.Default.Update, contentDescription = "Toggle Archive", tint = Color(0xFF00E5FF))
                }
            }

            if (isRefreshing && !showArchive) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp).padding(vertical = 8.dp), color = Color(0xFF00E5FF), trackColor = Color.White.copy(alpha = 0.1f))
            } else {
                Spacer(modifier = Modifier.height(18.dp))
            }

            if (!showArchive) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { showEntryTypeDialog = true },
                        modifier = Modifier.weight(1f).height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3)),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(4.dp)
                    ) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Incident", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                focusManager.clearFocus()
                                isCapturing = true
                                delay(200) 
                                val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                                saveBitmapToGallery(context, bitmap)
                                isCapturing = false
                                Toast.makeText(context, "Report Generated", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(0.6f).height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF673AB7)),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(4.dp)
                    ) {
                        Icon(Icons.Default.PhotoCamera, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Capture", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (activeIncidents.isNotEmpty()) {
                    val tableModifier = if (isCapturing) Modifier.width(1400.dp) else Modifier.fillMaxWidth()
                    Box(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).drawWithContent {
                        graphicsLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(graphicsLayer)
                    }) {
                        UnifiedIncidentTable(
                            incidents = activeIncidents,
                            currentTime = currentTime,
                            modifier = tableModifier,
                            isCapturing = isCapturing,
                            onRemove = { activeIncidents.remove(it) },
                            onRowClick = {
                                selectedIncident = it
                                showEditDialog = true
                            },
                            onUpdate = { updated ->
                                val index = activeIncidents.indexOfFirst { it.id == updated.id }
                                if (index != -1) {
                                    activeIncidents[index] = updated
                                    syncToCloud(updated, "sync") { _, _ -> }
                                }
                            },
                            onHopNameClick = { hop, db -> onHopClick(hop, db) }
                        )
                    }
                } else {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text("Monitoring... No active outages detected.", color = Color.White.copy(alpha = 0.4f), fontWeight = FontWeight.Medium)
                    }
                }
            } else {
                if (archivedIncidents.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Historical records are temporarily local.", color = Color.White.copy(alpha = 0.4f))
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(archivedIncidents) { incident ->
                            ArchiveItem(
                                incident = incident,
                                onDelete = { archivedIncidents.remove(incident) },
                                onEdit = {
                                    selectedIncident = incident
                                    showEditDialog = true
                                },
                                onResolve = { 
                                    isSending = true
                                    syncToCloud(incident, "resolve") { success, responseText ->
                                        isSending = false
                                        if (success) {
                                            Toast.makeText(context, "Sync Complete", Toast.LENGTH_SHORT).show()
                                            archivedIncidents.remove(incident)
                                        } else {
                                            Toast.makeText(context, "Sync Failed", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Dialogs (Styled for AAA) ---
    if (showEntryTypeDialog) {
        AlertDialog(
            onDismissRequest = { showEntryTypeDialog = false },
            containerColor = Color(0xFF1B263B),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.7f),
            title = { Text("Input Method", fontWeight = FontWeight.Bold) },
            text = { Text("Select how to add the operational data.") },
            confirmButton = {
                Button(onClick = { 
                    showEntryTypeDialog = false
                    showParseDialog = true 
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))) { 
                    Icon(Icons.Default.Description, null)
                    Text(" Paste Message") 
                }
            },
            dismissButton = {
                Button(onClick = { 
                    showEntryTypeDialog = false
                    showManualDialog = true 
                }, colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f))) { 
                    Icon(Icons.Default.Edit, null)
                    Text(" Manual Log", color = Color.White) 
                }
            }
        )
    }

    if (showParseDialog) {
        var pasteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showParseDialog = false },
            containerColor = Color(0xFF1B263B),
            titleContentColor = Color.White,
            title = { Text("Data Parsing", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("Operational Message") },
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = Color.White, focusedTextColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (pasteText.isNotBlank()) {
                        val incident = NotificationParser.parse(pasteText)
                        activeIncidents.add(0, incident)
                        syncToCloud(incident, "sync") { _, _ -> }
                        showParseDialog = false
                    }
                }) { Text("INITIALIZE") }
            },
            dismissButton = { TextButton(onClick = { showParseDialog = false }) { Text("CANCEL", color = Color.White.copy(alpha = 0.5f)) } }
        )
    }

    if (showManualDialog) {
        var hop by remember { mutableStateOf("") }
        var ringLayer by remember { mutableStateOf("") }
        var vendor by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf(SimpleDateFormat("dd-MMMM-yy", Locale.ENGLISH).format(Date())) }
        var time by remember { mutableStateOf("") }
        var fault by remember { mutableStateOf("Fiber Break") }
        
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = Color(0xFF1B263B),
            titleContentColor = Color.White,
            title = { Text("Manual Data Entry", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val tfColors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = Color.White, focusedTextColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.2f), focusedBorderColor = Color(0xFF00E5FF))
                    OutlinedTextField(value = hop, onValueChange = { hop = it }, label = { Text("HOP ID") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ringLayer, onValueChange = { ringLayer = it }, label = { Text("Ring/Layer") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Service Vendor") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Incident Date") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Outage Time") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = fault, onValueChange = { fault = it }, label = { Text("Failure Mode") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                }
            },
            confirmButton = {
                Button(onClick = {
                    val incident = FiberIncident(database = "OSN", hop = hop, ringLayer = ringLayer, vendor = vendor, incidentTime = time, date = dateText, faultType = fault)
                    val finalIncident = incident.copy(age = calculateManualAge(time))
                    activeIncidents.add(0, finalIncident)
                    syncToCloud(finalIncident, "sync") { _, _ -> }
                    showManualDialog = false
                }) { Text("LOG DATA") }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text("CANCEL", color = Color.White.copy(alpha = 0.5f)) } }
        )
    }

    if (showEditDialog && selectedIncident != null) {
        IncidentResolveDialog(
            incident = selectedIncident!!,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                if (activeIncidents.contains(selectedIncident)) {
                    activeIncidents.remove(selectedIncident)
                    archivedIncidents.add(0, updated)
                } else {
                    val index = archivedIncidents.indexOf(selectedIncident)
                    if (index != -1) archivedIncidents[index] = updated
                }
                syncToCloud(updated, "sync") { _, _ -> }
                showEditDialog = false
            },
            onResolve = { updated ->
                isSending = true
                syncToCloud(updated, "resolve") { success, _ ->
                    isSending = false
                    if (success) {
                        activeIncidents.remove(selectedIncident)
                        archivedIncidents.remove(selectedIncident)
                        Toast.makeText(context, "Cloud Registry Updated", Toast.LENGTH_SHORT).show()
                        showEditDialog = false
                    } else {
                        Toast.makeText(context, "Sync Collision Error", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

@Composable
fun AnalyticsScreen(hopName: String, database: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var historyData by remember { mutableStateOf<List<FiberHistory>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var debugInfo by remember { mutableStateOf("") }
    var selectedPeriod by remember { mutableStateOf(0) } // 0=1m, 1=2m, 2=3m, 3=All
    val periods = listOf("1 Month", "2 Months", "3 Months", "All Time")

    LaunchedEffect(hopName) {
        debugInfo = "Connecting to $database database for HOP: $hopName..."
        RetrofitClient.instance.getHopHistory(database, hop = hopName).enqueue(object : Callback<List<FiberHistory>> {
            override fun onResponse(call: Call<List<FiberHistory>>, response: Response<List<FiberHistory>>) {
                if (response.isSuccessful) {
                    historyData = response.body() ?: emptyList()
                    debugInfo = if (historyData.isEmpty()) "Connection Successful, but NO historical data found in $database sheet." else ""
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown Server Error"
                    debugInfo = "Server Error (${response.code()}): $errorBody"
                    Toast.makeText(context, "Analytics Failed: ${response.code()}", Toast.LENGTH_LONG).show()
                }
                isLoading = false
            }
            override fun onFailure(call: Call<List<FiberHistory>>, t: Throwable) {
                debugInfo = "Network Failure: ${t.localizedMessage}"
                isLoading = false
            }
        })
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF090A0F)).padding(16.dp)) {
        Spacer(Modifier.height(32.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), CircleShape)) {
                Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(hopName, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Black)
                Text("Performance Analytics", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
            }
        }

        if (debugInfo.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(debugInfo, color = Color.Yellow, fontSize = 10.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(16.dp))

        ScrollableTabRow(
            selectedTabIndex = selectedPeriod,
            containerColor = Color.Transparent,
            contentColor = Color(0xFF00E5FF),
            divider = {},
            edgePadding = 0.dp
        ) {
            periods.forEachIndexed { index, title ->
                Tab(selected = selectedPeriod == index, onClick = { selectedPeriod = index },
                    text = { Text(title, fontWeight = if (selectedPeriod == index) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF00E5FF))
            }
        } else {
            val filteredData = filterByPeriod(historyData, selectedPeriod)
            val cutCount = filteredData.size
            val slaMet = filteredData.count { 
                val age = it.age?.substringBefore(" hr")?.toIntOrNull() ?: 0
                if (database == "Dark") age < 5 else age < 4 
            }
            val slaPercent = if (cutCount > 0) (slaMet * 100 / cutCount) else 100

            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatCard("Total Cuts", cutCount.toString(), Icons.Default.Warning, Color(0xFFFF5252), Modifier.weight(1f))
                    StatCard("SLA Score", "$slaPercent%", Icons.Default.CheckCircle, Color(0xFF00E676), Modifier.weight(1f))
                }
                Spacer(Modifier.height(24.dp))
                
                // Graphical Section
                Text("Monthly Cut Trend", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(16.dp))
                MiniBarChart(filteredData)
                
                Spacer(Modifier.height(32.dp))
                Text("Recent Incident Logs", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(16.dp))
                filteredData.take(5).forEach { history ->
                    HistoryItem(history)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun MiniBarChart(data: List<FiberHistory>) {
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val counts = IntArray(12) { 0 }
    
    data.forEach { 
        try {
            val dateStr = it.date ?: return@forEach
            val date = SimpleDateFormat("dd-MMMM-yy", Locale.ENGLISH).parse(dateStr)
            val cal = Calendar.getInstance().apply { time = date!! }
            counts[cal.get(Calendar.MONTH)]++
        } catch (e: Exception) {}
    }

    val max = (counts.maxOrNull() ?: 1).coerceAtLeast(1)

    Row(modifier = Modifier.fillMaxWidth().height(150.dp).background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
        counts.forEachIndexed { index, count ->
            val barHeight = (count.toFloat() / max) * 100
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.width(12.dp).height(barHeight.dp).background(Brush.verticalGradient(listOf(Color(0xFF00E5FF), Color(0xFF2196F3))), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                Spacer(Modifier.height(4.dp))
                Text(months[index].take(1), color = Color.White.copy(alpha = 0.4f), fontSize = 8.sp)
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(12.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Black)
            Text(label, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

@Composable
fun HistoryItem(history: FiberHistory) {
    Row(modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).background(Color(0xFF00E5FF), CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(history.date ?: "Unknown Date", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(history.fault ?: "Unknown Fault", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
        Text(history.age ?: "0 hr", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

private fun filterByPeriod(data: List<FiberHistory>, periodIndex: Int): List<FiberHistory> {
    if (periodIndex == 3) return data
    val monthsToSubtract = periodIndex + 1
    val limit = Calendar.getInstance().apply { add(Calendar.MONTH, -monthsToSubtract) }.time
    return data.filter { 
        try {
            val dateStr = it.date ?: return@filter false
            val d = SimpleDateFormat("dd-MMMM-yy", Locale.ENGLISH).parse(dateStr)
            d!!.after(limit)
        } catch (e: Exception) { false }
    }
}

@Composable
fun IncidentResolveDialog(
    incident: FiberIncident,
    onDismiss: () -> Unit,
    onSave: (FiberIncident) -> Unit,
    onResolve: (FiberIncident) -> Unit
) {
    val context = LocalContext.current
    var rootCause by remember { mutableStateOf(incident.rootCause) }
    var upTime by remember { mutableStateOf(incident.upTime) }
    var upDate by remember { mutableStateOf(incident.upDate) }
    var isUg by remember { mutableStateOf(incident.isUg) }
    var slaBreachReason by remember { mutableStateOf(incident.slaBreachReason) }
    var remarks by remember { mutableStateOf(incident.remarks) }

    val hoursDown = try {
        val ageStr = incident.age.substringBefore(" hr").trim()
        ageStr.toIntOrNull() ?: 0
    } catch (e: Exception) { 0 }
    
    val isSlaBreached = if (isUg) hoursDown >= 5 else hoursDown >= 4
    val isComplete = rootCause.isNotBlank() && upDate.isNotBlank() && upTime.isNotBlank() && (!isSlaBreached || slaBreachReason.isNotBlank())

    val calendar = Calendar.getInstance()
    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            upDate = SimpleDateFormat("dd-MMMM-yy", Locale.ENGLISH).format(cal.time)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B263B),
        titleContentColor = Color.White,
        title = { Text("Operational Lifecycle", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val tfColors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = Color.White, focusedTextColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.2f), focusedBorderColor = Color(0xFF00E5FF))
                OutlinedTextField(value = rootCause, onValueChange = { rootCause = it }, label = { Text("Determined Root Cause") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Topology: ", color = Color.White, fontWeight = FontWeight.Bold)
                    RadioButton(selected = isUg, onClick = { isUg = true }, colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF00E5FF)))
                    Text("UG", color = Color.White)
                    RadioButton(selected = !isUg, onClick = { isUg = false }, colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF00E5FF)))
                    Text("OH", color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = upDate, onValueChange = { upDate = it }, label = { Text("Restoration Date") },
                    readOnly = true,
                    colors = tfColors,
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = { IconButton(onClick = { datePickerDialog.show() }) { Icon(Icons.Default.CalendarToday, null, tint = Color.White) } }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = upTime, onValueChange = { upTime = it }, label = { Text("Restoration Time") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                
                if (isSlaBreached) {
                    Spacer(Modifier.height(12.dp))
                    Text("SLA THRESHOLD EXCEEDED", color = Color(0xFFFF5252), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    OutlinedTextField(value = slaBreachReason, onValueChange = { slaBreachReason = it }, label = { Text("Mandatory Breach Justification") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Additional Intel") }, colors = tfColors, shape = RoundedCornerShape(12.dp))
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    onSave(incident.copy(rootCause = rootCause, upTime = upTime, upDate = upDate, isUg = isUg, slaBreachReason = slaBreachReason, remarks = remarks))
                }) { Text("DRAFT", color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold) }
                
                Button(
                    enabled = isComplete,
                    onClick = {
                        onResolve(incident.copy(rootCause = rootCause, upTime = upTime, upDate = upDate, isUg = isUg, slaBreachReason = slaBreachReason, remarks = remarks, isResolved = true))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("RESOLVE", fontWeight = FontWeight.Black) }
            }
        }
    )
}

@Composable
fun ArchiveItem(
    incident: FiberIncident,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onResolve: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.06f)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("HOP: ${incident.hop}", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 18.sp)
                Box(modifier = Modifier.background(Color(0xFF00E5FF).copy(alpha = 0.1f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text("ARCHIVE", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("STATUS: ${if(incident.rootCause.isBlank()) "DRAFT (INCOMPLETE)" else "VERIFIED READY"}", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteForever, null, tint = Color(0xFFFF5252)) }
                if (incident.rootCause.isNotBlank() && incident.upTime.isNotBlank()) {
                   Button(onClick = onResolve, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)), shape = RoundedCornerShape(12.dp)) {
                       Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                       Spacer(Modifier.width(8.dp))
                       Text("SYNC", fontWeight = FontWeight.Black)
                   }
                }
            }
        }
    }
}

@Composable
fun UnifiedIncidentTable(
    incidents: List<FiberIncident>,
    currentTime: String,
    modifier: Modifier = Modifier,
    isCapturing: Boolean = false,
    onRemove: (FiberIncident) -> Unit,
    onRowClick: (FiberIncident) -> Unit,
    onUpdate: (FiberIncident) -> Unit,
    onHopNameClick: (String, String) -> Unit
) {
    val containerModifier = if (isCapturing) modifier else modifier.border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))
    
    Column(modifier = containerModifier) {
        Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF00E676)).padding(10.dp), contentAlignment = Alignment.Center) {
            Text(text = "OPTICAL TRANSMISSION STATUS AS OF $currentTime", fontWeight = FontWeight.Black, color = Color(0xFF001219), fontSize = 12.sp)
        }
        
        Row(modifier = Modifier.background(Color(0xFFFFD54F)).height(IntrinsicSize.Min)) {
            TableCell("HOP", 1.6f, true)
            TableCell("MODE", 0.8f, true)
            TableCell("PATH", 1.0f, true)
            TableCell("VNDR", 0.9f, true)
            TableCell("DATE", 0.9f, true)
            TableCell("DOWN", 0.8f, true)
            TableCell("AGE", 0.8f, true)
            TableCell("NOTES", 1.8f, true)
        }

        Column(modifier = Modifier.fillMaxWidth().background(if(isCapturing) Color.White else Color.Transparent)) {
            incidents.forEach { incident ->
                Row(modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onRowClick(incident) },
                            onLongPress = { onRowClick(incident) }
                        )
                    }
                ) {
                    val cellTextColor = if(isCapturing) Color.Black else Color.White
                    val cellBorderColor = if(isCapturing) Color.Black else Color.White.copy(alpha = 0.1f)
                    
                    // NEW: Clickable HOP name for Analytics
                    Box(modifier = Modifier.weight(1.6f).border(0.5.dp, cellBorderColor).padding(4.dp).fillMaxHeight().clickable { onHopNameClick(incident.hop, incident.database) }, contentAlignment = Alignment.Center) {
                        Text(incident.hop, fontSize = 10.sp, textAlign = TextAlign.Center, color = if(isCapturing) Color.Black else Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                    }

                    EditableTableCell(incident.faultType, 0.8f, isCapturing, cellTextColor, cellBorderColor) { onUpdate(incident.copy(faultType = it)) }
                    EditableTableCell(incident.ringLayer, 1.0f, isCapturing, cellTextColor, cellBorderColor) { onUpdate(incident.copy(ringLayer = it)) }
                    EditableTableCell(incident.vendor, 0.9f, isCapturing, cellTextColor, cellBorderColor) { onUpdate(incident.copy(vendor = it)) }
                    EditableTableCell(incident.date, 0.9f, isCapturing, cellTextColor, cellBorderColor) { onUpdate(incident.copy(date = it)) }
                    EditableTableCell(incident.incidentTime, 0.8f, isCapturing, cellTextColor, cellBorderColor) { 
                        onUpdate(incident.copy(incidentTime = it, age = calculateManualAge(it))) 
                    }
                    TableCell(incident.age, 0.8f, color = cellTextColor, borderColor = cellBorderColor)
                    EditableTableCell(incident.remarks, 1.8f, isCapturing, cellTextColor, cellBorderColor) { onUpdate(incident.copy(remarks = it)) }
                }
                
                if (!isCapturing) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onRemove(incident) }) {
                            Text("DISCARD", color = Color(0xFFFF5252), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = { onRowClick(incident) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("MANAGE", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Black)
                        }
                    }
                    Divider(color = Color.White.copy(alpha = 0.05f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
fun RowScope.EditableTableCell(
    text: String,
    weight: Float,
    isCapturing: Boolean = false,
    textColor: Color = Color.White,
    borderColor: Color = Color.White.copy(alpha = 0.1f),
    onValueChange: (String) -> Unit
) {
    var value by remember { mutableStateOf(text) }
    LaunchedEffect(text) { value = text }
    
    Box(modifier = Modifier.weight(weight).border(0.5.dp, borderColor).padding(4.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
        BasicTextField(
            value = value,
            onValueChange = { value = it; onValueChange(it) }, 
            textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = textColor),
            modifier = Modifier.fillMaxWidth(),
            cursorBrush = if (isCapturing) SolidColor(Color.Transparent) else SolidColor(textColor)
        )
    }
}

@Composable
fun RowScope.TableCell(
    text: String, 
    weight: Float, 
    isHeader: Boolean = false, 
    color: Color = Color.White,
    borderColor: Color = Color.White.copy(alpha = 0.1f)
) {
    Text(text = text, modifier = Modifier.weight(weight).border(0.5.dp, borderColor).padding(4.dp).fillMaxHeight(),
        fontSize = 10.sp, fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Black, textAlign = TextAlign.Center, color = if(isHeader) Color(0xFF001219) else color)
}

private fun cleanGibberish(incident: FiberIncident): FiberIncident {
    val safeDate = incident.date ?: ""
    val safeTime = incident.incidentTime ?: ""
    val cleanDate = if (safeDate.contains("T") || safeDate.contains("2026-")) {
        try {
            val inputSdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ENGLISH)
            val outputSdf = SimpleDateFormat("dd-MMMM-yy", Locale.ENGLISH)
            outputSdf.format(inputSdf.parse(safeDate) ?: Date())
        } catch (e: Exception) { safeDate }
    } else safeDate
    val cleanTime = if (safeTime.contains("1899-")) {
        try { safeTime.substringAfter("T").substringBeforeLast(":") } catch (e: Exception) { safeTime }
    } else safeTime
    return incident.copy(
        date = cleanDate,
        incidentTime = cleanTime,
        status = incident.status ?: "Pending",
        hop = incident.hop ?: "",
        faultType = incident.faultType ?: "",
        ringLayer = incident.ringLayer ?: "",
        vendor = incident.vendor ?: "",
        age = incident.age ?: "",
        rootCause = incident.rootCause ?: "",
        upTime = incident.upTime ?: "",
        upDate = incident.upDate ?: "",
        slaBreachReason = incident.slaBreachReason ?: "",
        remarks = incident.remarks ?: "",
        database = incident.database ?: "OSN"
    )
}

private fun calculateManualAge(incidentTime: String): String {
    try {
        val sdf = SimpleDateFormat("HH:mm", Locale.ENGLISH)
        val incidentDate = sdf.parse(incidentTime) ?: return ""
        val now = sdf.parse(SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date())) ?: return ""
        var diff = now.time - incidentDate.time
        if (diff < 0) diff += 24 * 60 * 60 * 1000
        val hrs = diff / (1000 * 60 * 60); val mins = (diff / (1000 * 60)) % 60
        return if (hrs > 0) "$hrs hr $mins mins" else "$mins mins"
    } catch (e: Exception) { return "" }
}

private fun fetchCloudIncidents(database: String, onResult: (List<FiberIncident>) -> Unit) {
    RetrofitClient.instance.getActiveIncidents(database).enqueue(object : Callback<List<FiberIncident>> {
        override fun onResponse(call: Call<List<FiberIncident>>, response: Response<List<FiberIncident>>) {
            onResult(response.body() ?: emptyList())
        }
        override fun onFailure(call: Call<List<FiberIncident>>, t: Throwable) { onResult(emptyList()) }
    })
}

private fun syncToCloud(incident: FiberIncident, action: String, onResult: (Boolean, String?) -> Unit) {
    val request = CloudRequest(action, incident)
    RetrofitClient.instance.updateIncident(request, incident.database).enqueue(object : Callback<ResponseBody> {
        override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
            onResult(response.isSuccessful, response.body()?.string() ?: response.errorBody()?.string())
        }
        override fun onFailure(call: Call<ResponseBody>, t: Throwable) { onResult(false, t.localizedMessage) }
    })
}

private fun saveBitmapToGallery(context: android.content.Context, bitmap: Bitmap) {
    val filename = "FiberTracker_${System.currentTimeMillis()}.png"
    var fos: OutputStream? = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.contentResolver?.also { resolver ->
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
            }
            val imageUri: Uri? = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            fos = imageUri?.let { resolver.openOutputStream(it) }
        }
    } else {
        val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val image = java.io.File(imagesDir, filename)
        fos = java.io.FileOutputStream(image)
    }
    fos?.use {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
    }
}
