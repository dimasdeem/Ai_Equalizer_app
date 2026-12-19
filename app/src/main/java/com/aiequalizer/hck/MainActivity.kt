package com.aiequalizer.hck

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF4FD1C5),
                    background = Color(0xFF101418),
                    surface = Color(0xFF181F26)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EqualizerScreen(viewModel)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onActivityStarted()
    }

    override fun onStop() {
        viewModel.onActivityStopped()
        super.onStop()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveToPrefs()
    }
}

@Composable
private fun EqualizerScreen(viewModel: MainViewModel) {
    val gains = viewModel.gains.toList()
    val status = AudioProcessingManager.dspStatus
    val spectrum = viewModel.spectrumBands.toList()
    val peaks = viewModel.spectrumPeaks.toList()
    val sharedScroll = rememberScrollState()
    var manualEditBand by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Equalizer 31 Band", style = MaterialTheme.typography.titleLarge)
                Text(
                    "DynamicsProcessing pre-EQ • 31 bands • -48 dB to +48 dB",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(
                checked = viewModel.masterEnabled,
                onCheckedChange = { viewModel.updateDspEnabled(it) }
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = statusText(status),
                color = statusColor(status),
                fontSize = 12.sp,
                modifier = Modifier.padding(10.dp)
            )
        }

        if (viewModel.showProfilesSection) {
            ProfileSection(viewModel)
        }

        FeatureToggleRow(viewModel)

        if (viewModel.showGraphSection) {
            GraphSection(gains = gains, onReset = { viewModel.resetGains() })
        }

        if (viewModel.showSpectrumSection) {
            SpectrumSection(
                viewModel = viewModel,
                bands = spectrum,
                peaks = peaks,
                scrollState = sharedScroll
            )
        }

        FaderSection(
            gains = gains,
            scrollState = sharedScroll,
            onGainChange = { index, value -> viewModel.updateBandGain(index, value) },
            onEditValue = { index -> manualEditBand = index }
        )

        if (viewModel.showLimiterSection) {
            LimiterSection(viewModel)
        }

        if (viewModel.showNoiseGateSection) {
            NoiseGateSection(viewModel)
        }
    }

    manualEditBand?.let { index ->
        ManualGainDialog(
            index = index,
            currentGain = gains.getOrElse(index) { 0f },
            onDismiss = { manualEditBand = null },
            onApply = { value ->
                viewModel.updateBandGain(index, value)
                manualEditBand = null
            }
        )
    }
}

@Composable
private fun FeatureToggleRow(viewModel: MainViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FeatureToggleChip("Profiles", viewModel.showProfilesSection) {
            viewModel.updateShowProfilesSection(it)
        }
        FeatureToggleChip("Graph", viewModel.showGraphSection) {
            viewModel.updateShowGraphSection(it)
        }
        FeatureToggleChip("Spectrum", viewModel.showSpectrumSection) {
            viewModel.updateShowSpectrumSection(it)
        }
        FeatureToggleChip("Limiter", viewModel.showLimiterSection) {
            viewModel.updateShowLimiterSection(it)
        }
        FeatureToggleChip("Noise Gate", viewModel.showNoiseGateSection) {
            viewModel.updateShowNoiseGateSection(it)
        }
    }
}

@Composable
private fun FeatureToggleChip(label: String, visible: Boolean, onChange: (Boolean) -> Unit) {
    if (visible) {
        Button(
            onClick = { onChange(false) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text("$label On", fontSize = 11.sp, maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = { onChange(true) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text("$label Off", fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun GraphSection(gains: List<Float>, onReset: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "31 Band EQ Graph",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = onReset) {
                    Text("Reset")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(54.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text("+48 dB", fontSize = 9.sp)
                    Text("0 dB", fontSize = 9.sp)
                    Text("-48 dB", fontSize = 9.sp)
                }
                EqualizerGraph(
                    gains = gains,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun FaderSection(
    gains: List<Float>,
    scrollState: androidx.compose.foundation.ScrollState,
    onGainChange: (Int, Float) -> Unit,
    onEditValue: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "31 Band Faders",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Drag vertically to adjust; tap a dB value for manual numeric input.",
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in 0 until AudioProcessingManager.BAND_COUNT) {
                    val gain = gains.getOrElse(i) { 0f }
                    Column(
                        modifier = Modifier
                            .width(56.dp)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .clickable { onEditValue(i) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = String.format(Locale.US, "%+.1f", gain),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        VerticalFader(
                            value = gain,
                            onValueChange = { onGainChange(i, it) },
                            modifier = Modifier
                                .weight(1f)
                                .width(46.dp)
                        )
                        Text(
                            text = formatFrequency(AudioProcessingManager.FREQUENCIES[i]),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalFader(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val trackColor = Color(0xFF2C3945)
    val zeroColor = Color(0xFF607D8B)
    val fillColor = Color(0xFF4FD1C5)
    val handleColor = Color(0xFFE0F7F4)

    Box(
        modifier = modifier.pointerInput(Unit) {
            val pad = 10.dp.toPx()
            val usable = (size.height - pad * 2f).coerceAtLeast(1f)
            var dragValue = currentValue
            detectVerticalDragGestures(
                onDragStart = { dragValue = currentValue },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    val delta = -(dragAmount / usable) *
                        (AudioProcessingManager.MAX_GAIN - AudioProcessingManager.MIN_GAIN)
                    dragValue = (dragValue + delta)
                        .coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
                    currentOnChange(dragValue)
                }
            )
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 10.dp.toPx()
            val centerX = size.width / 2f
            val trackHeight = (size.height - pad * 2f).coerceAtLeast(1f)
            val trackWidth = 10.dp.toPx()
            val centerY = pad + trackHeight / 2f

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(centerX - trackWidth / 2f, pad),
                size = Size(trackWidth, trackHeight),
                cornerRadius = CornerRadius(trackWidth / 2f)
            )

            val clamped = value.coerceIn(
                AudioProcessingManager.MIN_GAIN,
                AudioProcessingManager.MAX_GAIN
            )
            val y = pad + (0.5f - clamped / (2f * AudioProcessingManager.MAX_GAIN)) * trackHeight

            drawLine(
                color = zeroColor,
                start = Offset(centerX - 16.dp.toPx(), centerY),
                end = Offset(centerX + 16.dp.toPx(), centerY),
                strokeWidth = 1.5.dp.toPx()
            )

            val top = minOf(centerY, y)
            val bottom = maxOf(centerY, y)
            if (bottom - top > 0.5f) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(centerX - trackWidth / 2f, top),
                    size = Size(trackWidth, bottom - top),
                    cornerRadius = CornerRadius(trackWidth / 2f)
                )
            }

            drawCircle(
                color = handleColor,
                radius = 10.dp.toPx(),
                center = Offset(centerX, y)
            )
            drawCircle(
                color = fillColor,
                radius = 6.5.dp.toPx(),
                center = Offset(centerX, y)
            )
        }
    }
}

@Composable
private fun EqualizerGraph(gains: List<Float>, modifier: Modifier = Modifier) {
    val curveColor = Color(0xFF4FD1C5)
    val zeroColor = Color(0xFF607D8B)
    val pointColor = Color(0xFFFFD54F)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padX = 8.dp.toPx()
        val padY = 8.dp.toPx()
        val midY = h / 2f

        drawLine(
            color = zeroColor,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.5.dp.toPx()
        )

        if (gains.isEmpty()) return@Canvas

        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val usableH = (h - padY * 2f).coerceAtLeast(1f)

        fun xFor(index: Int): Float =
            padX + if (gains.size > 1) usableW * index / (gains.size - 1) else usableW / 2f

        fun yFor(gain: Float): Float {
            val clamped = gain.coerceIn(
                AudioProcessingManager.MIN_GAIN,
                AudioProcessingManager.MAX_GAIN
            )
            return midY - (clamped / AudioProcessingManager.MAX_GAIN) * (usableH / 2f)
        }

        val path = Path()
        gains.forEachIndexed { index, gain ->
            val x = xFor(index)
            val y = yFor(gain)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = curveColor,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        gains.forEachIndexed { index, gain ->
            drawCircle(
                color = pointColor,
                radius = 3.dp.toPx(),
                center = Offset(xFor(index), yFor(gain))
            )
        }
    }
}

@Composable
private fun SpectrumSection(
    viewModel: MainViewModel,
    bands: List<Float>,
    peaks: List<Float>,
    scrollState: androidx.compose.foundation.ScrollState
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onRecordAudioPermissionResult(granted)
    }
    val contentWidth = (56 * AudioProcessingManager.BAND_COUNT + 4 * (AudioProcessingManager.BAND_COUNT - 1)).dp

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Spectrum", style = MaterialTheme.typography.titleMedium)
                    Text(viewModel.spectrumStatus, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = viewModel.spectrumEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.updateSpectrumEnabled(true)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        } else {
                            viewModel.updateSpectrumEnabled(false)
                        }
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Column(modifier = Modifier.width(contentWidth)) {
                    SpectrumCanvas(
                        bands = bands,
                        peaks = peaks,
                        modifier = Modifier
                            .width(contentWidth)
                            .height(128.dp)
                    )
                    Row(
                        modifier = Modifier.width(contentWidth),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
                            Text(
                                text = formatFrequency(AudioProcessingManager.FREQUENCIES[i]),
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpectrumCanvas(bands: List<Float>, peaks: List<Float>, modifier: Modifier = Modifier) {
    val highColor = Color(0xFFFF5252)
    val midColor = Color(0xFFFFD54F)
    val lowColor = Color(0xFF26A69A)
    val gridColor = Color(0x22FFFFFF)
    val peakColor = Color(0xFFFFF59D)

    Canvas(modifier = modifier) {
        val h = size.height
        val columnWidth = 56.dp.toPx()
        val gap = 4.dp.toPx()
        val barWidth = 18.dp.toPx()
        val topPad = 2.dp.toPx()
        val usableHeight = (h - topPad * 2f).coerceAtLeast(1f)

        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
            val y = h * fraction
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
            val value = bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            val peak = peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            val centerX = i * (columnWidth + gap) + columnWidth / 2f
            val left = centerX - barWidth / 2f
            val barHeight = value * usableHeight
            if (barHeight > 1f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(highColor, midColor, lowColor),
                        startY = 0f,
                        endY = h
                    ),
                    topLeft = Offset(left, h - topPad - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(minOf(barWidth / 3f, 2.dp.toPx()))
                )
            }
            if (peak > 0.01f) {
                val peakY = h - topPad - peak * usableHeight
                drawLine(
                    color = peakColor,
                    start = Offset(left, peakY),
                    end = Offset(left + barWidth, peakY),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun ProfileSection(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var selectedProfileName by remember { mutableStateOf<String?>(null) }
    var profileMenuExpanded by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val snapshot = viewModel.profiles.map {
                StoredEqProfile(
                    name = it.name,
                    values = it.values.toMutableList(),
                    limiterEnabled = it.limiterEnabled,
                    limiterThreshold = it.limiterThreshold,
                    limiterAttackTime = it.limiterAttackTime,
                    limiterReleaseTime = it.limiterReleaseTime,
                    limiterRatio = it.limiterRatio,
                    limiterPostGain = it.limiterPostGain,
                    limiterAutoGain = it.limiterAutoGain,
                    noiseGateEnabled = it.noiseGateEnabled,
                    noiseGateThreshold = it.noiseGateThreshold,
                    noiseGateCutoffFrequency = it.noiseGateCutoffFrequency,
                    noiseGateAttackTime = it.noiseGateAttackTime,
                    noiseGateReleaseTime = it.noiseGateReleaseTime,
                    noiseGateHoldTime = it.noiseGateHoldTime,
                    noiseGateRatio = it.noiseGateRatio,
                    noiseGateKneeWidth = it.noiseGateKneeWidth,
                    noiseGateExpanderThreshold = it.noiseGateExpanderThreshold,
                    noiseGateExpanderRatio = it.noiseGateExpanderRatio,
                    noiseGatePreGain = it.noiseGatePreGain,
                    noiseGatePostGain = it.noiseGatePostGain
                )
            }
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val payload = buildProfilesExportJson(snapshot)
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(payload.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output file")
                    }
                }
                if (result.isSuccess) {
                    viewModel.reportProfileMessage("Exported ${snapshot.size} profiles")
                } else {
                    viewModel.reportProfileMessage(
                        "Export failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                    )
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            ?: error("Unable to open input file")
                        parseProfilesImportJson(raw)
                    }
                }
                if (result.isSuccess) {
                    viewModel.importProfiles(result.getOrThrow())
                } else {
                    viewModel.reportProfileMessage(
                        "Import failed: ${result.exceptionOrNull()?.message ?: "invalid file"}"
                    )
                }
            }
        }
    }
    val active = viewModel.activeProfileName
    val activeLabel = when {
        active == null -> "Active profile: None"
        viewModel.profileModified -> "Active profile: $active (modified)"
        else -> "Active profile: $active"
    }
    val profileList = viewModel.profiles
    val selectedProfile = profileList.firstOrNull {
        selectedProfileName != null && it.name.equals(selectedProfileName, true)
    } ?: profileList.firstOrNull {
        active != null && it.name.equals(active, true)
    } ?: profileList.firstOrNull()
    LaunchedEffect(profileList.map { it.name }, active, selectedProfileName) {
        if (selectedProfileName != null &&
            profileList.none { it.name.equals(selectedProfileName, true) }
        ) {
            selectedProfileName = null
        }
    }
    fun profileDisplayLabel(profile: StoredEqProfile): String {
        val isFlat = profile.name.equals("Flat", true)
        val isActive = active?.equals(profile.name, true) == true
        return buildString {
            if (isActive) append("● ")
            append(profile.name)
            if (isFlat) append(" · Built-in")
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Profiles", style = MaterialTheme.typography.titleMedium)
                    Text(activeLabel, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    if (expanded) "Close" else "Open",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp
                )
            }
            if (expanded) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Profile name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.saveProfile(nameInput) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Profile")
                    }
                    OutlinedButton(
                        onClick = { viewModel.updateActiveProfile() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Update Active")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("ai-equalizer-profiles.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("application/json", "text/plain", "text/*")
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Import JSON")
                    }
                }
                if (viewModel.profileMessage.isNotBlank()) {
                    Text(
                        viewModel.profileMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { profileMenuExpanded = true },
                        enabled = profileList.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Profile", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    selectedProfile?.let { profileDisplayLabel(it) }
                                        ?: "No profiles",
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                            Text("▾", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    DropdownMenu(
                        expanded = profileMenuExpanded && profileList.isNotEmpty(),
                        onDismissRequest = { profileMenuExpanded = false }
                    ) {
                        profileList.forEach { profile ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        profileDisplayLabel(profile),
                                        maxLines = 1
                                    )
                                },
                                onClick = {
                                    selectedProfileName = profile.name
                                    profileMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                selectedProfile?.let { profile ->
                    val isFlat = profile.name.equals("Flat", true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = { viewModel.loadProfile(profile) }) {
                            Text("Load")
                        }
                        if (isFlat) {
                            Text("Built-in", style = MaterialTheme.typography.bodySmall)
                        } else {
                            TextButton(onClick = { viewModel.updateProfileWithCurrent(profile) }) {
                                Text("Update")
                            }
                            TextButton(onClick = { viewModel.deleteProfile(profile) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class LimiterParam {
    THRESHOLD,
    ATTACK,
    RELEASE,
    RATIO,
    POST_GAIN
}

@Composable
private fun LimiterSection(viewModel: MainViewModel) {
    var dialogParam by remember { mutableStateOf<LimiterParam?>(null) }
    val effectivePostGain = if (viewModel.limiterAutoGain) {
        viewModel.effectiveLimiterPostGain()
    } else {
        viewModel.limiterPostGain
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Limiter", style = MaterialTheme.typography.titleMedium)
                    Text("DynamicsProcessing limiter stage", style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = viewModel.limiterEnabled,
                    onCheckedChange = { viewModel.updateLimiterEnabled(it) }
                )
            }
            Text(
                "Tap a value chip to type it manually; sliders remain available.",
                style = MaterialTheme.typography.bodySmall
            )
            LimiterSlider(
                label = "Threshold: ${String.format(Locale.US, "%.1f", viewModel.limiterThreshold)} dB",
                value = viewModel.limiterThreshold,
                range = AudioProcessingManager.LIMITER_MIN_THRESHOLD..AudioProcessingManager.LIMITER_MAX_THRESHOLD,
                onLabelClick = { dialogParam = LimiterParam.THRESHOLD },
                onChange = { viewModel.updateLimiterThreshold(it) }
            )
            LimiterSlider(
                label = "Attack: ${String.format(Locale.US, "%.1f", viewModel.limiterAttackTime)} ms",
                value = viewModel.limiterAttackTime,
                range = AudioProcessingManager.LIMITER_MIN_ATTACK..AudioProcessingManager.LIMITER_MAX_ATTACK,
                onLabelClick = { dialogParam = LimiterParam.ATTACK },
                onChange = { viewModel.updateLimiterAttackTime(it) }
            )
            LimiterSlider(
                label = "Release: ${String.format(Locale.US, "%.0f", viewModel.limiterReleaseTime)} ms",
                value = viewModel.limiterReleaseTime,
                range = AudioProcessingManager.LIMITER_MIN_RELEASE..AudioProcessingManager.LIMITER_MAX_RELEASE,
                onLabelClick = { dialogParam = LimiterParam.RELEASE },
                onChange = { viewModel.updateLimiterReleaseTime(it) }
            )
            LimiterSlider(
                label = "Ratio: ${String.format(Locale.US, "%.1f", viewModel.limiterRatio)} : 1",
                value = viewModel.limiterRatio,
                range = AudioProcessingManager.LIMITER_MIN_RATIO..AudioProcessingManager.LIMITER_MAX_RATIO,
                onLabelClick = { dialogParam = LimiterParam.RATIO },
                onChange = { viewModel.updateLimiterRatio(it) }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-gain", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Computes post-gain from threshold and ratio",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = viewModel.limiterAutoGain,
                    onCheckedChange = { viewModel.updateLimiterAutoGain(it) }
                )
            }
            LimiterSlider(
                label = "Post Gain: ${String.format(Locale.US, "%+.1f", effectivePostGain)} dB" +
                    if (viewModel.limiterAutoGain) " (auto)" else "",
                value = effectivePostGain,
                range = AudioProcessingManager.LIMITER_MIN_POST_GAIN..AudioProcessingManager.LIMITER_MAX_POST_GAIN,
                enabled = !viewModel.limiterAutoGain,
                onLabelClick = { dialogParam = LimiterParam.POST_GAIN },
                onChange = { viewModel.updateLimiterPostGain(it) }
            )
        }
    }

    when (dialogParam) {
        LimiterParam.THRESHOLD -> ManualNumberDialog(
            dialogKey = "limiter_threshold",
            title = "Threshold",
            fieldLabel = "Threshold (dB)",
            currentValue = viewModel.limiterThreshold,
            min = AudioProcessingManager.LIMITER_MIN_THRESHOLD,
            max = AudioProcessingManager.LIMITER_MAX_THRESHOLD,
            unit = "dB",
            steps = listOf("-1" to -1f, "-0.1" to -0.1f, "+0.1" to 0.1f, "+1" to 1f),
            onDismiss = { dialogParam = null },
            onApply = {
                viewModel.updateLimiterThreshold(it)
                dialogParam = null
            }
        )
        LimiterParam.ATTACK -> ManualNumberDialog(
            dialogKey = "limiter_attack",
            title = "Attack",
            fieldLabel = "Attack (ms)",
            currentValue = viewModel.limiterAttackTime,
            min = AudioProcessingManager.LIMITER_MIN_ATTACK,
            max = AudioProcessingManager.LIMITER_MAX_ATTACK,
            unit = "ms",
            steps = listOf("-1" to -1f, "-0.1" to -0.1f, "+0.1" to 0.1f, "+1" to 1f),
            onDismiss = { dialogParam = null },
            onApply = {
                viewModel.updateLimiterAttackTime(it)
                dialogParam = null
            }
        )
        LimiterParam.RELEASE -> ManualNumberDialog(
            dialogKey = "limiter_release",
            title = "Release",
            fieldLabel = "Release (ms)",
            currentValue = viewModel.limiterReleaseTime,
            min = AudioProcessingManager.LIMITER_MIN_RELEASE,
            max = AudioProcessingManager.LIMITER_MAX_RELEASE,
            unit = "ms",
            steps = listOf("-100" to -100f, "-10" to -10f, "+10" to 10f, "+100" to 100f),
            onDismiss = { dialogParam = null },
            onApply = {
                viewModel.updateLimiterReleaseTime(it)
                dialogParam = null
            }
        )
        LimiterParam.RATIO -> ManualNumberDialog(
            dialogKey = "limiter_ratio",
            title = "Ratio",
            fieldLabel = "Ratio",
            currentValue = viewModel.limiterRatio,
            min = AudioProcessingManager.LIMITER_MIN_RATIO,
            max = AudioProcessingManager.LIMITER_MAX_RATIO,
            unit = ": 1",
            steps = listOf("-1" to -1f, "-0.1" to -0.1f, "+0.1" to 0.1f, "+1" to 1f),
            onDismiss = { dialogParam = null },
            onApply = {
                viewModel.updateLimiterRatio(it)
                dialogParam = null
            }
        )
        LimiterParam.POST_GAIN -> ManualNumberDialog(
            dialogKey = "limiter_post_gain",
            title = "Post Gain",
            fieldLabel = "Post Gain (dB)",
            currentValue = effectivePostGain,
            min = AudioProcessingManager.LIMITER_MIN_POST_GAIN,
            max = AudioProcessingManager.LIMITER_MAX_POST_GAIN,
            unit = "dB",
            steps = listOf("-1" to -1f, "-0.1" to -0.1f, "+0.1" to 0.1f, "+1" to 1f),
            note = if (viewModel.limiterAutoGain) {
                "Auto-gain is ON: current ${String.format(Locale.US, "%+.1f", effectivePostGain)} dB is computed from threshold and ratio. Applying a manual value turns Auto-gain OFF."
            } else {
                "Manual post-gain mode."
            },
            onDismiss = { dialogParam = null },
            onApply = { value ->
                if (viewModel.limiterAutoGain) {
                    viewModel.updateLimiterAutoGain(false)
                }
                viewModel.updateLimiterPostGain(value)
                dialogParam = null
            }
        )
        null -> Unit
    }
}


private enum class NoiseGateParam {
    THRESHOLD,
    CUTOFF_FREQUENCY,
    ATTACK,
    RELEASE,
    HOLD_TIME,
    RATIO,
    KNEE_WIDTH,
    EXPANDER_THRESHOLD,
    EXPANDER_RATIO,
    PRE_GAIN,
    POST_GAIN
}

private data class NoiseGateControl(
    val param: NoiseGateParam,
    val title: String,
    val fieldLabel: String,
    val label: String,
    val value: Float,
    val min: Float,
    val max: Float,
    val unit: String,
    val steps: List<Pair<String, Float>>,
    val note: String? = null,
    val onChange: (Float) -> Unit
)

@Composable
private fun NoiseGateSection(viewModel: MainViewModel) {
    var dialogParam by remember { mutableStateOf<NoiseGateParam?>(null) }
    val controls = listOf(
        NoiseGateControl(
            param = NoiseGateParam.THRESHOLD,
            title = "Threshold",
            fieldLabel = "Threshold (dB)",
            label = "Threshold: ${String.format(Locale.US, "%.1f", viewModel.noiseGateThreshold)} dB",
            value = viewModel.noiseGateThreshold,
            min = AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
            max = AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD,
            unit = "dB",
            steps = listOf("-10" to -10f, "-1" to -1f, "+1" to 1f, "+10" to 10f),
            onChange = { viewModel.updateNoiseGateThreshold(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.CUTOFF_FREQUENCY,
            title = "Cutoff Frequency",
            fieldLabel = "Cutoff Frequency (Hz)",
            label = "Cutoff Frequency: " +
                "${String.format(Locale.US, "%.1f", viewModel.noiseGateCutoffFrequency)} Hz",
            value = viewModel.noiseGateCutoffFrequency,
            min = AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
            max = AudioProcessingManager.NOISE_GATE_MAX_CUTOFF,
            unit = "Hz",
            steps = listOf("-1000" to -1000f, "-100" to -100f, "+100" to 100f, "+1000" to 1000f),
            note = "Cutoff Frequency is the upper limit of the MBC band. " +
                "Use 20000 Hz for full-range processing.",
            onChange = { viewModel.updateNoiseGateCutoffFrequency(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.ATTACK,
            title = "Attack",
            fieldLabel = "Attack (ms)",
            label = "Attack: ${String.format(Locale.US, "%.1f", viewModel.noiseGateAttackTime)} ms",
            value = viewModel.noiseGateAttackTime,
            min = AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
            max = AudioProcessingManager.NOISE_GATE_MAX_ATTACK,
            unit = "ms",
            steps = listOf("-10" to -10f, "-1" to -1f, "+1" to 1f, "+10" to 10f),
            onChange = { viewModel.updateNoiseGateAttackTime(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.RELEASE,
            title = "Release",
            fieldLabel = "Release (ms)",
            label = "Release: ${String.format(Locale.US, "%.1f", viewModel.noiseGateReleaseTime)} ms",
            value = viewModel.noiseGateReleaseTime,
            min = AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
            max = AudioProcessingManager.NOISE_GATE_MAX_RELEASE,
            unit = "ms",
            steps = listOf("-100" to -100f, "-10" to -10f, "+10" to 10f, "+100" to 100f),
            onChange = { viewModel.updateNoiseGateReleaseTime(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.HOLD_TIME,
            title = "Hold Time",
            fieldLabel = "Hold Time (ms)",
            label = "Hold Time: ${String.format(Locale.US, "%.1f", viewModel.noiseGateHoldTime)} ms",
            value = viewModel.noiseGateHoldTime,
            min = AudioProcessingManager.NOISE_GATE_MIN_HOLD,
            max = AudioProcessingManager.NOISE_GATE_MAX_HOLD,
            unit = "ms",
            steps = listOf("-100" to -100f, "-10" to -10f, "+10" to 10f, "+100" to 100f),
            note = "Hold Time is saved in settings and profiles. Android " +
                "DynamicsProcessing MbcBand has no hold parameter, so it is not sent to DSP.",
            onChange = { viewModel.updateNoiseGateHoldTime(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.RATIO,
            title = "Ratio",
            fieldLabel = "Ratio",
            label = "Ratio: ${String.format(Locale.US, "%.1f", viewModel.noiseGateRatio)}:1",
            value = viewModel.noiseGateRatio,
            min = AudioProcessingManager.NOISE_GATE_MIN_RATIO,
            max = AudioProcessingManager.NOISE_GATE_MAX_RATIO,
            unit = ":1",
            steps = listOf("-10" to -10f, "-1" to -1f, "+1" to 1f, "+10" to 10f),
            onChange = { viewModel.updateNoiseGateRatio(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.KNEE_WIDTH,
            title = "Knee Width",
            fieldLabel = "Knee Width (dB)",
            label = "Knee Width: ${String.format(Locale.US, "%.1f", viewModel.noiseGateKneeWidth)} dB",
            value = viewModel.noiseGateKneeWidth,
            min = AudioProcessingManager.NOISE_GATE_MIN_KNEE,
            max = AudioProcessingManager.NOISE_GATE_MAX_KNEE,
            unit = "dB",
            steps = listOf("-10" to -10f, "-1" to -1f, "+1" to 1f, "+10" to 10f),
            onChange = { viewModel.updateNoiseGateKneeWidth(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.EXPANDER_THRESHOLD,
            title = "Expander Threshold",
            fieldLabel = "Expander Threshold (dB)",
            label = "Expander Threshold: " +
                "${String.format(Locale.US, "%.1f", viewModel.noiseGateExpanderThreshold)} dB",
            value = viewModel.noiseGateExpanderThreshold,
            min = AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
            max = AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD,
            unit = "dB",
            steps = listOf("-10" to -10f, "-1" to -1f, "+1" to 1f, "+10" to 10f),
            onChange = { viewModel.updateNoiseGateExpanderThreshold(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.EXPANDER_RATIO,
            title = "Expander Ratio",
            fieldLabel = "Expander Ratio",
            label = "Expander Ratio: " +
                String.format(Locale.US, "%.2f", viewModel.noiseGateExpanderRatio),
            value = viewModel.noiseGateExpanderRatio,
            min = AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
            max = AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO,
            unit = "",
            steps = listOf("-0.1" to -0.1f, "-0.05" to -0.05f, "+0.05" to 0.05f, "+0.1" to 0.1f),
            onChange = { viewModel.updateNoiseGateExpanderRatio(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.PRE_GAIN,
            title = "Pre Gain",
            fieldLabel = "Pre Gain (dB)",
            label = "Pre Gain: ${String.format(Locale.US, "%+.1f", viewModel.noiseGatePreGain)} dB",
            value = viewModel.noiseGatePreGain,
            min = AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
            max = AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN,
            unit = "dB",
            steps = listOf("-1" to -1f, "-0.1" to -0.1f, "+0.1" to 0.1f, "+1" to 1f),
            onChange = { viewModel.updateNoiseGatePreGain(it) }
        ),
        NoiseGateControl(
            param = NoiseGateParam.POST_GAIN,
            title = "Post Gain",
            fieldLabel = "Post Gain (dB)",
            label = "Post Gain: ${String.format(Locale.US, "%+.1f", viewModel.noiseGatePostGain)} dB",
            value = viewModel.noiseGatePostGain,
            min = AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
            max = AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN,
            unit = "dB",
            steps = listOf("-1" to -1f, "-0.1" to -0.1f, "+0.1" to 0.1f, "+1" to 1f),
            onChange = { viewModel.updateNoiseGatePostGain(it) }
        )
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Noise Gate", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "DynamicsProcessing MBC noise gate stage",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = viewModel.noiseGateEnabled,
                    onCheckedChange = { viewModel.updateNoiseGateEnabled(it) }
                )
            }
            Text(
                "Noise Gate increases dynamic range by attenuating signals below " +
                    "the threshold. Useful for reducing low-level noise and increasing clarity.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Tap a value chip to type it manually; sliders remain available. " +
                    "Cutoff Frequency is the MBC band upper limit; use 20000 Hz for full range. " +
                    "Hold Time is saved in profiles, but Android DynamicsProcessing has no " +
                    "hold parameter.",
                style = MaterialTheme.typography.bodySmall
            )
            controls.forEach { control ->
                LimiterSlider(
                    label = control.label,
                    value = control.value,
                    range = control.min..control.max,
                    onLabelClick = { dialogParam = control.param },
                    onChange = control.onChange
                )
            }
        }
    }

    val dialogControl = controls.firstOrNull { it.param == dialogParam }
    if (dialogControl != null) {
        ManualNumberDialog(
            dialogKey = "noise_gate_${dialogControl.param.name.lowercase()}",
            title = dialogControl.title,
            fieldLabel = dialogControl.fieldLabel,
            currentValue = dialogControl.value,
            min = dialogControl.min,
            max = dialogControl.max,
            unit = dialogControl.unit,
            steps = dialogControl.steps,
            note = dialogControl.note,
            onDismiss = { dialogParam = null },
            onApply = { value ->
                dialogControl.onChange(value)
                dialogParam = null
            }
        )
    }
}

@Composable
private fun LimiterSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onLabelClick: (() -> Unit)? = null,
    onChange: (Float) -> Unit
) {
    Column {
        if (onLabelClick != null) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.clickable { onLabelClick?.invoke() }
            ) {
                Text(
                    label,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
        } else {
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled
        )
    }
}

@Composable
private fun ManualNumberDialog(
    dialogKey: String,
    title: String,
    fieldLabel: String,
    currentValue: Float,
    min: Float,
    max: Float,
    unit: String,
    steps: List<Pair<String, Float>>,
    note: String? = null,
    onDismiss: () -> Unit,
    onApply: (Float) -> Unit
) {
    var input by remember(dialogKey) { mutableStateOf(formatDecimalInput(currentValue)) }
    var error by remember(dialogKey) { mutableStateOf<String?>(null) }
    val rangeText = "${formatBound(min)} .. ${formatBound(max)}" + if (unit.isNotBlank()) " $unit" else ""

    fun validate(): Float? {
        val parsed = parseDecimalInput(input)
        if (parsed == null) {
            error = "Enter a valid number (e.g. 0 or -3,5)"
            return null
        }
        if (parsed < min || parsed > max) {
            error = "Value must be between ${formatBound(min)} and ${formatBound(max)}" +
                if (unit.isNotBlank()) " $unit" else ""
            return null
        }
        error = null
        return parsed
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!note.isNullOrBlank()) {
                    Text(note, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        error = null
                    },
                    label = { Text(fieldLabel) },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    steps.forEach { (label, step) ->
                        OutlinedButton(
                            onClick = {
                                val base = parseDecimalInput(input) ?: currentValue
                                val next = (base + step).coerceIn(min, max)
                                input = formatDecimalInput(next)
                                error = null
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
                Text("Range: $rangeText", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = validate()
                if (value != null) onApply(value)
            }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ManualGainDialog(
    index: Int,
    currentGain: Float,
    onDismiss: () -> Unit,
    onApply: (Float) -> Unit
) {
    val frequency = AudioProcessingManager.FREQUENCIES.getOrElse(index) { 1000f }
    var input by remember(index) { mutableStateOf(formatGainInput(currentGain)) }
    var error by remember(index) { mutableStateOf<String?>(null) }

    fun validateInput(): Float? {
        val parsed = parseGainInput(input)
        if (parsed == null) {
            error = "Enter a valid number (e.g. +12.5 or -3,5)"
            return null
        }
        if (parsed < AudioProcessingManager.MIN_GAIN || parsed > AudioProcessingManager.MAX_GAIN) {
            error = "Value must be between -48 and +48 dB"
            return null
        }
        error = null
        return parsed
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manual Gain") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Band ${index + 1} • ${formatExactFrequency(frequency)}",
                    fontWeight = FontWeight.Medium
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        error = null
                    },
                    label = { Text("Gain (dB)") },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "-1" to -1f,
                        "-0.1" to -0.1f,
                        "+0.1" to 0.1f,
                        "+1" to 1f
                    ).forEach { (label, step) ->
                        OutlinedButton(
                            onClick = {
                                val base = parseGainInput(input) ?: currentGain
                                val next = (base + step).coerceIn(
                                    AudioProcessingManager.MIN_GAIN,
                                    AudioProcessingManager.MAX_GAIN
                                )
                                input = formatGainInput(next)
                                error = null
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
                Text(
                    "Accepted: signed decimal with dot or comma, range -48 to +48 dB",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = validateInput()
                if (value != null) onApply(value)
            }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}


private fun buildProfilesExportJson(profiles: List<StoredEqProfile>): String {
    val root = JsonObject()
    root.addProperty("app", "AI Equalizer")
    root.addProperty("formatVersion", 1)
    root.addProperty("exportedAt", Instant.now().toString())
    val profileArray = JsonArray()
    profiles.forEach { profile ->
        val obj = JsonObject()
        obj.addProperty("name", profile.name)
        val gains = JsonArray()
        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
            val gain = profile.values.getOrElse(i) { 0f }
                .coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
            gains.add(JsonPrimitive(gain))
        }
        obj.add("gains", gains)
        obj.addProperty("limiterEnabled", profile.limiterEnabled)
        obj.addProperty(
            "limiterThreshold",
            profile.limiterThreshold.coerceIn(
                AudioProcessingManager.LIMITER_MIN_THRESHOLD,
                AudioProcessingManager.LIMITER_MAX_THRESHOLD
            )
        )
        obj.addProperty(
            "limiterAttackTime",
            profile.limiterAttackTime.coerceIn(
                AudioProcessingManager.LIMITER_MIN_ATTACK,
                AudioProcessingManager.LIMITER_MAX_ATTACK
            )
        )
        obj.addProperty(
            "limiterReleaseTime",
            profile.limiterReleaseTime.coerceIn(
                AudioProcessingManager.LIMITER_MIN_RELEASE,
                AudioProcessingManager.LIMITER_MAX_RELEASE
            )
        )
        obj.addProperty(
            "limiterRatio",
            profile.limiterRatio.coerceIn(
                AudioProcessingManager.LIMITER_MIN_RATIO,
                AudioProcessingManager.LIMITER_MAX_RATIO
            )
        )
        obj.addProperty(
            "limiterPostGain",
            profile.limiterPostGain.coerceIn(
                AudioProcessingManager.LIMITER_MIN_POST_GAIN,
                AudioProcessingManager.LIMITER_MAX_POST_GAIN
            )
        )
        obj.addProperty("limiterAutoGain", profile.limiterAutoGain)
        obj.addProperty("noiseGateEnabled", profile.noiseGateEnabled)
        obj.addProperty(
            "noiseGateThreshold",
            profile.noiseGateThreshold.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
                AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD
            )
        )
        obj.addProperty(
            "noiseGateCutoffFrequency",
            profile.noiseGateCutoffFrequency.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
                AudioProcessingManager.NOISE_GATE_MAX_CUTOFF
            )
        )
        obj.addProperty(
            "noiseGateAttackTime",
            profile.noiseGateAttackTime.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
                AudioProcessingManager.NOISE_GATE_MAX_ATTACK
            )
        )
        obj.addProperty(
            "noiseGateReleaseTime",
            profile.noiseGateReleaseTime.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
                AudioProcessingManager.NOISE_GATE_MAX_RELEASE
            )
        )
        obj.addProperty(
            "noiseGateHoldTime",
            profile.noiseGateHoldTime.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_HOLD,
                AudioProcessingManager.NOISE_GATE_MAX_HOLD
            )
        )
        obj.addProperty(
            "noiseGateRatio",
            profile.noiseGateRatio.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_RATIO,
                AudioProcessingManager.NOISE_GATE_MAX_RATIO
            )
        )
        obj.addProperty(
            "noiseGateKneeWidth",
            profile.noiseGateKneeWidth.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_KNEE,
                AudioProcessingManager.NOISE_GATE_MAX_KNEE
            )
        )
        obj.addProperty(
            "noiseGateExpanderThreshold",
            profile.noiseGateExpanderThreshold.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
                AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD
            )
        )
        obj.addProperty(
            "noiseGateExpanderRatio",
            profile.noiseGateExpanderRatio.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
                AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO
            )
        )
        obj.addProperty(
            "noiseGatePreGain",
            profile.noiseGatePreGain.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
                AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN
            )
        )
        obj.addProperty(
            "noiseGatePostGain",
            profile.noiseGatePostGain.coerceIn(
                AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
                AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN
            )
        )
        profileArray.add(obj)
    }
    root.add("profiles", profileArray)
    return GsonBuilder().setPrettyPrinting().create().toJson(root)
}

private fun parseProfilesImportJson(raw: String): List<StoredEqProfile> {
    val root = runCatching { JsonParser.parseString(raw) }
        .getOrElse { throw IllegalArgumentException("Invalid JSON") }
    if (!root.isJsonObject) {
        throw IllegalArgumentException("Invalid JSON: root must be an object")
    }
    val obj = root.asJsonObject
    val appElement = obj.get("app")
    if (appElement == null || !appElement.isJsonPrimitive ||
        !appElement.asJsonPrimitive.isString ||
        !appElement.asString.equals("AI Equalizer", ignoreCase = true)
    ) {
        throw IllegalArgumentException("Not an AI Equalizer profile file")
    }
    val versionElement = obj.get("formatVersion")
    if (versionElement == null || !versionElement.isJsonPrimitive ||
        !versionElement.asJsonPrimitive.isNumber
    ) {
        throw IllegalArgumentException("Missing or invalid formatVersion")
    }
    val version = runCatching { versionElement.asInt }.getOrNull()
        ?: throw IllegalArgumentException("Invalid formatVersion")
    if (version != 1) {
        throw IllegalArgumentException("Unsupported formatVersion $version (expected 1)")
    }
    val profilesElement = obj.get("profiles")
    if (profilesElement == null || !profilesElement.isJsonArray) {
        throw IllegalArgumentException("Missing profiles list")
    }
    val profileArray = profilesElement.asJsonArray
    val result = mutableListOf<StoredEqProfile>()
    for (index in 0 until profileArray.size()) {
        val element = profileArray.get(index)
        if (!element.isJsonObject) {
            throw IllegalArgumentException("Profile #${index + 1} must be an object")
        }
        val profileObj = element.asJsonObject
        val nameElement = profileObj.get("name")
        if (nameElement == null || !nameElement.isJsonPrimitive ||
            !nameElement.asJsonPrimitive.isString ||
            nameElement.asString.trim().isEmpty()
        ) {
            throw IllegalArgumentException("Profile #${index + 1} has an empty or invalid name")
        }
        val name = nameElement.asString.trim()
        val gainsElement = profileObj.get("gains")
        if (gainsElement == null || !gainsElement.isJsonArray) {
            throw IllegalArgumentException("Profile \"$name\" is missing gains array")
        }
        val gainsArray = gainsElement.asJsonArray
        if (gainsArray.size() != AudioProcessingManager.BAND_COUNT) {
            throw IllegalArgumentException(
                "Profile \"$name\" must have exactly ${AudioProcessingManager.BAND_COUNT} gains (found ${gainsArray.size()})"
            )
        }
        val gains = MutableList(AudioProcessingManager.BAND_COUNT) { 0f }
        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
            val gainElement = gainsArray.get(i)
            if (gainElement == null || !gainElement.isJsonPrimitive ||
                !gainElement.asJsonPrimitive.isNumber
            ) {
                throw IllegalArgumentException("Profile \"$name\" gain #${i + 1} is not a number")
            }
            val value = runCatching { gainElement.asDouble }.getOrNull()
                ?: throw IllegalArgumentException("Profile \"$name\" gain #${i + 1} is invalid")
            if (value.isNaN()) {
                throw IllegalArgumentException("Profile \"$name\" gain #${i + 1} is not finite")
            }
            gains[i] = value.coerceIn(
                AudioProcessingManager.MIN_GAIN.toDouble(),
                AudioProcessingManager.MAX_GAIN.toDouble()
            ).toFloat()
        }
        val limiterEnabledElement = profileObj.get("limiterEnabled")
        val limiterEnabled = when {
            limiterEnabledElement == null || limiterEnabledElement.isJsonNull -> false
            limiterEnabledElement.isJsonPrimitive &&
                limiterEnabledElement.asJsonPrimitive.isBoolean ->
                runCatching { limiterEnabledElement.asBoolean }.getOrDefault(false)
            else -> throw IllegalArgumentException(
                "Profile \"$name\" limiterEnabled must be boolean"
            )
        }
        val limiterThreshold = parseOptionalProfileNumber(
            profileObj,
            "limiterThreshold",
            name,
            AudioProcessingManager.LIMITER_DEFAULT_THRESHOLD,
            AudioProcessingManager.LIMITER_MIN_THRESHOLD,
            AudioProcessingManager.LIMITER_MAX_THRESHOLD
        )
        val limiterAttack = parseOptionalProfileNumber(
            profileObj,
            "limiterAttackTime",
            name,
            AudioProcessingManager.LIMITER_DEFAULT_ATTACK,
            AudioProcessingManager.LIMITER_MIN_ATTACK,
            AudioProcessingManager.LIMITER_MAX_ATTACK
        )
        val limiterRelease = parseOptionalProfileNumber(
            profileObj,
            "limiterReleaseTime",
            name,
            AudioProcessingManager.LIMITER_DEFAULT_RELEASE,
            AudioProcessingManager.LIMITER_MIN_RELEASE,
            AudioProcessingManager.LIMITER_MAX_RELEASE
        )
        val limiterRatio = parseOptionalProfileNumber(
            profileObj,
            "limiterRatio",
            name,
            AudioProcessingManager.LIMITER_DEFAULT_RATIO,
            AudioProcessingManager.LIMITER_MIN_RATIO,
            AudioProcessingManager.LIMITER_MAX_RATIO
        )
        val limiterPostGain = parseOptionalProfileNumber(
            profileObj,
            "limiterPostGain",
            name,
            AudioProcessingManager.LIMITER_DEFAULT_POST_GAIN,
            AudioProcessingManager.LIMITER_MIN_POST_GAIN,
            AudioProcessingManager.LIMITER_MAX_POST_GAIN
        )
        val limiterAutoGainElement = profileObj.get("limiterAutoGain")
        val limiterAutoGain = when {
            limiterAutoGainElement == null || limiterAutoGainElement.isJsonNull -> true
            limiterAutoGainElement.isJsonPrimitive &&
                limiterAutoGainElement.asJsonPrimitive.isBoolean ->
                runCatching { limiterAutoGainElement.asBoolean }.getOrDefault(true)
            else -> throw IllegalArgumentException(
                "Profile \"$name\" limiterAutoGain must be boolean"
            )
        }
        val noiseGateEnabled = parseOptionalProfileBoolean(
            profileObj,
            "noiseGateEnabled",
            name,
            false
        )
        val noiseGateThreshold = parseOptionalProfileNumber(
            profileObj,
            "noiseGateThreshold",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_MIN_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_MAX_THRESHOLD
        )
        val noiseGateCutoff = parseOptionalProfileNumber(
            profileObj,
            "noiseGateCutoffFrequency",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_CUTOFF,
            AudioProcessingManager.NOISE_GATE_MIN_CUTOFF,
            AudioProcessingManager.NOISE_GATE_MAX_CUTOFF
        )
        val noiseGateAttack = parseOptionalProfileNumber(
            profileObj,
            "noiseGateAttackTime",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_ATTACK,
            AudioProcessingManager.NOISE_GATE_MIN_ATTACK,
            AudioProcessingManager.NOISE_GATE_MAX_ATTACK
        )
        val noiseGateRelease = parseOptionalProfileNumber(
            profileObj,
            "noiseGateReleaseTime",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_RELEASE,
            AudioProcessingManager.NOISE_GATE_MIN_RELEASE,
            AudioProcessingManager.NOISE_GATE_MAX_RELEASE
        )
        val noiseGateHold = parseOptionalProfileNumber(
            profileObj,
            "noiseGateHoldTime",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_HOLD,
            AudioProcessingManager.NOISE_GATE_MIN_HOLD,
            AudioProcessingManager.NOISE_GATE_MAX_HOLD
        )
        val noiseGateRatio = parseOptionalProfileNumber(
            profileObj,
            "noiseGateRatio",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_RATIO,
            AudioProcessingManager.NOISE_GATE_MIN_RATIO,
            AudioProcessingManager.NOISE_GATE_MAX_RATIO
        )
        val noiseGateKnee = parseOptionalProfileNumber(
            profileObj,
            "noiseGateKneeWidth",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_KNEE,
            AudioProcessingManager.NOISE_GATE_MIN_KNEE,
            AudioProcessingManager.NOISE_GATE_MAX_KNEE
        )
        val noiseGateExpanderThreshold = parseOptionalProfileNumber(
            profileObj,
            "noiseGateExpanderThreshold",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_THRESHOLD,
            AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_THRESHOLD
        )
        val noiseGateExpanderRatio = parseOptionalProfileNumber(
            profileObj,
            "noiseGateExpanderRatio",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_EXPANDER_RATIO,
            AudioProcessingManager.NOISE_GATE_MIN_EXPANDER_RATIO,
            AudioProcessingManager.NOISE_GATE_MAX_EXPANDER_RATIO
        )
        val noiseGatePreGain = parseOptionalProfileNumber(
            profileObj,
            "noiseGatePreGain",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_PRE_GAIN,
            AudioProcessingManager.NOISE_GATE_MIN_PRE_GAIN,
            AudioProcessingManager.NOISE_GATE_MAX_PRE_GAIN
        )
        val noiseGatePostGain = parseOptionalProfileNumber(
            profileObj,
            "noiseGatePostGain",
            name,
            AudioProcessingManager.NOISE_GATE_DEFAULT_POST_GAIN,
            AudioProcessingManager.NOISE_GATE_MIN_POST_GAIN,
            AudioProcessingManager.NOISE_GATE_MAX_POST_GAIN
        )
        result.add(
            StoredEqProfile(
                name = name,
                values = gains,
                limiterEnabled = limiterEnabled,
                limiterThreshold = limiterThreshold,
                limiterAttackTime = limiterAttack,
                limiterReleaseTime = limiterRelease,
                limiterRatio = limiterRatio,
                limiterPostGain = limiterPostGain,
                limiterAutoGain = limiterAutoGain,
                noiseGateEnabled = noiseGateEnabled,
                noiseGateThreshold = noiseGateThreshold,
                noiseGateCutoffFrequency = noiseGateCutoff,
                noiseGateAttackTime = noiseGateAttack,
                noiseGateReleaseTime = noiseGateRelease,
                noiseGateHoldTime = noiseGateHold,
                noiseGateRatio = noiseGateRatio,
                noiseGateKneeWidth = noiseGateKnee,
                noiseGateExpanderThreshold = noiseGateExpanderThreshold,
                noiseGateExpanderRatio = noiseGateExpanderRatio,
                noiseGatePreGain = noiseGatePreGain,
                noiseGatePostGain = noiseGatePostGain
            )
        )
    }
    if (result.isEmpty()) {
        throw IllegalArgumentException("No profiles found in file")
    }
    return result
}

private fun parseOptionalProfileBoolean(
    profileObj: JsonObject,
    key: String,
    profileName: String,
    defaultValue: Boolean
): Boolean {
    val element = profileObj.get(key)
    if (element == null || element.isJsonNull) return defaultValue
    if (!element.isJsonPrimitive || !element.asJsonPrimitive.isBoolean) {
        throw IllegalArgumentException("Profile \"$profileName\" $key must be boolean")
    }
    return runCatching { element.asBoolean }.getOrDefault(defaultValue)
}

private fun parseOptionalProfileNumber(
    profileObj: JsonObject,
    key: String,
    profileName: String,
    defaultValue: Float,
    min: Float,
    max: Float
): Float {
    val element = profileObj.get(key)
    if (element == null || element.isJsonNull) return defaultValue
    if (!element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) {
        throw IllegalArgumentException("Profile \"$profileName\" $key must be a number")
    }
    val value = runCatching { element.asDouble }.getOrNull()
        ?: throw IllegalArgumentException("Profile \"$profileName\" $key is invalid")
    if (value.isNaN()) {
        throw IllegalArgumentException("Profile \"$profileName\" $key is not finite")
    }
    return value.coerceIn(min.toDouble(), max.toDouble()).toFloat()
}

private fun parseDecimalInput(raw: String): Float? {
    val normalized = raw.trim().replace(',', '.')
    if (normalized.isEmpty()) return null
    val value = normalized.toFloatOrNull() ?: return null
    return if (value.isFinite()) value else null
}

private fun formatDecimalInput(value: Float): String {
    if (!value.isFinite()) return "0"
    val formatted = String.format(Locale.US, "%.3f", value)
        .trimEnd('0')
        .trimEnd('.')
    return if (formatted.isEmpty() || formatted == "-0") "0" else formatted
}

private fun formatBound(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

private fun parseGainInput(raw: String): Float? {
    val normalized = raw.trim().replace(',', '.')
    if (normalized.isEmpty()) return null
    val value = normalized.toFloatOrNull() ?: return null
    return if (value.isFinite()) value else null
}

private fun formatGainInput(value: Float): String {
    if (abs(value) < 0.0005f) return "0"
    return String.format(Locale.US, "%.1f", value)
}

private fun formatExactFrequency(freq: Float): String =
    if (freq == freq.toInt().toFloat()) "${freq.toInt()} Hz" else "$freq Hz"

private fun statusText(status: DspStatus): String {
    val state = when {
        status.failed -> "FAILED"
        status.active -> "ACTIVE"
        else -> "INACTIVE"
    }
    val frameInfo = if (status.active && status.frameDurationMs > 0) {
        val requested = if (status.requestedFrameDurationMs > 0 &&
            status.requestedFrameDurationMs != status.frameDurationMs
        ) {
            " (requested ${status.requestedFrameDurationMs} ms)"
        } else {
            ""
        }
        val fallback = if (status.frameFallbackUsed) " [fallback]" else ""
        " | Frame ${status.frameDurationMs} ms$requested$fallback"
    } else {
        ""
    }
    val detail = when {
        status.failed && status.message.isNotBlank() -> " - ${status.message}"
        status.active && status.message.isNotBlank() &&
            !status.message.equals("Active", ignoreCase = true) -> " - ${status.message}"
        else -> ""
    }
    return "DSP: $state | Session ${status.sessionId}$frameInfo$detail"
}

private fun statusColor(status: DspStatus): Color = when {
    status.failed -> Color(0xFFFF5252)
    status.active -> Color(0xFF69F0AE)
    else -> Color(0xFFB0BEC5)
}

private fun formatFrequency(freq: Float): String {
    if (freq >= 1000f) {
        val k = freq / 1000f
        return if (k == k.toInt().toFloat()) {
            "${k.toInt()}k"
        } else {
            String.format(Locale.US, "%.2f", k).trimEnd('0').trimEnd('.') + "k"
        }
    }
    return if (freq == freq.toInt().toFloat()) {
        freq.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", freq)
    }
}
