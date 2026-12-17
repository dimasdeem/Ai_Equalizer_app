package com.arshilgenius.aiequilizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    override fun onPause() {
        super.onPause()
        viewModel.saveToPrefs()
    }
}

@Composable
private fun EqualizerScreen(viewModel: MainViewModel) {
    val gains = viewModel.gains.toList()
    val status = AudioProcessingManager.dspStatus

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Equalizer 31 Band", style = MaterialTheme.typography.titleLarge)
                Text(
                    "DynamicsProcessing pre-EQ • 31 bands • -15 dB to +15 dB",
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

        EqualizerGraph(
            gains = gains,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (i in 0 until AudioProcessingManager.BAND_COUNT) {
                val gain = gains.getOrElse(i) { 0f }
                Column(
                    modifier = Modifier
                        .width(50.dp)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = String.format(Locale.US, "%+.1f", gain),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Slider(
                            value = gain,
                            onValueChange = { viewModel.updateBandGain(i, it) },
                            valueRange = AudioProcessingManager.MIN_GAIN..AudioProcessingManager.MAX_GAIN,
                            modifier = Modifier
                                .rotate(-90f)
                                .width(180.dp)
                        )
                    }
                    Text(
                        text = formatFrequency(AudioProcessingManager.FREQUENCIES[i]),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerGraph(gains: List<Float>, modifier: Modifier = Modifier) {
    val curveColor = Color(0xFF4FD1C5)
    val zeroColor = Color(0xFF546E7A)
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
            strokeWidth = 1.dp.toPx()
        )

        if (gains.isEmpty()) return@Canvas

        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val usableH = (h - padY * 2f).coerceAtLeast(1f)

        fun xFor(index: Int): Float =
            padX + if (gains.size > 1) usableW * index / (gains.size - 1) else usableW / 2f

        fun yFor(gain: Float): Float =
            midY - (gain.coerceIn(-15f, 15f) / 15f) * (usableH / 2f)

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
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        gains.forEachIndexed { index, gain ->
            drawCircle(
                color = pointColor,
                radius = 2.5.dp.toPx(),
                center = Offset(xFor(index), yFor(gain))
            )
        }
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
