package com.example.vani.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vani.components.QuickActionRunner
import com.example.vani.components.QuickActionPrefs
import com.example.vani.components.QuickAction
import com.example.vani.components.IconTile
import com.example.vani.components.VaniCard
import com.example.vani.components.VaniVoiceWave
import com.example.vani.recent.RecentCommandStore
import com.example.vani.recent.RecentEntry
import com.example.vani.theme.VaniTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import java.util.Calendar

// ---------- Models ----------

private const val QUICK_ACTIONS_PER_ROW = 4
private const val RECENT_ON_HOME = 3

// ---------- Screen ----------

@Composable
fun HomeScreen(
    userName: String = "Astik",
    recentCommands: List<RecentEntry> = RecentCommandStore.items,
    onMicClick: () -> Unit = {},
    onThemeToggle: () -> Unit = {},
    onRecentClick: (RecentEntry) -> Unit = {},
) {
    val c = VaniTheme.colors
    val context = LocalContext.current

    // which quick actions are shown (saved on the phone)
    var quickActions by remember { mutableStateOf(QuickActionPrefs.load(context)) }
    var showEditor by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        HomeHeader(
            onThemeToggle = onThemeToggle
        )
        Spacer(Modifier.height(24.dp))
        Greeting(userName)
        Spacer(Modifier.height(8.dp))
        MicSection(onMicClick)
        Spacer(Modifier.height(16.dp))
        QuickActionsCard(
            actions = quickActions,
            onClick = { action ->
                val result = QuickActionRunner.run(context, action)
                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            },
            onEdit = { showEditor = true },
        )
        Spacer(Modifier.height(16.dp))
        RecentCommandsCard(recentCommands.take(RECENT_ON_HOME), onRecentClick)
        Spacer(Modifier.height(16.dp))
    }

    if (showEditor) {
        QuickActionEditor(
            selected = quickActions,
            onToggle = { action ->
                val updated = if (action in quickActions) quickActions - action else quickActions + action
                quickActions = updated
                QuickActionPrefs.save(context, updated)
            },
            onDismiss = { showEditor = false },
        )
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    runCatching { context.startActivity(intent) }
}

// ---------- Header ----------

@Composable
private fun HomeHeader(
    onThemeToggle: () -> Unit
) {
    val c = VaniTheme.colors

    Row(verticalAlignment = Alignment.CenterVertically) {

        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    Brush.linearGradient(
                        listOf(c.primaryLight, c.primaryDark)
                    ),
                    RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.GraphicEq,
                null,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(Modifier.size(12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                "VANI",
                color = c.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Your Smart Voice Assistant",
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }

        // Theme toggle (moon in dark mode, sun in light mode, like the design)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(c.card.copy(alpha = if (c.isDark) 0.7f else 0.9f))
                .clickable(onClick = onThemeToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (c.isDark) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                contentDescription = "Toggle theme",
                tint = if (c.isDark) Color.White else Color(0xFF1A1B2E),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

// ---------- Greeting ----------

private fun greetingForNow(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good Morning,"
        hour < 17 -> "Good Afternoon,"
        else -> "Good Evening,"
    }
}

@Composable
private fun Greeting(name: String) {
    val c = VaniTheme.colors
    Column(Modifier.padding(horizontal = 4.dp)) {
        Text(greetingForNow(), color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        Text("$name \uD83D\uDC4B", color = c.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("How can I help you today?", color = c.textSecondary, fontSize = 14.sp)
    }
}

// ---------- Mic button ----------

/**
 * Pulsing mic:
 *  - big smooth voice waves flowing behind the button
 *  - 3 ripple rings that keep expanding out of the mic and fading
 *  - the button itself "breathes" and shrinks a little when pressed
 */
@Composable
private fun MicSection(onClick: () -> Unit) {
    val c = VaniTheme.colors
    val anim = rememberInfiniteTransition(label = "mic")

    val ripple by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "ripple",
    )
    val breathe by anim.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "press")

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(250.dp),
            contentAlignment = Alignment.Center,
        ) {
            // 1) voice waves across the whole width
            VaniVoiceWave(
                level = 0.8f,
                speed = 0.8f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
            )

            // 2) expanding pulse rings
            val ringFill = c.primary
            val ringLine = c.primaryLight
            Canvas(Modifier.size(250.dp)) {
                val startR = 60.dp.toPx()
                val endR = size.minDimension / 2f
                repeat(3) { i ->
                    val p = (ripple + i / 3f) % 1f
                    val r = startR + (endR - startR) * p
                    val fade = 1f - p
                    drawCircle(ringFill.copy(alpha = 0.16f * fade), radius = r)
                    drawCircle(
                        ringLine.copy(alpha = 0.75f * fade),
                        radius = r,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            // 3) bright glow behind the button
            Box(
                Modifier
                    .size(170.dp)
                    .scale(breathe)
                    .background(
                        Brush.radialGradient(
                            listOf(c.primary.copy(alpha = if (c.isDark) 0.65f else 0.45f), Color.Transparent)
                        ),
                        CircleShape,
                    )
            )

            // 4) the mic button
            Box(
                modifier = Modifier
                    .size(118.dp)
                    .scale(breathe * pressScale)
                    .shadow(28.dp, CircleShape, ambientColor = c.primary, spotColor = c.primary)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(c.primaryLight, c.primary, c.primaryDark)))
                    .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable(interactionSource = interaction, indication = null, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Mic, "Tap to speak", tint = Color.White, modifier = Modifier.size(52.dp))
            }
        }
        Text("Tap to speak", color = c.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

// ---------- Quick actions ----------

@Composable
private fun QuickAction.tileColors(): Pair<Color, Color> {
    val c = VaniTheme.colors
    return when (this) {
        QuickAction.Torch, QuickAction.Camera -> c.torchBg to c.torch
        QuickAction.WiFi, QuickAction.Bluetooth -> c.wifiBg to c.wifi
        QuickAction.VolumeUp -> c.volUpBg to c.volUp
        QuickAction.VolumeDown, QuickAction.Mute -> c.volDownBg to c.volDown
    }
}

@Composable
private fun QuickActionsCard(
    actions: List<QuickAction>,
    onClick: (QuickAction) -> Unit,
    onEdit: () -> Unit,
) {
    val c = VaniTheme.colors
    VaniCard {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Quick Actions",
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEdit)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("See All", color = c.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Choose quick actions",
                        tint = c.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            if (actions.isEmpty()) {
                Text(
                    "No quick actions yet. Tap See All to add some.",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                )
            }

            actions.chunked(QUICK_ACTIONS_PER_ROW).forEachIndexed { rowIndex, rowItems ->
                if (rowIndex > 0) Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    rowItems.forEach { action ->
                        val (bg, tint) = action.tileColors()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onClick(action) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            IconTile(action.icon, bg, tint, size = 54.dp, cornerRadius = 16.dp, iconSize = 26.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(action.label, color = c.textSecondary, fontSize = 12.sp)
                        }
                    }
                    // keep the last row aligned with the rows above it
                    repeat(QUICK_ACTIONS_PER_ROW - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionEditor(
    selected: List<QuickAction>,
    onToggle: (QuickAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = VaniTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        title = {
            Text("Quick Actions", color = c.textPrimary, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Choose what appears on your home screen", color = c.textSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                QuickAction.entries.forEach { action ->
                    val (bg, tint) = action.tileColors()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(action) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(action.icon, bg, tint, size = 40.dp, cornerRadius = 12.dp, iconSize = 22.dp)
                        Spacer(Modifier.size(12.dp))
                        Text(action.label, color = c.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = action in selected,
                            onCheckedChange = { onToggle(action) },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.primary),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = c.primary) }
        },
    )
}

// ---------- Recent commands ----------

@Composable
private fun RecentCommandsCard(
    items: List<RecentEntry>,
    onClick: (RecentEntry) -> Unit,
) {
    val c = VaniTheme.colors

    // refresh "2 min ago" labels every 30 seconds
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    VaniCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Recent Commands", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

            if (items.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Your commands will show up here. Tap the mic to try one.",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                )
            }

            items.forEach { item ->
                Spacer(Modifier.height(10.dp))
                RecentCommandRow(item, now, onClick = { onClick(item) })
            }
        }
    }
}

/** Picks an icon for a command from the words in it. */
@Composable
private fun recentIcon(text: String): Triple<ImageVector, Color, Color> {
    val c = VaniTheme.colors
    val t = text.lowercase()
    return when {
        "youtube" in t -> Triple(Icons.Filled.PlayArrow, c.youtube, Color.White)
        "torch" in t || "flash" in t -> Triple(Icons.Filled.FlashlightOn, c.torchBg, c.torch)
        "wifi" in t || "wi-fi" in t -> Triple(Icons.Filled.Wifi, c.wifiBg, c.wifi)
        "bluetooth" in t -> Triple(Icons.Filled.Bluetooth, c.wifiBg, c.wifi)
        "call" in t || "whatsapp" in t -> Triple(Icons.Filled.Call, c.volUpBg, c.volUp)
        else -> Triple(Icons.Filled.Mic, c.torchBg, c.torch)
    }
}

private fun timeAgo(timestamp: Long, now: Long): String {
    val minutes = (now - timestamp) / 60_000
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault())
            .format(java.util.Date(timestamp))
    }
}

@Composable
private fun RecentCommandRow(item: RecentEntry, now: Long, onClick: () -> Unit) {
    val c = VaniTheme.colors
    val (icon, bg, tint) = recentIcon(item.text)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.primary.copy(alpha = if (c.isDark) 0.08f else 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, bg, tint, size = 36.dp, cornerRadius = 10.dp, iconSize = 20.dp)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.text, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(timeAgo(item.timestamp, now), color = c.textSecondary, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.textSecondary)
    }
}

// ---------- Previews ----------

private fun previewRecent(): List<RecentEntry> {
    val now = System.currentTimeMillis()
    return listOf(
        RecentEntry("Open YouTube", now),
        RecentEntry("Turn on torch", now - 2 * 60_000),
    )
}

@Preview(showBackground = true, widthDp = 393, heightDp = 780)
@Composable
private fun HomeScreenLightPreview() {
    VaniTheme(darkTheme = false) { HomeScreen(recentCommands = previewRecent()) }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 780)
@Composable
private fun HomeScreenDarkPreview() {
    VaniTheme(darkTheme = true) { HomeScreen(recentCommands = previewRecent()) }
}