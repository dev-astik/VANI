package com.example.vani.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vani.components.IconTile
import com.example.vani.components.VaniCard
import com.example.vani.components.VaniChipRow
import com.example.vani.components.VaniHeader
import com.example.vani.notifications.AppNotification
import com.example.vani.notifications.NotificationStore
import com.example.vani.notifications.NotificationType
import com.example.vani.theme.VaniTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// -----------------------------------------------------
// STATEFUL ENTRY POINT (use this in your navigation)
// -----------------------------------------------------

@Composable
fun NotificationScreen(
    onNotificationClick: (AppNotification) -> Unit = {}
) {
    NotificationContent(
        items = NotificationStore.items,
        onItemClick = {
            NotificationStore.markRead(it.id)
            onNotificationClick(it)
        },
        onMarkAllRead = { NotificationStore.markAllRead() },
        onClearAll = { NotificationStore.clearAll() }
    )
}

// -----------------------------------------------------
// STATELESS UI
// -----------------------------------------------------

private enum class DayGroup(val label: String) {
    Today("Today"),
    Yesterday("Yesterday"),
    Earlier("Earlier")
}

@Composable
fun NotificationContent(
    items: List<AppNotification>,
    onItemClick: (AppNotification) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit
) {
    val c = VaniTheme.colors

    var selected by remember { mutableStateOf<NotificationType?>(null) }

    val labels = remember {
        listOf("All") + NotificationType.entries.map { it.chipLabel }
    }
    val selectedIndex = selected?.let { it.ordinal + 1 } ?: 0

    val filtered = items.filter { selected == null || it.type == selected }
    val grouped = filtered.groupBy { dayGroup(it.timestamp) }
    val hasUnread = items.any { !it.read }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
            .statusBarsPadding()
    ) {

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {

            Spacer(Modifier.height(12.dp))

            VaniHeader {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = "Notifications",
                    tint = c.textSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Notifications",
                    color = c.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 2.dp)
                )

                TextButton(onClick = onMarkAllRead, enabled = hasUnread) {
                    Text(
                        "Mark all read",
                        color = if (hasUnread) c.primary else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(onClick = onClearAll, enabled = items.isNotEmpty()) {
                    Text(
                        "Clear all",
                        color = if (items.isNotEmpty()) c.primary else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            VaniChipRow(
                labels = labels,
                selectedIndex = selectedIndex,
                onSelect = { index ->
                    selected = if (index == 0) null else NotificationType.entries[index - 1]
                }
            )

            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)
        ) {

            if (filtered.isEmpty()) {
                item {
                    CaughtUpState(
                        title = if (items.isEmpty()) "You're all caught up" else "Nothing here",
                        subtitle = if (items.isEmpty()) "No new notifications" else "No notifications in this filter"
                    )
                }
            } else {
                DayGroup.entries.forEach { group ->
                    val groupItems = grouped[group].orEmpty()
                    if (groupItems.isNotEmpty()) {
                        item(key = group.name) {
                            Column {
                                Text(
                                    text = group.label,
                                    color = c.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 2.dp)
                                )
                                VaniCard {
                                    Column {
                                        groupItems.forEachIndexed { index, item ->
                                            if (index > 0) {
                                                HorizontalDivider(
                                                    color = c.divider,
                                                    modifier = Modifier.padding(horizontal = 12.dp)
                                                )
                                            }
                                            NotificationRow(item) { onItemClick(item) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------
// EMPTY STATE (bell inside a glowing orbit, like the design)
// -----------------------------------------------------

@Composable
private fun CaughtUpState(title: String, subtitle: String) {
    val c = VaniTheme.colors

    val float = rememberInfiniteTransition(label = "bellFloat")
    val offsetY by float.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bellOffset"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(width = 220.dp, height = 160.dp),
            contentAlignment = Alignment.Center
        ) {
            // soft glow
            Box(
                Modifier
                    .size(150.dp)
                    .background(
                        Brush.radialGradient(listOf(c.primary.copy(alpha = 0.30f), Color.Transparent)),
                        CircleShape
                    )
            )

            // tilted orbit ring + sparkles
            Canvas(Modifier.matchParentSize()) {
                rotate(-8f) {
                    drawOval(
                        color = c.primary.copy(alpha = 0.55f),
                        topLeft = Offset(size.width * 0.04f, size.height * 0.40f),
                        size = Size(size.width * 0.92f, size.height * 0.34f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                val star = c.primaryLight
                drawCircle(star, radius = 2.5.dp.toPx(), center = Offset(size.width * 0.12f, size.height * 0.22f))
                drawCircle(star, radius = 2.dp.toPx(), center = Offset(size.width * 0.86f, size.height * 0.12f))
                drawCircle(star, radius = 1.8.dp.toPx(), center = Offset(size.width * 0.80f, size.height * 0.88f))
                drawCircle(star, radius = 1.5.dp.toPx(), center = Offset(size.width * 0.30f, size.height * 0.92f))
            }

            Icon(
                Icons.Filled.Notifications,
                contentDescription = null,
                tint = c.primaryLight,
                modifier = Modifier
                    .size(84.dp)
                    .offset(y = offsetY.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = title,
            color = c.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = c.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

// -----------------------------------------------------
// ROW + ICON
// -----------------------------------------------------

@Composable
private fun NotificationRow(item: AppNotification, onClick: () -> Unit) {
    val c = VaniTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {

        NotificationIcon(item.type)

        Spacer(Modifier.size(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = if (item.read) FontWeight.Medium else FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(text = item.message, color = c.textSecondary, fontSize = 12.sp)
        }

        Spacer(Modifier.size(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(text = formatTime(item.timestamp), color = c.textSecondary, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            if (!item.read) {
                Box(Modifier.size(8.dp).background(c.primary, CircleShape))
            }
        }
    }
}

@Composable
private fun NotificationIcon(type: NotificationType) {
    val c = VaniTheme.colors
    val alert = Color(0xFFE5484D)

    when (type) {
        NotificationType.Reminder -> IconTile(
            Icons.Filled.NotificationsActive, c.torchBg, c.torch,
            size = 40.dp, cornerRadius = 12.dp, iconSize = 22.dp
        )
        NotificationType.Alarm -> IconTile(
            Icons.Filled.Alarm, c.wifiBg, c.wifi,
            size = 40.dp, cornerRadius = 12.dp, iconSize = 22.dp
        )
        NotificationType.Voice -> IconTile(
            Icons.Filled.Mic, c.volUpBg, c.volUp,
            size = 40.dp, cornerRadius = 12.dp, iconSize = 22.dp
        )
        NotificationType.Alert -> IconTile(
            Icons.Filled.Warning, alert.copy(alpha = 0.15f), alert,
            size = 40.dp, cornerRadius = 12.dp, iconSize = 22.dp
        )
    }
}

// -----------------------------------------------------
// TIME HELPERS
// -----------------------------------------------------

private const val DAY_MS = 24L * 60 * 60 * 1000

private fun dayGroup(timestamp: Long): DayGroup {
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    return when {
        timestamp >= startOfToday -> DayGroup.Today
        timestamp >= startOfToday - DAY_MS -> DayGroup.Yesterday
        else -> DayGroup.Earlier
    }
}

private fun formatTime(timestamp: Long): String = when (dayGroup(timestamp)) {
    DayGroup.Today -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
    DayGroup.Yesterday -> "Yesterday"
    DayGroup.Earlier -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestamp))
}

// -----------------------------------------------------
// PREVIEWS
// -----------------------------------------------------

private fun previewItems(): List<AppNotification> {
    val now = System.currentTimeMillis()
    return listOf(
        AppNotification(1, "Reminder", "Drink water", now - 60_000, NotificationType.Reminder),
        AppNotification(2, "Alarm set", "6:30 AM", now - 3_600_000, NotificationType.Alarm),
        AppNotification(3, "Command completed", "Open YouTube", now - 7_200_000, NotificationType.Voice, read = true),
        AppNotification(4, "Couldn't hear you clearly", "Please try again", now - DAY_MS, NotificationType.Alert, read = true)
    )
}

@Preview(showBackground = true, widthDp = 393, heightDp = 780)
@Composable
private fun NotificationDarkPreview() {
    VaniTheme(darkTheme = true) {
        NotificationContent(previewItems(), {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 780)
@Composable
private fun NotificationLightPreview() {
    VaniTheme(darkTheme = false) {
        NotificationContent(previewItems(), {}, {}, {})
    }
}