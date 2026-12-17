package com.arshilgenius.aiequilizer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecapActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RecapStore.ensureLoaded(applicationContext)
        val theme = ThemeMode.fromValue(PreferenceManager.getInstance(this).getAppSettings().theme)
        val effective = if (theme == ThemeMode.FOLLOW_SYSTEM) ThemeMode.DARK else theme
        setContent {
            val scheme = if (effective.isDark) {
                darkColorScheme(
                    primary = Color(effective.primaryArgb),
                    background = Color(effective.backgroundArgb),
                    surface = Color(effective.surfaceArgb)
                )
            } else {
                lightColorScheme(
                    primary = Color(effective.primaryArgb),
                    background = Color(effective.backgroundArgb),
                    surface = Color(effective.surfaceArgb)
                )
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RecapScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecapScreen() {
    val context = LocalContext.current
    val events = RecapStore.events
    var selectedTab by remember { mutableIntStateOf(0) }
    var period by remember { mutableStateOf(RecapPeriod.WEEK) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var trackingPromptDismissed by remember { mutableStateOf(false) }
    val accessEnabled = remember {
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?.contains(context.packageName) == true
    }
    val tabs = listOf("Stats", "Songs", "Liked", "History")
    val now = System.currentTimeMillis()
    val cutoff = when (period) {
        RecapPeriod.WEEK -> now - 7L * 24 * 60 * 60 * 1000
        RecapPeriod.MONTH -> now - 30L * 24 * 60 * 60 * 1000
        RecapPeriod.YEAR -> now - 365L * 24 * 60 * 60 * 1000
        RecapPeriod.ALL_TIME -> 0L
    }
    val filtered = events.filter { it.timestamp >= cutoff }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your Recap") },
                actions = {
                    TextButton(onClick = { showPrivacyDialog = true }) { Text("?") }
                    if (events.isNotEmpty()) {
                        TextButton(onClick = { showClearDialog = true }) { Text("Clear History", fontSize = 12.sp) }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!accessEnabled && !trackingPromptDismissed) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Enable Music Tracking", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Recap needs Notification Access to read song titles from your music apps. Without it, Top Songs, Liked, and History stay empty.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            }) { Text("Open Settings") }
                            TextButton(onClick = { trackingPromptDismissed = true }) { Text("Not now") }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    RecapPeriod.WEEK to "Week",
                    RecapPeriod.MONTH to "Month",
                    RecapPeriod.YEAR to "Year",
                    RecapPeriod.ALL_TIME to "All Time"
                ).forEach { (p, label) ->
                    if (period == p) {
                        Button(onClick = { period = p }, modifier = Modifier.weight(1f)) { Text(label, fontSize = 11.sp) }
                    } else {
                        OutlinedButton(onClick = { period = p }, modifier = Modifier.weight(1f)) { Text(label, fontSize = 11.sp) }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontSize = 12.sp) }
                    )
                }
            }

            when (selectedTab) {
                0 -> RecapStats(filtered, period)
                1 -> RecapSongs(filtered)
                2 -> RecapLiked(filtered)
                else -> RecapHistory(filtered)
            }

            OutlinedButton(onClick = {
                val total = filtered.sumOf { it.durationMs }
                val top = filtered.groupBy { it.songTitle to it.artist }
                    .mapValues { it.value.size }
                    .entries.sortedByDescending { it.value }
                    .take(5)
                    .joinToString("\n") { "${it.key.first} — ${it.key.second} (${it.value}x)" }
                val shareText = "My Recap\nTime Listened: ${formatDuration(total)}\nTop Songs:\n${top.ifBlank { "No songs recorded yet" }}\n\nCheck out my music recap! Get AI Equalizer: https://play.google.com/store/apps/details?id=com.arshilgenius.aiequilizer"
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "My Recap")
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                runCatching { context.startActivity(Intent.createChooser(send, "Share Recap")) }
            }, modifier = Modifier.fillMaxWidth()) { Text("Share Recap") }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear History") },
            text = { Text("Clear all listening history? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    RecapStore.clear()
                    showClearDialog = false
                }) { Text("Clear History") }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Your data stays private") },
            text = {
                Text("All data stays on this device. Never uploaded, never shared.\n\nRecap captures every song, video, and podcast playing on your phone. It works even when the equalizer is off or AI Equalizer is closed. Runs silently in the background once you grant Notification Access.\n\nStored only inside the app. Uninstalling deletes it permanently.")
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Got it") } }
        )
    }
}

@Composable
private fun RecapStats(events: List<RecapEvent>, period: RecapPeriod) {
    val totalMs = events.sumOf { it.durationMs }
    val songCount = events.map { it.songTitle to it.artist }.distinct().size
    val topApps = events.groupBy { it.packageName.ifBlank { "Unknown" } }
        .mapValues { it.value.size }
        .entries.sortedByDescending { it.value }
        .take(5)
    val topSongs = events.groupBy { it.songTitle to it.artist }
        .mapValues { it.value.sumOf { e -> e.durationMs } }
        .entries.sortedByDescending { it.value }
        .take(5)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Time Listened", style = MaterialTheme.typography.bodySmall)
                Text(formatDuration(totalMs), style = MaterialTheme.typography.headlineSmall)
                Text("$songCount songs • ${events.size} plays", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (events.isEmpty()) {
            Text("No data yet", style = MaterialTheme.typography.titleMedium)
            Text("Your recently played songs will appear here as you listen", style = MaterialTheme.typography.bodySmall)
        } else {
            Text("Top Apps", style = MaterialTheme.typography.titleMedium)
            if (topApps.isEmpty()) {
                Text("No data yet")
            } else {
                topApps.forEach { entry ->
                    Text("${entry.key}: ${entry.value} plays")
                }
            }
            Text("Top Songs This Week", style = MaterialTheme.typography.titleMedium)
            if (topSongs.isEmpty()) {
                Text("No songs recorded yet")
            } else {
                topSongs.forEach { entry ->
                    Text("${entry.key.first} — ${entry.key.second} • ${formatDuration(entry.value)}")
                }
            }
        }
    }
}

@Composable
private fun RecapSongs(events: List<RecapEvent>) {
    val grouped = events.groupBy { it.songTitle to it.artist }
        .map { (key, list) ->
            Triple(key, list.size, list.sumOf { it.durationMs })
        }
        .sortedByDescending { it.second }
    if (grouped.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("No songs recorded yet", style = MaterialTheme.typography.titleMedium)
            Text("Play some music and your top songs will appear here", style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        grouped.forEach { (key, plays, duration) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(key.first, style = MaterialTheme.typography.titleMedium)
                        Text(key.second, style = MaterialTheme.typography.bodySmall)
                        Text("$plays plays • ${formatDuration(duration)}", style = MaterialTheme.typography.bodySmall)
                    }
                    val representative = events.firstOrNull { it.songTitle == key.first && it.artist == key.second }
                    if (representative != null) {
                        TextButton(onClick = { RecapStore.toggleLiked(representative) }) {
                            Text(if (representative.isLiked) "♥" else "♡")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapLiked(events: List<RecapEvent>) {
    val liked = events.filter { it.isLiked }
        .distinctBy { it.songTitle to it.artist }
    if (liked.isEmpty()) {
        Text("No liked songs yet", style = MaterialTheme.typography.titleMedium)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        liked.forEach { event ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(event.songTitle, style = MaterialTheme.typography.titleMedium)
                        Text(event.artist, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { RecapStore.toggleLiked(event) }) { Text("♥") }
                }
            }
        }
    }
}

@Composable
private fun RecapHistory(events: List<RecapEvent>) {
    if (events.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("No listening history yet", style = MaterialTheme.typography.titleMedium)
            Text("Your recently played songs will appear here as you listen", style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    val formatter = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        events.sortedByDescending { it.timestamp }.forEach { event ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(event.songTitle, style = MaterialTheme.typography.titleMedium)
                    Text(event.artist, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${formatter.format(Date(event.timestamp))} • ${event.packageName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
