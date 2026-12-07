package com.shaeed.fcmclient.myui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.messaging.FirebaseMessaging
import com.shaeed.fcmclient.GlobalConfig
import com.shaeed.fcmclient.data.AppMode
import com.shaeed.fcmclient.util.PermissionsHelper
import com.shaeed.fcmclient.util.VoipAppHelper
import com.shaeed.fcmclient.network.RetrofitClient
import com.shaeed.fcmclient.data.PrefKeys
import com.shaeed.fcmclient.data.SharedPreferences
import com.shaeed.fcmclient.data.VoipApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController) {
    val token = getFCMToken()
    var serverResponse by remember { mutableStateOf("") }
    val context = LocalContext.current
    val rememberCoroutineScope = rememberCoroutineScope()

    var fullScreenIntentGranted by remember {
        mutableStateOf(PermissionsHelper.canUseFullScreenIntent(context))
    }
    var drawOverlaysGranted by remember {
        mutableStateOf(PermissionsHelper.canDrawOverlays(context))
    }
    var selectedVoipApp by remember { mutableStateOf(VoipAppHelper.getSelectedApp(context)) }
    var installedVoipApps by remember {
        mutableStateOf(VoipApp.entries.filter { VoipAppHelper.isInstalled(context, it) }.toSet())
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                fullScreenIntentGranted = PermissionsHelper.canUseFullScreenIntent(context)
                drawOverlaysGranted = PermissionsHelper.canDrawOverlays(context)
                installedVoipApps =
                    VoipApp.entries.filter { VoipAppHelper.isInstalled(context, it) }.toSet()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO){ checkAndReregister(context) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("⚙️ Settings") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate("about") }) {
                        Icon(Icons.Default.Info, contentDescription = "About")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!drawOverlaysGranted) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Auto-open ${selectedVoipApp.displayName} on Calls (Screen On)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "\"Display over other apps\" permission is required to automatically " +
                                "open ${selectedVoipApp.displayName} when a call arrives and your screen is on. " +
                                "Without it, you must tap the notification manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }) {
                            Text("Grant Permission")
                        }
                    }
                }
            }

            if (!fullScreenIntentGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Auto-open ${selectedVoipApp.displayName} on Calls",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Android 14+ requires explicit permission to automatically open " +
                                "${selectedVoipApp.displayName} when a call arrives. " +
                                "Without it, you must tap the notification manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }) {
                            Text("Grant Permission")
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("VoIP Client", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Used when a call notification auto-opens a client, and when you tap " +
                            "the call button in Call History.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    VoipApp.entries.forEach { app ->
                        val select = {
                            selectedVoipApp = app
                            VoipAppHelper.setSelectedApp(context, app)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selectedVoipApp == app,
                                    onClick = select,
                                    role = Role.RadioButton
                                )
                        ) {
                            // onClick = null: the Row above owns the click and the a11y node.
                            RadioButton(
                                selected = selectedVoipApp == app,
                                onClick = null
                            )
                            Text(app.displayName, modifier = Modifier.padding(start = 8.dp))
                            if (app !in installedVoipApps) {
                                Text(
                                    "not installed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("FCM Token", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = token,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                            .padding(8.dp)
                            .fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = {
                        rememberCoroutineScope.launch {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Token", token)
                            clipboard.setPrimaryClip(clip)
                        }

                    }) {
                        Text("Copy Token")
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    var ipAddress by remember {
                        mutableStateOf(SharedPreferences.getKeyValue(context, PrefKeys.IP_ADDRESS))
                    }
                    var username by remember {
                        mutableStateOf(SharedPreferences.getKeyValue(context, PrefKeys.SIP_SERVER_USER))
                    }
//                    var userPass by remember {
//                        mutableStateOf(SharedPreferences.getKeyValue(context, PrefKeys.SIP_SERVER_PASS))
//                    }
                    var username2 by remember {
                        mutableStateOf(SharedPreferences.getKeyValue(context, PrefKeys.SIP_SERVER_USER2))
                    }
                    var selectedMode by remember {
                        mutableStateOf(SharedPreferences.getKeyValue(context, PrefKeys.APP_MODE))
                    }

                    Text("Server Configuration", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))

                    if(GlobalConfig.compileMode == AppMode.SMS_MANAGER) {
                        Text("App Mode", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedMode == AppMode.SERVER,
                                onClick = { selectedMode = AppMode.SERVER }
                            )
                            Text("Server", modifier = Modifier.padding(start = 8.dp))
                            Spacer(modifier = Modifier.weight(1f))
                            RadioButton(
                                selected = selectedMode == AppMode.CLIENT,
                                onClick = { selectedMode = AppMode.CLIENT }
                            )
                            Text("Client", modifier = Modifier.padding(start = 8.dp))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    TextField(
                        value = ipAddress,
                        onValueChange = { ipAddress = it },
                        label = { Text("Server Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    TextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("SIP username") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

//                    TextField(
//                        value = userPass,
//                        onValueChange = { userPass = it },
//                        label = { Text("SIP Password") },
//                        modifier = Modifier.fillMaxWidth()
//                    )
//                    Spacer(modifier = Modifier.height(8.dp))

                    if(GlobalConfig.compileMode == AppMode.SMS_MANAGER && selectedMode == AppMode.SERVER) {
                        TextField(
                            value = username2,
                            onValueChange = { username2 = it },
                            label = { Text("SIP username 2") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Button(onClick = {
                        SharedPreferences.saveKeyValue(context, PrefKeys.APP_MODE, selectedMode)
                        SharedPreferences.saveKeyValue(context, PrefKeys.IP_ADDRESS, ipAddress)
                        SharedPreferences.saveKeyValue(context, PrefKeys.SIP_SERVER_USER, username)
                        SharedPreferences.saveKeyValue(context, PrefKeys.SIP_SERVER_USER2, username2)
                        // SharedPreferences.saveKeyValue(context, PrefKeys.SIP_SERVER_PASS, userPass)
                        CoroutineScope(Dispatchers.IO).launch {
                            serverResponse = RetrofitClient.uploadFCMToServer(context, token)
                        }
                    }) {
                        Text("Save & Connect")
                    }
                }
            }

            if (serverResponse.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = serverResponse,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                elevation = CardDefaults.cardElevation(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Restart SIPConnect Server",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Warning: This will restart the SIPConnect server (asterisk). Please" +
                                " restart only if its not responding or there is errors." +
                                " Restarting it will end any active call connected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp).fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                serverResponse = RetrofitClient.restartSip(context)
                                Log.d("SettingsScreen", serverResponse)
                            }
                        },
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Danger",
                            tint = MaterialTheme.colorScheme.onError
                        )
                        Spacer(modifier = Modifier.width(8.dp)) // Add some spacing
                        Text("Restart", color = MaterialTheme.colorScheme.onError)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun getFCMToken(): String {
    var token by remember { mutableStateOf("Fetching token...") }
    LaunchedEffect(Unit) {
        FirebaseMessaging.getInstance().token.addOnSuccessListener {
            token = it
        }
    }
    return token
}

suspend fun checkAndReregister(context: Context) {
    if (SharedPreferences.getKeyValue(context, PrefKeys.IP_ADDRESS) == ""
        || SharedPreferences.getKeyValue(context, PrefKeys.SIP_SERVER_USER) == "") {
        return
    }

    val token = FirebaseMessaging.getInstance().token.await()
    val serverToken = RetrofitClient.getTokenFromServer(context)
    if (serverToken == null || serverToken != token) {
        RetrofitClient.uploadFCMToServer(context, token)
    }
}
