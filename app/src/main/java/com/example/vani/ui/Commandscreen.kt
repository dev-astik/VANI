package com.example.vani.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vani.components.IconTile
import com.example.vani.components.VaniCard
import com.example.vani.components.VaniHeader
import com.example.vani.theme.VaniTheme

// -----------------------------------------------------
// MODELS
// -----------------------------------------------------

enum class CommandCategory(
    val chipLabel: String,
    val sectionTitle: String
) {
    Device("Device", "Device Commands"),
    Navigation("Navigation", "Navigation Commands"),
    Apps("Apps", "Application Commands"),
    WhatsApp("WhatsApp", "WhatsApp Commands"),
    Media("Media", "Music & Media Commands"),
    Contacts("Calls", "Contacts & Calls"),
    Reminders("Alarms", "Alarms & Reminders"),
    Search("Search", "Search Commands"),
    Calculator("Calculator", "Calculator Commands")
}

enum class CommandStyle {
    Purple, Blue, Green
}

data class VoiceCommand(
    val title: String,
    /** English example. */
    val example: String,
    /** Hinglish example. */
    val hindiExample: String = "",
    val icon: ImageVector,
    val category: CommandCategory,
    val style: CommandStyle
)

data class CommandGroup(
    val title: String,
    val icon: ImageVector,
    val category: CommandCategory,
    val style: CommandStyle,
    val commands: List<VoiceCommand>
)

// -----------------------------------------------------
// COMMAND GROUPS
// Only commands that CommandProcessor really understands.
// Each entry: title, English example, Hinglish example.
// -----------------------------------------------------

private fun group(
    title: String,
    icon: ImageVector,
    category: CommandCategory,
    style: CommandStyle,
    vararg commands: Triple<String, String, String>
): CommandGroup {
    return CommandGroup(
        title = title,
        icon = icon,
        category = category,
        style = style,
        commands = commands.map { (commandTitle, english, hinglish) ->
            VoiceCommand(
                title = commandTitle,
                example = english,
                hindiExample = hinglish,
                icon = icon,
                category = category,
                style = style
            )
        }
    )
}

private val allCommandGroups = listOf(

    // ---------------- DEVICE ----------------
    group(
        "Flashlight", Icons.Filled.FlashlightOn,
        CommandCategory.Device, CommandStyle.Purple,
        Triple("Turn On", "Turn on the flashlight", "Torch chalu karo"),
        Triple("Turn Off", "Turn off the flashlight", "Torch band karo"),
        Triple("Toggle", "Torch", "Flashlight")
    ),
    group(
        "Wi-Fi", Icons.Filled.Wifi,
        CommandCategory.Device, CommandStyle.Blue,
        Triple("Turn On", "Turn on Wi-Fi", "Wi-Fi chalu karo"),
        Triple("Turn Off", "Turn off Wi-Fi", "Wi-Fi band karo")
    ),
    group(
        "Bluetooth", Icons.Filled.Bluetooth,
        CommandCategory.Device, CommandStyle.Blue,
        Triple("Turn On", "Turn on Bluetooth", "Bluetooth chalu karo"),
        Triple("Turn Off", "Turn off Bluetooth", "Bluetooth band karo")
    ),
    group(
        "Airplane Mode", Icons.Filled.AirplanemodeActive,
        CommandCategory.Device, CommandStyle.Purple,
        Triple("Turn On", "Turn on airplane mode", "Flight mode chalu karo"),
        Triple("Turn Off", "Turn off airplane mode", "Airplane mode band karo")
    ),
    group(
        "Battery Saver", Icons.Filled.BatterySaver,
        CommandCategory.Device, CommandStyle.Green,
        Triple("Turn On", "Turn on battery saver", "Battery saver chalu karo"),
        Triple("Turn Off", "Turn off battery saver", "Battery saver band karo")
    ),
    group(
        "Battery Status", Icons.Filled.BatteryFull,
        CommandCategory.Device, CommandStyle.Green,
        Triple("Check Battery", "Check battery", "Battery kitni hai")
    ),
    group(
        "Brightness", Icons.Filled.BrightnessMedium,
        CommandCategory.Device, CommandStyle.Purple,
        Triple("Increase", "Increase brightness", "Brightness badhao"),
        Triple("Decrease", "Decrease brightness", "Brightness kam karo"),
        Triple("Set Level", "Set brightness to 50 percent", "Brightness 50 percent karo")
    ),
    group(
        "Volume", Icons.AutoMirrored.Filled.VolumeUp,
        CommandCategory.Device, CommandStyle.Green,
        Triple("Increase", "Volume up", "Volume badhao"),
        Triple("Decrease", "Volume down", "Awaaz kam karo"),
        Triple("Set Level", "Set volume to 60 percent", "Volume 60 par rakho"),
        Triple("Mute", "Mute", "Mute karo"),
        Triple("Unmute", "Unmute", "Awaaz wapas lao")
    ),
    group(
        "Silent Mode & DND", Icons.Filled.DoNotDisturbOn,
        CommandCategory.Device, CommandStyle.Blue,
        Triple("Silent On", "Turn on silent mode", "Phone silent karo"),
        Triple("Normal Mode", "Normal mode", "Phone normal karo"),
        Triple("DND On", "Turn on DND", "DND chalu karo"),
        Triple("DND Off", "Turn off DND", "DND band karo")
    ),
    group(
        "Screen Rotation", Icons.Filled.ScreenRotation,
        CommandCategory.Device, CommandStyle.Blue,
        Triple("Turn On", "Turn on auto rotate", "Auto rotate chalu karo"),
        Triple("Turn Off", "Turn off auto rotate", "Auto rotate band karo")
    ),
    group(
        "Vibration", Icons.Filled.Vibration,
        CommandCategory.Device, CommandStyle.Purple,
        Triple("Vibrate Mode", "Vibrate", "Phone vibrate karo"),
        Triple("Turn Off", "Turn off vibration", "Vibration band karo")
    ),
    group(
        "Lock & Screenshot", Icons.Filled.Lock,
        CommandCategory.Device, CommandStyle.Green,
        Triple("Lock Phone", "Lock phone", "Phone lock karo"),
        Triple("Screenshot", "Take a screenshot", "Screenshot lo")
    ),

    // ---------------- NAVIGATION ----------------
    group(
        "Phone Navigation", Icons.Filled.Home,
        CommandCategory.Navigation, CommandStyle.Blue,
        Triple("Go Home", "Go home", "Home par jao"),
        Triple("Go Back", "Go back", "Back jao"),
        Triple("Recent Apps", "Open recent apps", "Recent apps kholo"),
        Triple("Quick Settings", "Open quick settings", "Quick settings kholo"),
        Triple("Notifications", "Show notifications", "Notifications dikhao")
    ),
    group(
        "Scroll", Icons.Filled.SwapVert,
        CommandCategory.Navigation, CommandStyle.Blue,
        Triple("Scroll Up", "Scroll up", "Upar scroll karo"),
        Triple("Scroll Down", "Scroll down", "Neeche scroll karo")
    ),

    // ---------------- APPS ----------------
    group(
        "Open Apps", Icons.AutoMirrored.Filled.OpenInNew,
        CommandCategory.Apps, CommandStyle.Purple,
        Triple("Open Any App", "Open Instagram", "Instagram kholo"),
        Triple("YouTube", "Open YouTube", "YouTube kholo"),
        Triple("Chrome", "Open Chrome", "Chrome chalu karo"),
        Triple("Maps", "Open Google Maps", "Maps open karo"),
        Triple("Play Store", "Open Play Store", "Play Store kholo"),
        Triple("Settings", "Open settings", "Settings kholo")
    ),
    group(
        "Camera & Gallery", Icons.Filled.CameraAlt,
        CommandCategory.Apps, CommandStyle.Green,
        Triple("Camera", "Open camera", "Camera kholo"),
        Triple("Gallery", "Open gallery", "Gallery kholo")
    ),
    group(
        "Phone & Calculator", Icons.Filled.Calculate,
        CommandCategory.Apps, CommandStyle.Blue,
        Triple("Phone / Dialer", "Open dialer", "Dialer kholo"),
        Triple("Calculator", "Open calculator", "Calculator chalu karo")
    ),

    // ---------------- WHATSAPP ----------------
    group(
        "WhatsApp", Icons.Filled.Message,
        CommandCategory.WhatsApp, CommandStyle.Green,
        Triple("Open WhatsApp", "Open WhatsApp", "WhatsApp kholo"),
        Triple("Send Message", "Send hi to Rahul on WhatsApp", "Rahul ko WhatsApp par hi bhejo"),
        Triple(
            "Send With Text",
            "Send a message to Rahul saying I am late on WhatsApp",
            "Rahul ko bolo main late hoon WhatsApp par"
        ),
        Triple("Say Something", "Send how are you to Karan on WhatsApp", "Karan ko WhatsApp par hi kaise ho bolo"),
        Triple("Open Chat", "Open chat with Rahul on WhatsApp", "Rahul ka WhatsApp chat kholo"),
        Triple("Search Contact", "Search for Rahul on WhatsApp", "WhatsApp par Rahul ko search karo"),
        Triple("WhatsApp Call", "Call Rahul on WhatsApp", "Rahul ko WhatsApp call karo"),
        Triple("Call Another Way", "Call Rahul on WhatsApp", "WhatsApp par Rahul ko call lagao")
    ),

    // ---------------- MEDIA ----------------
    group(
        "Music & Video Controls", Icons.Filled.MusicNote,
        CommandCategory.Media, CommandStyle.Blue,
        Triple("Play / Resume", "Play music", "Music chalao"),
        Triple("Pause", "Pause music", "Music pause karo"),
        Triple("Stop", "Stop the music", "Gaana band karo")
    ),
    group(
        "Next & Previous", Icons.Filled.SkipNext,
        CommandCategory.Media, CommandStyle.Blue,
        Triple("Next", "Play next song", "Agla gaana chalao"),
        Triple("Previous", "Play previous song", "Pichhla gaana chalao"),
        Triple("Skip", "Skip", "Skip karo")
    ),
    group(
        "Spotify", Icons.Filled.MusicNote,
        CommandCategory.Media, CommandStyle.Green,
        Triple("Play a Song", "Play Believer on Spotify", "Spotify par Believer chalao"),
        Triple("Play My Song", "Play Perfect on Spotify", "Spotify par Perfect song play karo"),
        Triple("Play a Hindi Song", "Play Jeene Laga Hoon on Spotify", "Spotify par Jeene Laga Hoon ganna play karo"),
        Triple("Play Music", "Play music on Spotify", "Spotify par gaana chalao"),
        Triple("Search", "Search Arijit Singh on Spotify", "Spotify par Arijit Singh search karo")
    ),
    group(
        "YouTube", Icons.Filled.PlayArrow,
        CommandCategory.Media, CommandStyle.Purple,
        Triple("Play a Song", "Play Man Mera on YouTube", "YouTube par Man Mera song chalao"),
        Triple("Search Video", "Search Kotlin tutorials on YouTube", "YouTube par Kotlin tutorials search karo"),
        Triple("Play 1st Video", "Play the first video", "Pehla video chalao"),
        Triple("Play 2nd Video", "Play the second video", "Dusra video kholo"),
        Triple("Play 3rd Video", "Play the third video", "Teesra video play karo")
    ),

    // ---------------- CONTACTS & CALLS ----------------
    group(
        "Phone Calls", Icons.Filled.Call,
        CommandCategory.Contacts, CommandStyle.Green,
        Triple("Call Contact", "Call Rahul", "Rahul ko call karo"),
        Triple("Call a Number", "Call 9876543210", "9876543210 par call karo"),
        Triple("Call Another Way", "Give Rahul a call", "Rahul ko phone lagao"),
        Triple("Talk to Someone", "I want to call Papa", "Papa se baat karni hai")
    ),
    group(
        "Contacts", Icons.Filled.Contacts,
        CommandCategory.Contacts, CommandStyle.Blue,
        Triple("Open Contacts", "Open contacts", "Contacts kholo"),
        Triple("Find Contact", "Find Rahul in contacts", "Contacts mein Rahul search karo"),
        Triple("Show Contact", "Show Rahul in contacts", "Rahul ka contact dikhao")
    ),

    // ---------------- ALARMS & REMINDERS ----------------
    group(
        "Alarm", Icons.Filled.Alarm,
        CommandCategory.Reminders, CommandStyle.Purple,
        Triple("Set Alarm", "Set alarm for 7 pm", "Subah 6 baje alarm lagao"),
        Triple("Show Alarms", "Show alarms", "Alarm dikhao")
    ),
    group(
        "Timer", Icons.Filled.Timer,
        CommandCategory.Reminders, CommandStyle.Blue,
        Triple("Start Timer", "Set a timer for 5 minutes", "5 minute ka timer lagao")
    ),
    group(
        "Reminders", Icons.Filled.Notifications,
        CommandCategory.Reminders, CommandStyle.Green,
        Triple("At a Time", "Remind me to call mom at 6 pm", "Shaam 7 baje study ka reminder lagao"),
        Triple("After a While", "Remind me in 10 minutes to drink water", "10 minute baad paani peene ka reminder lagao"),
        Triple("Delete All", "Cancel all reminders", "Reminder cancel karo")
    ),

    // ---------------- SEARCH ----------------
    group(
        "Web Search", Icons.Filled.Search,
        CommandCategory.Search, CommandStyle.Blue,
        Triple("Google Search", "Search for pizza near me", "Pizza near me search karo"),
        Triple("Search on Google", "Search cricket score on Google", "Google par cricket score search karo"),
        Triple("Search in Chrome", "Search news on Chrome", "Chrome par news search karo")
    ),
    group(
        "Maps Search", Icons.Filled.Search,
        CommandCategory.Search, CommandStyle.Green,
        Triple("Search on Maps", "Search cafes on Maps", "Maps par cafes search karo")
    ),

    // ---------------- CALCULATOR ----------------
    group(
        "Calculator", Icons.Filled.Calculate,
        CommandCategory.Calculator, CommandStyle.Green,
        Triple("Add", "Calculate 25 plus 30", "25 aur 30 add karo"),
        Triple("Subtract", "Subtract 10 from 50", "50 mein se 10 ghatao"),
        Triple("Multiply", "Multiply 12 by 8", "12 ko 8 se guna karo"),
        Triple("Divide", "Divide 100 by 5", "100 ko 5 se bhaag karo"),
        Triple("Percent", "20 percent of 500", "500 ka 20 percent")
    )
)

// -----------------------------------------------------
// SCREEN
// -----------------------------------------------------

@Composable
fun CommandsScreen(
    onCommandClick: (VoiceCommand) -> Unit = {}
) {
    val c = VaniTheme.colors

    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<CommandCategory?>(null) }

    val searchFocus = remember { FocusRequester() }

    val filteredGroups = remember(query, selected) {
        allCommandGroups.mapNotNull { commandGroup ->

            if (selected != null && commandGroup.category != selected) {
                return@mapNotNull null
            }

            val matchingCommands = commandGroup.commands.filter { command ->
                query.isBlank() ||
                        commandGroup.title.contains(query, true) ||
                        command.title.contains(query, true) ||
                        command.example.contains(query, true) ||
                        command.hindiExample.contains(query, true)
            }

            if (matchingCommands.isEmpty()) null
            else commandGroup.copy(commands = matchingCommands)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
            .statusBarsPadding()
    ) {

        Column(Modifier.padding(horizontal = 20.dp)) {

            Spacer(Modifier.height(12.dp))

            VaniHeader(subtitle = "Your Smart Voice Assistant")

            Spacer(Modifier.height(16.dp))

            SearchField(
                query = query,
                onQueryChange = { query = it },
                focusRequester = searchFocus
            )

            Spacer(Modifier.height(12.dp))

            FilterChips(
                selected = selected,
                onSelect = { selected = it }
            )

            Spacer(Modifier.height(4.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp)
        ) {

            CommandCategory.entries.forEach { category ->

                val groups = filteredGroups.filter { it.category == category }

                if (groups.isNotEmpty()) {

                    item(key = "${category.name}_title") {
                        Text(
                            text = category.sectionTitle,
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp, start = 2.dp)
                        )
                    }

                    groups.forEach { commandGroup ->

                        item(key = "${category.name}_${commandGroup.title}") {
                            CommandGroupCard(
                                commandGroup = commandGroup,
                                onCommandClick = onCommandClick
                            )

                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }

            if (filteredGroups.isEmpty()) {
                item {
                    Text(
                        text = "No commands found",
                        color = c.textSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp)
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------
// GROUP CARD: tap it and the command list opens inside the same card
// -----------------------------------------------------

@Composable
private fun CommandGroupCard(
    commandGroup: CommandGroup,
    onCommandClick: (VoiceCommand) -> Unit
) {
    val c = VaniTheme.colors

    val (bg, tint) = when (commandGroup.style) {
        CommandStyle.Purple -> c.torchBg to c.torch
        CommandStyle.Blue -> c.wifiBg to c.wifi
        CommandStyle.Green -> c.volUpBg to c.volUp
    }

    var expanded by rememberSaveable(commandGroup.title) { mutableStateOf(false) }

    VaniCard {
        Column(
            Modifier
                .fillMaxWidth()
                .animateContentSize()
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconTile(
                    commandGroup.icon,
                    bg,
                    tint,
                    size = 48.dp,
                    cornerRadius = 14.dp,
                    iconSize = 26.dp
                )

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        commandGroup.title,
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${commandGroup.commands.size} commands",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }

                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (expanded) "Hide commands" else "Show commands",
                    tint = c.textSecondary,
                    modifier = Modifier.rotate(if (expanded) 90f else 0f)
                )
            }

            if (expanded) {
                commandGroup.commands.forEach { command ->
                    HorizontalDivider(color = c.cardBorder)

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onCommandClick(command) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            command.title,
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        BulletLine(command.example)
                        if (command.hindiExample.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            BulletLine(command.hindiExample)
                        }
                    }
                }
            }
        }
    }
}

/** A small purple dot followed by an example phrase, like the design. */
@Composable
private fun BulletLine(text: String) {
    val c = VaniTheme.colors

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(c.primary)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = c.textSecondary, fontSize = 12.sp)
    }
}

// -----------------------------------------------------
// SEARCH FIELD
// -----------------------------------------------------

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester
) {
    val c = VaniTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(c.card, shape)
            .border(1.dp, c.cardBorder, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = c.textSecondary,
            modifier = Modifier.size(20.dp)
        )

        Spacer(Modifier.size(10.dp))

        Box(
            Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {

            if (query.isEmpty()) {
                Text(
                    "Search commands (English or Hinglish)...",
                    color = c.textSecondary,
                    fontSize = 14.sp
                )
            }

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = c.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(c.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }

        if (query.isNotEmpty()) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Clear",
                tint = c.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}

// -----------------------------------------------------
// FILTER CHIPS
// -----------------------------------------------------

@Composable
private fun FilterChips(
    selected: CommandCategory?,
    onSelect: (CommandCategory?) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        FilterChip(label = "All", isSelected = selected == null) {
            onSelect(null)
        }

        CommandCategory.entries.forEach { category ->
            FilterChip(label = category.chipLabel, isSelected = selected == category) {
                onSelect(category)
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val c = VaniTheme.colors
    val shape = RoundedCornerShape(50)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (isSelected) c.primary else c.card)
            .then(
                if (isSelected) Modifier
                else Modifier.border(BorderStroke(1.dp, c.cardBorder), shape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (isSelected) Color.White else c.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
        )
    }
}

// -----------------------------------------------------
// PREVIEWS
// -----------------------------------------------------

@Preview(showBackground = true, widthDp = 393, heightDp = 780)
@Composable
private fun CommandsLightPreview() {
    VaniTheme(darkTheme = false) {
        CommandsScreen()
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 780)
@Composable
private fun CommandsDarkPreview() {
    VaniTheme(darkTheme = true) {
        CommandsScreen()
    }
}