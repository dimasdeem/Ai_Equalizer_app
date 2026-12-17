package com.arshilgenius.aiequilizer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
        RecapStore.ensureLoaded(applicationContext)
        setContent {
            AiEqualizerTheme(themeMode = viewModel.themeMode) {
                MainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AudioProcessingManager.refreshPlayerDetection()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveToPrefs()
    }

    override fun onDestroy() {
        viewModel.saveToPrefs()
        super.onDestroy()
    }
}

object PresetLibrary {
    private val presetPoints: Map<String, List<Pair<Float, Float>>> = mapOf(
        "Flat" to listOf(0f to 0f, 1f to 0f),
        "Bass Boost" to listOf(0f to 6f, 0.25f to 4f, 0.55f to 1f, 1f to 0f),
        "Deep Bass" to listOf(0f to 9f, 0.18f to 6f, 0.4f to 2f, 0.7f to 0f, 1f to 0f),
        "Vocal Boost" to listOf(0f to -1f, 0.3f to 1f, 0.5f to 4f, 0.7f to 2f, 1f to 0f),
        "Vocal Enhancer" to listOf(0f to -2f, 0.25f to 0f, 0.5f to 5f, 0.75f to 2f, 1f to -1f),
        "Treble Boost" to listOf(0f to 0f, 0.5f to 1f, 0.8f to 4f, 1f to 6f),
        "V-Shape" to listOf(0f to 5f, 0.3f to 1f, 0.5f to -2f, 0.7f to 1f, 1f to 5f),
        "Loudness" to listOf(0f to 4f, 0.5f to 0f, 0.8f to 3f, 1f to 5f),
        "Rock" to listOf(0f to 4f, 0.2f to 2f, 0.4f to -1f, 0.55f to 1f, 0.75f to 3f, 1f to 4f),
        "Pop" to listOf(0f to -1f, 0.2f to 2f, 0.4f to 3f, 0.6f to 1f, 0.8f to 0f, 1f to 2f),
        "Classical" to listOf(0f to 3f, 0.25f to 1f, 0.5f to 0f, 0.7f to 1f, 0.9f to 3f, 1f to 4f),
        "Jazz" to listOf(0f to 2f, 0.25f to 1f, 0.45f to 0f, 0.6f to 2f, 0.8f to 2f, 1f to 3f),
        "Hip Hop" to listOf(0f to 7f, 0.2f to 5f, 0.35f to 1f, 0.5f to -2f, 0.7f to 0f, 1f to 2f),
        "Dance" to listOf(0f to 5f, 0.2f to 3f, 0.45f to 0f, 0.7f to 2f, 1f to 4f),
        "EDM" to listOf(0f to 6f, 0.2f to 4f, 0.4f to 0f, 0.65f to 2f, 0.85f to 4f, 1f to 5f),
        "Heavy Metal" to listOf(0f to 4f, 0.25f to 2f, 0.5f to -2f, 0.7f to 2f, 0.9f to 4f, 1f to 5f),
        "Folk" to listOf(0f to 2f, 0.3f to 1f, 0.55f to 2f, 0.8f to 1f, 1f to 2f),
        "Acoustic" to listOf(0f to 3f, 0.3f to 1f, 0.5f to 2f, 0.75f to 1f, 1f to 3f),
        "R&B" to listOf(0f to 4f, 0.2f to 3f, 0.45f to 1f, 0.7f to 2f, 0.9f to 2f, 1f to 3f),
        "Deep House" to listOf(0f to 5f, 0.2f to 4f, 0.45f to 1f, 0.7f to 2f, 1f to 3f),
        "Dream" to listOf(0f to 3f, 0.3f to 2f, 0.6f to 3f, 0.85f to 2f, 1f to 4f),
        "Club" to listOf(0f to 4f, 0.25f to 2f, 0.5f to 0f, 0.75f to 2f, 1f to 4f)
    )

    val allNames: List<String> = presetPoints.keys.toList()

    fun namesFor(bands: Int): List<String> {
        val base = allNames.filter { it != "Club" }.toMutableList()
        if (bands == 7 || bands == 10) base.add("Club")
        return base
    }

    fun curveFor(name: String, bands: Int, gainRange: Float): MutableList<Float> {
        val pts = presetPoints[name] ?: presetPoints["Flat"]!!
        val limit = if (gainRange > 0f) gainRange else 15f
        return MutableList(bands) { i ->
            val x = if (bands > 1) i.toFloat() / (bands - 1).toFloat() else 0f
            val value = interpolate(pts, x)
            value.coerceIn(-limit, limit)
        }
    }

    private fun interpolate(points: List<Pair<Float, Float>>, x: Float): Float {
        if (points.isEmpty()) return 0f
        if (x <= points.first().first) return points.first().second
        if (x >= points.last().first) return points.last().second
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (x >= a.first && x <= b.first) {
                val span = (b.first - a.first).takeIf { it > 0f } ?: 1f
                val t = (x - a.first) / span
                return a.second + (b.second - a.second) * t
            }
        }
        return points.last().second
    }
}

@Composable
fun AiEqualizerTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val effective = if (themeMode == ThemeMode.FOLLOW_SYSTEM) {
        if (isSystemInDarkTheme()) ThemeMode.DARK else ThemeMode.LIGHT
    } else themeMode
    val background = Color(effective.backgroundArgb)
    val surface = Color(effective.surfaceArgb)
    val primary = Color(effective.primaryArgb)
    val scheme = if (effective.isDark) {
        darkColorScheme(primary = primary, background = background, surface = surface)
    } else {
        lightColorScheme(primary = primary, background = background, surface = surface)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Equalizer", "Effects", "Profiles", "Settings")
    val anyEnabled = AudioProcessingManager.anyEffectEnabled()
    val playerDetected = AudioProcessingManager.connectedPackage.isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Equalizer") },
                actions = {
                    if (viewModel.showBackgroundPill) {
                        Text(
                            if (anyEnabled) "BG ON" else "BG OFF",
                            color = if (anyEnabled) Color(0xFF43A047) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    if (viewModel.showPlayerPill) {
                        Text(
                            if (playerDetected) "PLAYER" else "NO PLAYER",
                            color = if (playerDetected) Color(0xFF43A047) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    Switch(
                        checked = viewModel.masterEnabled,
                        onCheckedChange = { viewModel.setMaster(it) }
                    )
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontSize = 13.sp) }
                    )
                }
            }
            when (selectedTab) {
                0 -> EqualizerTab(viewModel)
                1 -> EffectsTab(viewModel)
                2 -> ProfilesTab(viewModel)
                else -> SettingsTab(viewModel)
            }
        }
    }
}

@Composable
private fun EqualizerTab(viewModel: MainViewModel) {
    val scroll = rememberScrollState()
    var bandMenuOpen by remember { mutableStateOf(false) }
    var rangeMenuOpen by remember { mutableStateOf(false) }
    var fineTuneIndex by remember { mutableStateOf<Int?>(null) }
    var showBandHelp by remember { mutableStateOf(false) }
    var showManualEq by remember { mutableStateOf(false) }
    var pendingBandCount by remember { mutableStateOf<Int?>(null) }
    val defaultFreqs = remember(viewModel.bandCount) { AudioProcessingManager.getFrequencyBands(viewModel.bandCount) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Equalizer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { showBandHelp = true }) { Text("?") }
            Switch(checked = viewModel.eqEnabled, onCheckedChange = { viewModel.updateEqEnabled(it) })
        }

        if (!viewModel.hideBandSelector) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(onClick = { bandMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (viewModel.bandCount == 12) "12 Bands (Default)" else "${viewModel.bandCount} Bands")
                    }
                    DropdownMenu(expanded = bandMenuOpen, onDismissRequest = { bandMenuOpen = false }) {
                        AudioProcessingManager.SUPPORTED_BAND_COUNTS.forEach { count ->
                            DropdownMenuItem(
                                text = { Text(if (count == 12) "$count Bands (Default)" else "$count Bands") },
                                onClick = {
                                    bandMenuOpen = false
                                    val customized = viewModel.parametricBands.indices.any { i ->
                                        kotlin.math.abs(viewModel.parametricBands[i].freqHz - defaultFreqs.getOrElse(i) { 1000f }) > 0.5f
                                    }
                                    if (customized && count != viewModel.bandCount) {
                                        pendingBandCount = count
                                    } else if (count != viewModel.bandCount) {
                                        viewModel.updateBandCount(count)
                                    }
                                }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(onClick = { rangeMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("±${viewModel.gainRangeDb.toInt()} dB")
                    }
                    DropdownMenu(expanded = rangeMenuOpen, onDismissRequest = { rangeMenuOpen = false }) {
                        listOf(15f, 18f, 24f, 36f, 48f).forEach { range ->
                            DropdownMenuItem(
                                text = { Text("±${range.toInt()} dB") },
                                onClick = {
                                    rangeMenuOpen = false
                                    viewModel.setGainRange(range)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (!viewModel.hideSingleBandToggle) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Single Band Adjustment")
                    Text(
                        "Move one band at a time during touch and drag for precise control.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = viewModel.singleBandAdjustment,
                    onCheckedChange = { viewModel.updateSingleBandAdjustment(it) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val freqs = viewModel.parametricBands.map { it.freqHz }
            for (i in 0 until viewModel.bandCount) {
                val value = viewModel.eqValues.getOrElse(i) { 0f }
                val freq = freqs.getOrElse(i) { defaultFreqs.getOrElse(i) { 1000f } }
                val customized = kotlin.math.abs(freq - defaultFreqs.getOrElse(i) { 1000f }) > 0.5f
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(42.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(185.dp)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Slider(
                            value = value,
                            onValueChange = { viewModel.setBandValue(i, it) },
                            valueRange = -viewModel.gainRangeDb..viewModel.gainRangeDb,
                            modifier = Modifier
                                .rotate(-90f)
                                .width(180.dp)
                        )
                    }
                    Text(
                        text = formatFreq(freq),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = if (customized) FontWeight.Bold else FontWeight.Normal,
                        textDecoration = if (customized) TextDecoration.Underline else TextDecoration.None,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(Modifier)
                    )
                    TextButton(
                        onClick = { fineTuneIndex = i },
                        modifier = Modifier.height(22.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("±", fontSize = 10.sp)
                    }
                    Text(
                        text = "%+.1f".format(value),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!viewModel.hideManualEq) {
                OutlinedButton(onClick = { showManualEq = true }, modifier = Modifier.weight(1f)) {
                    Text("Manually Adjust EQ", fontSize = 12.sp)
                }
            }
            OutlinedButton(onClick = { viewModel.resetEqToFlat() }, modifier = Modifier.weight(1f)) {
                Text("Flat")
            }
            OutlinedButton(onClick = { viewModel.resetParametricFrequencies() }, modifier = Modifier.weight(1f)) {
                Text("Reset Frequencies", fontSize = 12.sp)
            }
        }

        Text("Presets", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PresetLibrary.namesFor(viewModel.bandCount).forEach { name ->
                val selected = viewModel.currentPresetName == name
                if (selected) {
                    Button(onClick = {
                        viewModel.currentPresetName = name
                        viewModel.setCurve(PresetLibrary.curveFor(name, viewModel.bandCount, viewModel.gainRangeDb))
                        viewModel.saveToPrefs()
                    }) { Text(name, fontSize = 12.sp) }
                } else {
                    OutlinedButton(onClick = {
                        viewModel.currentPresetName = name
                        viewModel.setCurve(PresetLibrary.curveFor(name, viewModel.bandCount, viewModel.gainRangeDb))
                        viewModel.saveToPrefs()
                    }) { Text(name, fontSize = 12.sp) }
                }
            }
        }

        Text(
            "Range: -${viewModel.gainRangeDb.toInt()} to +${viewModel.gainRangeDb.toInt()} dB per band",
            style = MaterialTheme.typography.bodySmall
        )
    }

    if (showBandHelp) {
        AlertDialog(
            onDismissRequest = { showBandHelp = false },
            title = { Text("About Equalizer Bands") },
            text = {
                Text(
                    "Choose how many frequency bands your equalizer should have. Changing the band count resets parametric frequencies; graphic EQ slider values are scaled to fit the new band count, not lost. Saved profiles and other settings stay intact."
                )
            },
            confirmButton = { TextButton(onClick = { showBandHelp = false }) { Text("Close") } }
        )
    }

    pendingBandCount?.let { count ->
        AlertDialog(
            onDismissRequest = { pendingBandCount = null },
            title = { Text("Reset parametric freqs?") },
            text = {
                Text("Changing the band count resets parametric frequencies; graphic slider values are scaled to match.")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateBandCount(count)
                    pendingBandCount = null
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { pendingBandCount = null }) { Text("Cancel") }
            }
        )
    }

    fineTuneIndex?.let { index ->
        if (index in viewModel.parametricBands.indices) {
            var freqText by remember(index) { mutableStateOf(viewModel.parametricBands[index].freqHz.toInt().toString()) }
            val freq = viewModel.parametricBands[index].freqHz
            val defaultFreq = defaultFreqs.getOrElse(index) { 1000f }
            AlertDialog(
                onDismissRequest = { fineTuneIndex = null },
                title = { Text("Band ${index + 1} • Fine Tune") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("This is a parametric EQ. Pick the exact frequency this band controls. Useful for following a headphone tuning recipe, or fixing one specific tone that sounds off.")
                        Text("Frequency: ${formatFreq(freq)}  (default ${formatFreq(defaultFreq)})")
                        OutlinedTextField(
                            value = freqText,
                            onValueChange = { input ->
                                freqText = input.filter { it.isDigit() || it == '.' }
                                freqText.toFloatOrNull()?.let { value ->
                                    viewModel.setParametricBandFrequency(index, value)
                                }
                            },
                            label = { Text("Frequency (Hz)") },
                            singleLine = true
                        )
                        Slider(
                            value = freq,
                            onValueChange = { value ->
                                viewModel.setParametricBandFrequency(index, value)
                                freqText = value.toInt().toString()
                            },
                            valueRange = 20f..20000f
                        )
                        Text(
                            "Moving a band only changes that band. Bands you don't touch keep their default frequencies and keep working as usual.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = {
                            viewModel.setParametricBandFrequency(index, defaultFreq)
                            freqText = defaultFreq.toInt().toString()
                        }) { Text("Reset this band") }
                    }
                },
                confirmButton = { TextButton(onClick = { fineTuneIndex = null }) { Text("Done") } }
            )
        }
    }

    if (showManualEq) {
        AlertDialog(
            onDismissRequest = { showManualEq = false },
            title = { Text("Manually Adjust EQ") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0 until viewModel.bandCount) {
                        var text by remember(i, viewModel.bandCount) { mutableStateOf("%.1f".format(viewModel.eqValues.getOrElse(i) { 0f })) }
                        val freq = viewModel.parametricBands.getOrNull(i)?.freqHz ?: defaultFreqs.getOrElse(i) { 1000f }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(formatFreq(freq), modifier = Modifier.width(54.dp), fontSize = 12.sp)
                            OutlinedTextField(
                                value = text,
                                onValueChange = { input ->
                                    text = input
                                    input.toFloatOrNull()?.let { viewModel.setBandValue(i, it) }
                                },
                                label = { Text("dB") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showManualEq = false }) { Text("Apply") } },
            dismissButton = { TextButton(onClick = { showManualEq = false }) { Text("Cancel") } }
        )
    }
}

private fun formatFreq(freq: Float): String =
    if (freq >= 1000f) "%.1fk".format(freq / 1000f) else "${freq.toInt()}"

@Composable
private fun EffectsTab(viewModel: MainViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EffectCard(
            title = "Bass Boost",
            enabled = viewModel.bassBoostEnabled,
            onToggle = { viewModel.bassBoostEnabled = it; viewModel.updateBassBoost() },
            infoText = "Raises the volume of frequencies below the cutoff. Slider controls how much; frequency picker controls where it stops.\n\nGain — strength of the boost, 0–100% (≈ 0–22 dB). Typical: 50–70%. Push to 100% only on headphones.\nCutoff frequency — where the shelf stops; bands at and below get boosted. Phone speakers: ~250 Hz. Headphones/earbuds: ~150 Hz. Tiny Bluetooth speakers: ~300 Hz.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            LabeledSlider(
                label = "Gain ${viewModel.bassBoostGain.toInt()}%",
                value = viewModel.bassBoostGain,
                range = 0f..100f,
                onChange = { viewModel.bassBoostGain = it; viewModel.updateBassBoost() }
            )
            FrequencySelector(
                selected = viewModel.bassBoostFrequency,
                options = listOf(60, 100, 200, 350),
                onSelect = { viewModel.bassBoostFrequency = it; viewModel.updateBassBoost() }
            )
            Text(
                "Bass Boost uses its own fixed frequencies (60/100/200/350 Hz). It works the same regardless of where you put your bands.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        EffectCard(
            title = "Audio Balance",
            enabled = viewModel.balanceEnabled,
            onToggle = { viewModel.balanceEnabled = it; viewModel.updateBalance() },
            infoText = "Shift audio between the left and right channels.\n\nNegative values push audio to the left, positive to the right. Center (0) is normal stereo.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            LabeledSlider(
                label = if (viewModel.balanceValue == 0f) "Balance: Center" else "Balance: %+.0f".format(viewModel.balanceValue),
                value = viewModel.balanceValue,
                range = -50f..50f,
                onChange = { viewModel.balanceValue = it; viewModel.updateBalance() }
            )
            Text("Range: -50 (full left) to +50 (full right). 0 is centered stereo.", style = MaterialTheme.typography.bodySmall)
        }

        EffectCard(
            title = "Equal Loudness",
            enabled = viewModel.compressorEnabled,
            onToggle = {
                viewModel.compressorEnabled = it
                if (it) viewModel.noiseGateEnabled = false
                viewModel.updateCompressor()
            },
            infoText = "Reduces dynamic range — soft parts sound louder, loud parts get tamed. Multi-band mode treats bass, mids, and treble separately.\n\nAutomatically tuned defaults — no manual controls in this version. Threshold, ratio, attack, release, knee, and band counts are set internally for typical music playback.\n\nEnabling this disables Noise Gate.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            Text(
                "Automatically tuned defaults — no manual controls in this version. Threshold, ratio, attack, release, knee, and band counts are set internally for typical music playback.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        EffectCard(
            title = "Haptic Bass",
            enabled = viewModel.hapticEnabled,
            onToggle = { viewModel.hapticEnabled = it; viewModel.updateHaptic() },
            infoText = "Turns your music's bass into phone vibration — a subwoofer in your hand. Does not change what you hear from speakers or headphones.\n\nRequires the playing app to mark its audio as haptic-eligible. Many streaming and video apps don't, so the toggle may be on but produce no vibration.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            Text(
                if (AudioProcessingManager.supportsHapticGenerator) "On this device: Supported" else "Haptic Bass isn't supported on this device",
                style = MaterialTheme.typography.bodySmall,
                color = if (AudioProcessingManager.supportsHapticGenerator) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
            )
        }

        EffectCard(
            title = "Limiter",
            enabled = viewModel.limiterEnabled,
            onToggle = { viewModel.limiterEnabled = it; viewModel.updateLimiter() },
            infoText = "Limiter controls the maximum output level by reducing signals that exceed the threshold. Useful for preventing distortion and clipping in high-level audio signals.\n\nThreshold: level above which the limiter engages. Lower catches sooner.\nAttack: how fast it clamps a peak.\nRelease: how fast it lets go after the peak.\nRatio: how hard it limits. 10:1 ≈ a hard ceiling.\nPost-gain: extra gain after limiting to make up volume.\nAuto-gain computes post-gain for you from threshold and ratio.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            LabeledSlider(
                label = "Threshold: %.1f dB".format(viewModel.limiterThreshold),
                value = viewModel.limiterThreshold,
                range = -60f..0f,
                onChange = { viewModel.limiterThreshold = it; viewModel.updateLimiter() }
            )
            LabeledSlider(
                label = "Ratio: %.1f".format(viewModel.limiterRatio),
                value = viewModel.limiterRatio,
                range = 1f..20f,
                onChange = { viewModel.limiterRatio = it; viewModel.updateLimiter() }
            )
            LabeledSlider(
                label = "Attack: %.0f ms".format(viewModel.limiterAttack),
                value = viewModel.limiterAttack,
                range = 0f..200f,
                onChange = { viewModel.limiterAttack = it; viewModel.updateLimiter() }
            )
            LabeledSlider(
                label = "Release: %.0f ms".format(viewModel.limiterRelease),
                value = viewModel.limiterRelease,
                range = 0f..1000f,
                onChange = { viewModel.limiterRelease = it; viewModel.updateLimiter() }
            )
            LabeledSlider(
                label = "Post Gain: %.1f dB".format(viewModel.limiterPostGain),
                value = if (viewModel.limiterAutoGain) 0f else viewModel.limiterPostGain,
                range = 0f..24f,
                onChange = { viewModel.limiterPostGain = it; viewModel.updateLimiter() }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Automatic Post-Gain", modifier = Modifier.weight(1f))
                Switch(
                    checked = viewModel.limiterAutoGain,
                    onCheckedChange = { viewModel.limiterAutoGain = it; viewModel.updateLimiter() }
                )
            }
        }

        EffectCard(
            title = "Loudness",
            enabled = viewModel.loudnessEnabled,
            onToggle = { viewModel.loudnessEnabled = it; viewModel.updateLoudness() },
            infoText = "Adds extra gain to the entire signal. Acts like a software amplifier when OS volume is already maxed.\n\nGain — extra dB added to the whole signal. Typical: 3–6 dB safe, 6–12 dB louder. Above 12 dB risks distortion — keep the Limiter on.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            LabeledSlider(
                label = "Gain %.1f dB".format(viewModel.loudnessValue),
                value = viewModel.loudnessValue,
                range = 0f..24f,
                onChange = { viewModel.loudnessValue = it; viewModel.updateLoudness() }
            )
        }

        EffectCard(
            title = "Noise Gate",
            enabled = viewModel.noiseGateEnabled,
            onToggle = {
                viewModel.noiseGateEnabled = it
                if (it) viewModel.compressorEnabled = false
                viewModel.updateNoiseGate()
            },
            infoText = "Noise Gate increases dynamic range by attenuating signals below the threshold. Useful for reducing low-level noise and increasing clarity. Enabling this disables Equal Loudness.\n\nBelow the gate threshold, expands (reduces) signal gradually instead of cutting hard.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            LabeledSlider("Threshold: %.1f dB".format(viewModel.noiseGateThreshold), viewModel.noiseGateThreshold, -100f..0f) { viewModel.noiseGateThreshold = it; viewModel.updateNoiseGate() }
            LabeledSlider("Ratio: %.1f".format(viewModel.noiseGateRatio), viewModel.noiseGateRatio, 1f..20f) { viewModel.noiseGateRatio = it; viewModel.updateNoiseGate() }
            LabeledSlider("Attack Time: %.0f ms".format(viewModel.noiseGateAttack), viewModel.noiseGateAttack, 0f..200f) { viewModel.noiseGateAttack = it; viewModel.updateNoiseGate() }
            LabeledSlider("Release Time: %.0f ms".format(viewModel.noiseGateRelease), viewModel.noiseGateRelease, 0f..1000f) { viewModel.noiseGateRelease = it; viewModel.updateNoiseGate() }
            LabeledSlider("Hold Time: %.0f ms".format(viewModel.noiseGateHold), viewModel.noiseGateHold, 0f..500f) { viewModel.noiseGateHold = it; viewModel.updateNoiseGate() }
            LabeledSlider("Knee Width: %.1f dB".format(viewModel.noiseGateKnee), viewModel.noiseGateKnee.coerceIn(0f, 24f), 0f..24f) { viewModel.noiseGateKnee = it; viewModel.updateNoiseGate() }
            LabeledSlider("Cutoff Frequency: %.0f Hz".format(viewModel.noiseGateCutoff), viewModel.noiseGateCutoff.coerceIn(20f, 20000f), 20f..20000f) { viewModel.noiseGateCutoff = it; viewModel.updateNoiseGate() }
            LabeledSlider("Expander Threshold: %.1f dB".format(viewModel.noiseGateExpanderThreshold), viewModel.noiseGateExpanderThreshold, -100f..0f) { viewModel.noiseGateExpanderThreshold = it; viewModel.updateNoiseGate() }
            LabeledSlider("Expander Ratio: %.2f".format(viewModel.noiseGateExpanderRatio), viewModel.noiseGateExpanderRatio, 0.5f..4f) { viewModel.noiseGateExpanderRatio = it; viewModel.updateNoiseGate() }
            LabeledSlider("Pre Gain: %.1f dB".format(viewModel.noiseGatePreGain), viewModel.noiseGatePreGain, -24f..24f) { viewModel.noiseGatePreGain = it; viewModel.updateNoiseGate() }
            LabeledSlider("Post Gain: %.1f dB".format(viewModel.noiseGatePostGain), viewModel.noiseGatePostGain, -24f..24f) { viewModel.noiseGatePostGain = it; viewModel.updateNoiseGate() }
        }

        EffectCard(
            title = "Reverb",
            enabled = viewModel.reverbEnabled,
            onToggle = { viewModel.reverbEnabled = it; viewModel.updateReverb() },
            infoText = "Mixes simulated reflections into the audio. Presets set the room size and decay character.\n\nPreset — picks the room character. Small Room: vocals, podcasts. Medium/Large Room: acoustic, jazz. Medium/Large Hall: orchestral, cinematic (avoid on bass-heavy music). Plate: studio polish, dense and short. \"None\" turns the wet signal off without disabling the effect.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            if (!AudioProcessingManager.supportsReverb) {
                Text("Reverb isn't supported on this device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            val presets = listOf("None", "Small Room", "Medium Room", "Large Room", "Medium Hall", "Large Hall", "Plate")
            presets.forEachIndexed { index, name ->
                val selected = viewModel.reverbPreset == index
                TextButton(onClick = {
                    viewModel.reverbPreset = index
                    viewModel.updateReverb()
                }) {
                    Text(if (selected) "✓ $name" else name)
                }
            }
        }

        EffectCard(
            title = "Virtualizer",
            enabled = viewModel.virtualizerEnabled,
            onToggle = { viewModel.virtualizerEnabled = it; viewModel.updateVirtualizer() },
            infoText = "Widens the stereo image so audio feels less \"in your head.\" Simulates speakers placed around you using stereo cues. Output mode optimizes for Headphones (binaural) or Speakers (transaural).\n\nStrength — width of the stereo effect, 0–100%. Typical: 50–80% feels natural; 100% can sound hollow.",
            showInfo = viewModel.showEffectInfoLinks
        ) {
            LabeledSlider(
                label = "Virtualizer: ${viewModel.virtualizerStrength.toInt()}%",
                value = viewModel.virtualizerStrength,
                range = 0f..100f,
                onChange = { viewModel.virtualizerStrength = it; viewModel.updateVirtualizer() }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Auto", "Headphones", "Speakers").forEachIndexed { index, name ->
                    TextButton(onClick = {
                        viewModel.virtualizerMode = index
                        viewModel.updateVirtualizer()
                    }) {
                        Text(if (viewModel.virtualizerMode == index) "✓ $name" else name)
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectCard(
    title: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    infoText: String = "",
    showInfo: Boolean = false,
    content: @Composable () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            if (showInfo && infoText.isNotEmpty()) {
                TextButton(onClick = { showDialog = true }) { Text("What is this?", fontSize = 12.sp) }
            }
            if (enabled) {
                Spacer(modifier = Modifier.height(6.dp))
                content()
            }
        }
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(title) },
            text = { Text(infoText) },
            confirmButton = { TextButton(onClick = { showDialog = false }) { Text("Got it") } }
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range
        )
    }
}

@Composable
private fun FrequencySelector(selected: Int, options: List<Int>, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { freq ->
            TextButton(onClick = { onSelect(freq) }, modifier = Modifier.weight(1f)) {
                Text((if (selected == freq) "✓ " else "") + "${freq}Hz", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ProfilesTab(viewModel: MainViewModel) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProfileId by remember { mutableStateOf<String?>(null) }
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }
    var profileName by remember { mutableStateOf("") }
    var applyAutomatically by remember { mutableStateOf(false) }
    val deviceTypes = remember { mutableStateListOf<String>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Saved Profiles", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = {
                profileName = ""
                applyAutomatically = false
                deviceTypes.clear()
                editingProfileId = null
                showCreateDialog = true
            }) { Text("Create New Profile") }
        }
        Text(
            if (viewModel.profiles.isEmpty()) "No saved profiles yet. Create one to get started." else "${viewModel.profiles.size} saved",
            style = MaterialTheme.typography.bodySmall
        )
        if (viewModel.activeProfileId != null) {
            OutlinedButton(onClick = { viewModel.updateCurrentProfile() }, modifier = Modifier.fillMaxWidth()) {
                Text("Save to Last Applied Profile")
            }
        }
        viewModel.profiles.forEach { profile ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (profile.id == viewModel.activeProfileId) "★ ${profile.name}" else profile.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "${profile.equalizerValues.size} bands • ±${(profile.eqGainRangeDb ?: 15f).toInt()} dB" +
                                    if (profile.presetName.isNotBlank()) " • ${profile.presetName}" else "",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (profile.applyAutomatically) {
                                Text("Apply profile automatically: ${profile.deviceTypes.joinToString()}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.applyProfile(profile) }, modifier = Modifier.weight(1f)) {
                            Text("Load Profile")
                        }
                        OutlinedButton(onClick = {
                            profileName = profile.name
                            applyAutomatically = profile.applyAutomatically
                            deviceTypes.clear()
                            deviceTypes.addAll(profile.deviceTypes)
                            editingProfileId = profile.id
                            showCreateDialog = true
                        }, modifier = Modifier.weight(1f)) { Text("Edit") }
                        OutlinedButton(onClick = { deleteConfirmId = profile.id }, modifier = Modifier.weight(1f)) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
        Text(
            "Auto-Apply lets a profile activate automatically when you connect specific headphones or devices. Bluetooth devices are auto-detected when connected.",
            style = MaterialTheme.typography.bodySmall
        )
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (editingProfileId == null) "Create New Profile" else "Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Profile Name") },
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Apply profile automatically", modifier = Modifier.weight(1f))
                        Switch(checked = applyAutomatically, onCheckedChange = { applyAutomatically = it })
                    }
                    listOf("Bluetooth", "Wired Headset", "Phone Speaker", "Speaker").forEach { type ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(type, modifier = Modifier.weight(1f))
                            Switch(
                                checked = deviceTypes.contains(type),
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (!deviceTypes.contains(type)) deviceTypes.add(type)
                                    } else {
                                        deviceTypes.remove(type)
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = profileName.trim()
                    if (trimmed.isNotEmpty()) {
                        if (editingProfileId != null) {
                            val existing = viewModel.profiles.firstOrNull { it.id == editingProfileId }
                            if (existing != null) {
                                val updated = viewModel.buildProfile().copy(
                                    id = existing.id,
                                    name = trimmed,
                                    presetName = viewModel.currentPresetName,
                                    applyAutomatically = applyAutomatically,
                                    deviceTypes = deviceTypes.toMutableList()
                                )
                                viewModel.profiles.removeAll { it.id == existing.id }
                                viewModel.profiles.add(updated)
                                viewModel.activeProfileId = updated.id
                                viewModel.currentProfileName = updated.name
                                viewModel.saveCurrentAsProfile(trimmed, applyAutomatically, deviceTypes.toList())
                            }
                        } else {
                            viewModel.saveCurrentAsProfile(trimmed, applyAutomatically, deviceTypes.toList())
                        }
                    }
                    showCreateDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    deleteConfirmId?.let { id ->
        val name = viewModel.profiles.firstOrNull { it.id == id }?.name ?: ""
        AlertDialog(
            onDismissRequest = { deleteConfirmId = null },
            title = { Text("Delete profile") },
            text = { Text("Delete profile \"$name\"? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteProfile(id)
                    deleteConfirmId = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmId = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsTab(viewModel: MainViewModel) {
    val context = LocalContext.current
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showResetParametricDialog by remember { mutableStateOf(false) }
    var showCheatSheet by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    val backupOptions = listOf(
        "Saved Profiles", "Equalizer", "Bass Boost", "Audio Balance", "Equal Loudness",
        "Haptic Bass", "Limiter Settings", "Loudness", "Noise Gate", "Reverb",
        "Virtualizer", "App Settings"
    )
    val selectedBackupOptions = remember { mutableStateListOf<String>().apply { addAll(backupOptions) } }
    val gson = remember { Gson() }

    val createBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                val filtered = filterBackup(viewModel.createBackupData(), selectedBackupOptions)
                val json = gson.toJson(filtered)
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                statusMessage = "Backup saved"
            }.onFailure { statusMessage = "Backup failed" }
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@runCatching
                val backup = gson.fromJson(raw, BackupData::class.java)
                if (backup != null) {
                    viewModel.restoreBackup(backup)
                    statusMessage = "Restore completed successfully"
                } else statusMessage = "Failed to restore backup"
            }.onFailure { statusMessage = "Failed to restore backup" }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)
        if (statusMessage.isNotEmpty()) {
            Text(statusMessage, color = MaterialTheme.colorScheme.primary)
        }

        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { showThemeDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Theme: ${viewModel.themeMode.label}")
        }
        OutlinedButton(onClick = { showLanguageDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Language: ${languageLabel(viewModel.language)}")
        }
        ToggleRow("Show Explanatory Text", "Display helpful text explaining features and controls", viewModel.explanatoryTextEnabled) {
            viewModel.explanatoryTextEnabled = it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Band Count Selector", "Show the 5/7/10/… chips above the equalizer", !viewModel.hideBandSelector) {
            viewModel.hideBandSelector = !it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Manually Adjust EQ Button", "Show the button below the equalizer that opens the numeric dB editor", !viewModel.hideManualEq) {
            viewModel.hideManualEq = !it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Single Band Adjustment Toggle", "Show the single-band switch below the equalizer", !viewModel.hideSingleBandToggle) {
            viewModel.hideSingleBandToggle = !it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Background Status Icon", "Show the top-bar icon that turns green when effects are running in background", viewModel.showBackgroundPill) {
            viewModel.showBackgroundPill = it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Media Status Icon", "Show the top-bar icon that turns green when a media player is detected", viewModel.showPlayerPill) {
            viewModel.showPlayerPill = it; viewModel.saveToPrefs()
        }
        ToggleRow("Show \"What Is This?\" Links", "Display info links under each effect toggle", viewModel.showEffectInfoLinks) {
            viewModel.showEffectInfoLinks = it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Meters Visualization", "Display visual meters showing audio levels", viewModel.metersVisualizationEnabled) {
            viewModel.metersVisualizationEnabled = it; viewModel.saveToPrefs()
        }
        ToggleRow("Show Media Volume Slider", "Display media volume slider showing device volume", viewModel.volumeSliderEnabled) {
            viewModel.volumeSliderEnabled = it; viewModel.saveToPrefs()
        }

        Text("Equalizer", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.setGainRange(viewModel.gainRangeDb.coerceAtLeast(15f)) }, modifier = Modifier.weight(1f)) {
                Text("EQ Gain Range: ±${viewModel.gainRangeDb.toInt()} dB", fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15f, 18f, 24f, 36f, 48f).forEach { range ->
                if (viewModel.gainRangeDb == range) {
                    Button(onClick = { viewModel.setGainRange(range) }) { Text("±${range.toInt()}", fontSize = 12.sp) }
                } else {
                    OutlinedButton(onClick = { viewModel.setGainRange(range) }) { Text("±${range.toInt()}", fontSize = 12.sp) }
                }
            }
        }
        OutlinedButton(onClick = { showResetParametricDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Reset Parametric Frequencies")
        }
        OutlinedButton(onClick = { showResetDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Reset to Defaults")
        }
        ToggleRow("Advanced Effects (Legacy Mode)", "Legacy effect mode flag saved in preferences", viewModel.legacyEffects) {
            viewModel.legacyEffects = it; viewModel.saveToPrefs()
        }

        Text("System", style = MaterialTheme.typography.titleMedium)
        Text("Audio Source", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (viewModel.keepConnectedToMusicPlayer && !viewModel.keepConnectedToGlobalMix) {
                Button(onClick = {
                    viewModel.keepConnectedToMusicPlayer = true
                    viewModel.keepConnectedToGlobalMix = false
                    viewModel.saveToPrefs()
                }, modifier = Modifier.weight(1f)) { Text("Music Player Only", fontSize = 12.sp) }
            } else {
                OutlinedButton(onClick = {
                    viewModel.keepConnectedToMusicPlayer = true
                    viewModel.keepConnectedToGlobalMix = false
                    viewModel.saveToPrefs()
                }, modifier = Modifier.weight(1f)) { Text("Music Player Only", fontSize = 12.sp) }
            }
            if (viewModel.keepConnectedToGlobalMix) {
                Button(onClick = {
                    viewModel.keepConnectedToGlobalMix = true
                    viewModel.keepConnectedToMusicPlayer = false
                    viewModel.saveToPrefs()
                }, modifier = Modifier.weight(1f)) { Text("Global Mix", fontSize = 12.sp) }
            } else {
                OutlinedButton(onClick = {
                    viewModel.keepConnectedToGlobalMix = true
                    viewModel.keepConnectedToMusicPlayer = false
                    viewModel.saveToPrefs()
                }, modifier = Modifier.weight(1f)) { Text("Global Mix", fontSize = 12.sp) }
            }
        }
        ToggleRow("Only Connect to Music Player", "Equalizer attaches only to music players, not the global mix", viewModel.keepConnectedToMusicPlayer) {
            viewModel.keepConnectedToMusicPlayer = it
            if (it) viewModel.keepConnectedToGlobalMix = false
            viewModel.saveToPrefs()
        }
        TextButton(onClick = {
            runCatching {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                context.startActivity(intent)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Hide/Show Notifications") }
        TextButton(onClick = {
            runCatching {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:${context.packageName}"))
                context.startActivity(intent)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Disable Battery Optimization") }
        TextButton(onClick = {
            runCatching {
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                context.startActivity(intent)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Music Recap Listener") }
        TextButton(onClick = { context.startActivity(Intent(context, RecapActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) {
            Text("Your Recap")
        }

        Text("Data", style = MaterialTheme.typography.titleMedium)
        Text("Backup & Restore", style = MaterialTheme.typography.titleSmall)
        Text("Backup or restore your entire data", style = MaterialTheme.typography.bodySmall)
        Text("Backup Settings", style = MaterialTheme.typography.bodySmall)
        backupOptions.forEach { option ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(option, modifier = Modifier.weight(1f), fontSize = 13.sp)
                Switch(
                    checked = selectedBackupOptions.contains(option),
                    onCheckedChange = { checked ->
                        if (checked) {
                            if (!selectedBackupOptions.contains(option)) selectedBackupOptions.add(option)
                        } else selectedBackupOptions.remove(option)
                    }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (selectedBackupOptions.isEmpty()) {
                    statusMessage = "Please select at least one option to backup"
                } else {
                    createBackupLauncher.launch("ai_equalizer_backup.json")
                }
            }, modifier = Modifier.weight(1f)) { Text("Backup") }
            OutlinedButton(onClick = { openBackupLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.weight(1f)) {
                Text("Restore")
            }
        }

        Text("Help & Support", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { showCheatSheet = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Settings cheat sheet")
        }
        OutlinedButton(onClick = { showHelpDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("How Profiles Work")
        }
        OutlinedButton(onClick = {
            runCatching {
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                context.startActivity(intent)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Recap Notification Access") }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Theme") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ThemeMode.entries.forEach { mode ->
                        TextButton(onClick = {
                            viewModel.themeMode = mode
                            viewModel.saveToPrefs()
                            showThemeDialog = false
                        }) {
                            Text(if (viewModel.themeMode == mode) "✓ ${mode.label}" else mode.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Select Language") },
            text = {
                Column {
                    listOf("system" to "System Default", "en" to "English", "id" to "Bahasa Indonesia").forEach { (code, label) ->
                        TextButton(onClick = {
                            viewModel.language = code
                            viewModel.saveToPrefs()
                            showLanguageDialog = false
                        }) {
                            Text(if (viewModel.language == code) "✓ $label" else label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset to Defaults") },
            text = {
                Text("• EQ sliders, all effects, parametric bands, band count, gain range, and status pills reset to defaults.\n• Theme, language, audio source, saved profiles, and Recap listening history stay intact.\n• This action cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetAllAudioSettings()
                    statusMessage = "Settings have been reset to defaults"
                    showResetDialog = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("Cancel") } }
        )
    }

    if (showResetParametricDialog) {
        AlertDialog(
            onDismissRequest = { showResetParametricDialog = false },
            title = { Text("Reset parametric frequencies?") },
            text = {
                Text("• Every band's frequency goes back to the ISO default for your current band count.\n• Your graphic EQ slider values and all effects stay intact.\n• Edited markers (bold/underline) are cleared.\n• This action cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetParametricFrequencies()
                    statusMessage = "Parametric frequencies reset"
                    showResetParametricDialog = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetParametricDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCheatSheet) {
        AlertDialog(
            onDismissRequest = { showCheatSheet = false },
            title = { Text("Settings cheat sheet") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Changing the number of bands", fontWeight = FontWeight.Bold)
                    Text("• Graphic EQ sliders resample to fit the new count. Values aren't lost, just stretched.\n• Parametric band frequencies reset to defaults for the new count.\n• Custom frequencies are wiped.\n• A confirmation dialog warns first if you have any customizations.")
                    Text("Changing the EQ Gain Range", fontWeight = FontWeight.Bold)
                    Text("• Parametric frequencies stay unchanged.\n• Any band gain bigger than the new range is clamped.\n• Saved profiles keep their original values. Raise the range back and reload the profile to recover them.")
                    Text("Loading a profile with a different band count", fontWeight = FontWeight.Bold)
                    Text("• Graphic EQ sliders resample to your current count.\n• Parametric resets to your current count's ISO defaults.\n• The profile's parametric customizations don't carry over to a different band count.\n• Other settings load as saved. Gain range is capped to your current ceiling.")
                    Text("Restoring from a backup", fontWeight = FontWeight.Bold)
                    Text("• Every section present in the backup file is applied.\n• The pill toggles in the Backup sheet only filter what goes INTO the backup file when you create it. They don't filter on restore.")
                    Text("Reset to Defaults vs Reset Parametric Frequencies", fontWeight = FontWeight.Bold)
                    Text("• Reset to Defaults wipes EQ sliders, all effects, band count, gain range, and parametric back to defaults.\n• It keeps theme, language, audio source, and saved profiles.\n• Reset Parametric Frequencies only resets band frequencies to defaults for your current count. Everything else stays as it was.")
                }
            },
            confirmButton = { TextButton(onClick = { showCheatSheet = false }) { Text("Close") } }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("How Profiles Work") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your audio settings (e.g., equalizer band values) are saved in two places:\n• In a profile (when you save it).\n• In the app's default memory (automatically).")
                    Text("If you change audio settings but don't update the profile, the new audio settings are kept only in app memory and overwritten if you apply another profile or make more changes.")
                    Text("After making adjustments to your audio settings, always tap 'Save to Last Applied Profile' to save them. Note that this updates the most recently used profile.")
                    Text("'Auto-Apply' lets a profile activate automatically when you connect specific headphones or devices. When you open the app, if a connected device matches an Auto-Apply profile, that profile is applied automatically. Otherwise, the app loads the most recently applied audio settings by you.")
                    Text("Profiles are tied to the band count you had when saving. Load a profile saved at a different band count, and your parametric frequency customizations reset to defaults. Other settings load as saved.")
                    Text("Bluetooth devices are auto-detected when connected. Tick the Bluetooth checkbox on a profile to make any connected Bluetooth device activate that profile.")
                }
            },
            confirmButton = { TextButton(onClick = { showHelpDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun languageLabel(code: String): String = when (code) {
    "en" -> "English"
    "id" -> "Bahasa Indonesia"
    else -> "System Default"
}

private fun filterBackup(data: BackupData, selected: List<String>): BackupData {
    return BackupData(
        appSettings = if (selected.contains("App Settings")) data.appSettings else null,
        equalizer = if (selected.contains("Equalizer")) data.equalizer else null,
        bassBoost = if (selected.contains("Bass Boost")) data.bassBoost else null,
        audioBalance = if (selected.contains("Audio Balance")) data.audioBalance else null,
        compressor = if (selected.contains("Equal Loudness")) data.compressor else null,
        hapticBass = if (selected.contains("Haptic Bass")) data.hapticBass else null,
        limiter = if (selected.contains("Limiter Settings")) data.limiter else null,
        loudness = if (selected.contains("Loudness")) data.loudness else null,
        noiseGate = if (selected.contains("Noise Gate")) data.noiseGate else null,
        reverb = if (selected.contains("Reverb")) data.reverb else null,
        virtualizer = if (selected.contains("Virtualizer")) data.virtualizer else null,
        savedProfiles = if (selected.contains("Saved Profiles")) data.savedProfiles else mutableListOf(),
        parametricBands = data.parametricBands,
        customPreset = data.customPreset
    )
}
