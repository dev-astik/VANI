package com.example.vani

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

import androidx.core.content.ContextCompat
import androidx.core.net.toUri

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

import com.example.vani.ui.CommandsScreen
import com.example.vani.ui.NotificationScreen
import com.example.vani.ui.HomeScreen
import com.example.vani.ui.SettingsScreen

import com.example.vani.theme.ThemePrefs
import com.example.vani.theme.VaniTheme
import com.example.vani.components.BottomTab
import com.example.vani.components.VaniBottomBar
import com.example.vani.overlay.OverlayManager
import com.example.vani.notifications.NotificationHelper
import com.example.vani.notifications.NotificationStore
import com.example.vani.recent.RecentCommandStore


class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Load saved notifications and create the reminder channel
        NotificationStore.init(this)
        RecentCommandStore.init(this)
        NotificationHelper.createChannels(this)

        setContent {

            val systemDark = isSystemInDarkTheme()

            // Use the saved choice; follow the phone only if the user never picked one
            var isDark by rememberSaveable {
                mutableStateOf(ThemePrefs.load(this@MainActivity) ?: systemDark)
            }

            DisposableEffect(isDark) {

                this@MainActivity.enableEdgeToEdge(

                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) {
                        isDark
                    },

                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) {
                        isDark
                    }
                )

                onDispose {}
            }

            VaniTheme(darkTheme = isDark) {

                VaniApp(
                    onToggleTheme = {
                        isDark = !isDark
                        ThemePrefs.save(this@MainActivity, isDark)
                    }
                )
            }
        }
    }
}


// Navigation routes
object Routes {

    const val HOME = "home"
    const val COMMANDS = "commands"
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
}


// Bottom navigation route mapping
private fun BottomTab.route(): String {

    return when (this) {

        BottomTab.Home -> Routes.HOME

        BottomTab.Commands -> Routes.COMMANDS

        BottomTab.Notification -> Routes.NOTIFICATIONS

        BottomTab.Settings -> Routes.SETTINGS

    }
}


@Composable
fun VaniApp(onToggleTheme: () -> Unit) {

    val context = LocalContext.current


    // Microphone permission
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->

        if (granted) {
            OverlayManager.show(context)
        }
    }


    // Contacts, phone and notification permissions
    val appPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->

        results.forEach { (permission, granted) ->
            android.util.Log.d(
                "VANI_PERMISSION",
                "$permission granted: $granted"
            )
        }
    }


    LaunchedEffect(Unit) {

        val permissions = buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.CALL_PHONE)

            // Needed on Android 13+ so reminders can show system notifications
            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        appPermissions.launch(permissions.toTypedArray())
    }


    // Start voice assistant
    fun startVoice() {

        if (!Settings.canDrawOverlays(context)) {

            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    "package:${context.packageName}".toUri()
                )
            )

            return
        }


        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED


        if (hasMic) {

            OverlayManager.show(context)

        } else {

            micPermission.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }


    // Navigation controller
    val navController = rememberNavController()

    val backStackEntry by navController.currentBackStackEntryAsState()

    val currentRoute = backStackEntry?.destination?.route

    val selectedTab = BottomTab.entries.firstOrNull {
        it.route() == currentRoute
    } ?: BottomTab.Home


    // Navigation function
    fun navigateTo(route: String) {

        navController.navigate(route) {

            popUpTo(
                navController.graph.findStartDestination().id
            ) {
                saveState = true
            }

            launchSingleTop = true

            restoreState = true
        }
    }


    // Main application UI
    Scaffold(

        containerColor = VaniTheme.colors.bgBottom,

        bottomBar = {

            VaniBottomBar(

                selected = selectedTab,

                // red dot on the Notifications tab
                hasUnread = NotificationStore.items.any { !it.read },

                onSelect = {
                    navigateTo(it.route())
                }
            )
        }

    ) { padding ->

        NavHost(

            navController = navController,

            startDestination = Routes.HOME,

            modifier = Modifier.padding(
                bottom = padding.calculateBottomPadding()
            )

        ) {

            composable(Routes.HOME) {

                HomeScreen(

                    onMicClick = {
                        startVoice()
                    },

                    onThemeToggle = onToggleTheme,

                    // Command results are now logged in Notifications
                    onRecentClick = {
                        navigateTo(Routes.NOTIFICATIONS)
                    }
                )
            }


            composable(Routes.COMMANDS) {

                CommandsScreen()
            }


            composable(Routes.NOTIFICATIONS) {

                NotificationScreen()
            }


            composable(Routes.SETTINGS) {

                SettingsScreen()
            }
        }
    }
}