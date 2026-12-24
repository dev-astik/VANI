package com.example.vani.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.vani.commands.VaniAccessibilityService
import com.example.vani.components.VaniCard
import com.example.vani.theme.VaniTheme

private const val PREFS = "vani_prefs"
private const val KEY_DONE = "permissions_done"

/** Shows the permission screen on the first launch only, then the app. */
@Composable
fun PermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var done by remember { mutableStateOf(prefs.getBoolean(KEY_DONE, false)) }

    if (done) {
        content()
    } else {
        PermissionsScreen {
            prefs.edit().putBoolean(KEY_DONE, true).apply()
            done = true
        }
    }
}

private class Item(
    val title: String,
    val reason: String,
    val isOn: (Context) -> Boolean,
    /** Normal popup permission, or null if it needs a settings page. */
    val permission: String? = null,
    val settings: ((Context) -> Intent)? = null
)

private fun has(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun appPage(context: Context, action: String) =
    Intent(action, Uri.parse("package:${context.packageName}"))

private fun accessibilityOn(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ).orEmpty()
    val mine = ComponentName(context, VaniAccessibilityService::class.java)
    return enabled.split(":").any { ComponentName.unflattenFromString(it) == mine }
}

private fun items(): List<Item> = buildList {
    add(Item("Microphone (required)", "To hear your voice commands",
        { has(it, Manifest.permission.RECORD_AUDIO) }, Manifest.permission.RECORD_AUDIO))
    add(Item("Contacts", "To find people by name",
        { has(it, Manifest.permission.READ_CONTACTS) }, Manifest.permission.READ_CONTACTS))
    add(Item("Phone calls", "To call after you confirm",
        { has(it, Manifest.permission.CALL_PHONE) }, Manifest.permission.CALL_PHONE))
    if (Build.VERSION.SDK_INT >= 33) {
        add(Item("Notifications", "To show your reminders",
            { NotificationManagerCompat.from(it).areNotificationsEnabled() },
            Manifest.permission.POST_NOTIFICATIONS))
    }
    add(Item("Accessibility",
        "Lets VANI read the screen and tap for you: WhatsApp, YouTube, Spotify, lock, screenshot",
        { accessibilityOn(it) },
        settings = { Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) }))
    add(Item("Display over other apps", "To show the listening card",
        { Settings.canDrawOverlays(it) },
        settings = { appPage(it, Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }))
    add(Item("Modify system settings", "To change brightness and rotation",
        { Settings.System.canWrite(it) },
        settings = { appPage(it, Settings.ACTION_MANAGE_WRITE_SETTINGS) }))
    add(Item("Do Not Disturb", "To turn silent mode on and off",
        { (it.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted },
        settings = { Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }))
    if (Build.VERSION.SDK_INT >= 31) {
        add(Item("Alarms & reminders", "To remind you on time",
            { (it.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms() },
            settings = { appPage(it, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) }))
    }
}

@Composable
private fun PermissionsScreen(onContinue: () -> Unit) {
    val c = VaniTheme.colors
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val list = remember { items() }

    // changes when we come back from a popup or settings page, so switches re-check
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }

    var asked by remember { mutableStateOf("") }
    val popup = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh++
        // Android stops showing the popup after repeated "Deny"
        if (!granted && !activity.shouldShowRequestPermissionRationale(asked)) {
            open(appPage(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS))
        }
    }

    val micOn = refresh.let { has(context, Manifest.permission.RECORD_AUDIO) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text("Allow permissions", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("VANI needs these to control your phone by voice.", color = c.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list) { item ->
                val on = refresh.let { item.isOn(context) }
                VaniCard {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(item.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(item.reason, color = c.textSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = on,
                            colors = SwitchDefaults.colors(checkedTrackColor = c.primary),
                            onCheckedChange = { wanted ->
                                val settings = item.settings
                                when {
                                    settings != null -> open(settings(context))
                                    // turning off is only possible from the app's settings page
                                    !wanted || has(context, item.permission!!) ->
                                        open(appPage(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS))
                                    else -> {
                                        asked = item.permission
                                        popup.launch(item.permission)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        Button(
            onClick = onContinue,
            enabled = micOn,
            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(50.dp)
        ) {
            Text(if (micOn) "Continue" else "Turn on Microphone to continue")
        }
    }
}