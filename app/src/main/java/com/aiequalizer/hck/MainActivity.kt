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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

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

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "31 Band Graphic EQ",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { viewModel.resetGains() }) {
                Text("Reset")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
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

        SpectrumSection(viewModel = viewModel, bands = spectrum)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .horizontalScroll(rememberScrollState()),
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
                    Text(
                        text = String.format(Locale.US, "%+.1f", gain),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    VerticalFader(
                        value = gain,
                        onValueChange = { viewModel.updateBandGain(i, it) },
                        modifier = Modifier
                            .weight(1f)
                            .width(46.dp)
                    )
                    Text(
                        text = formatFrequency(AudioProcessingManager.FREQUENCIES[i]),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }

        ProfileSection(viewModel)

        LimiterSection(viewModel)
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
private fun SpectrumSection(viewModel: MainViewModel, bands: List<Float>) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onRecordAudioPermissionResult(granted)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        SpectrumBars(
            bands = bands,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        )
    }
}

@Composable
private fun SpectrumBars(bands: List<Float>, modifier: Modifier = Modifier) {
    val barColor = Color(0xFF4FD1C5)
    val baseColor = Color(0xFF2C3945)

    Canvas(modifier = modifier) {
        if (bands.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val count = bands.size
        val gap = 4.dp.toPx()
        val barWidth = ((w - gap * (count - 1)) / count).coerceAtLeast(1f)

        drawLine(
            color = baseColor,
            start = Offset(0f, h),
            end = Offset(w, h),
            strokeWidth = 1.5.dp.toPx()
        )

        bands.forEachIndexed { index, value ->
            val x = index * (barWidth + gap)
            val barHeight = (value.coerceIn(0f, 1f) * (h - 4.dp.toPx()))
                .coerceAtLeast(1.5.dp.toPx())
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, h - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(minOf(barWidth / 2f, 3.dp.toPx()))
            )
        }
    }
}

@Composable
private fun ProfileSection(viewModel: MainViewModel) {
    var nameInput by remember { mutableStateOf("") }
    val active = viewModel.activeProfileName
    val activeLabel = when {
        active == null -> "Active profile: None"
        viewModel.profileModified -> "Active profile: $active (modified)"
        else -> "Active profile: $active"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Profiles", style = MaterialTheme.typography.titleMedium)
        Text(activeLabel, style = MaterialTheme.typography.bodySmall)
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
        if (viewModel.profileMessage.isNotBlank()) {
            Text(
                viewModel.profileMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        viewModel.profiles.forEach { profile ->
            val isFlat = profile.name.equals("Flat", true)
            val isActive = active?.equals(profile.name, true) == true
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = if (isActive) "● ${profile.name}" else profile.name,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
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

@Composable
private fun LimiterSection(viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            "Threshold: ${String.format(Locale.US, "%.1f", viewModel.limiterThreshold)} dB",
            style = MaterialTheme.typography.bodySmall
        )
        Slider(
            value = viewModel.limiterThreshold,
            onValueChange = { viewModel.updateLimiterThreshold(it) },
            valueRange = -30f..0f
        )
    }
}

private fun statusText(status: DspStatus): String {
    val state = when {
        status.failed -> "FAILED"
        status.active -> "ACTIVE"
        else -> "INACTIVE"
    }
    val detail = if (status.failed && status.message.isNotBlank()) " - ${status.message}" else ""
    return "DSP: $state | Session ${status.sessionId}$detail"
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
