package com.arshilgenius.aiequilizer

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = PreferenceManager.getInstance(app)

    val gains = mutableStateListOf<Float>()

    var masterEnabled by mutableStateOf(false)
        private set

    init {
        AudioProcessingManager.attachContext(app)
        loadFromPrefs()
        AudioProcessingManager.setGains(gains.toList())
        AudioProcessingManager.setEnabled(masterEnabled)
    }

    private fun loadFromPrefs() {
        gains.clear()
        repeat(AudioProcessingManager.BAND_COUNT) { gains.add(0f) }
        val eq = prefs.getEqualizer()
        masterEnabled = eq.enabled
        val stored = eq.values
        if (stored.size == AudioProcessingManager.BAND_COUNT) {
            for (i in 0 until AudioProcessingManager.BAND_COUNT) {
                gains[i] = stored[i].coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
            }
        } else if (stored.size > 1) {
            for (i in 0 until AudioProcessingManager.BAND_COUNT) {
                val pos = i.toFloat() * (stored.size - 1) / (AudioProcessingManager.BAND_COUNT - 1)
                val low = pos.toInt().coerceIn(0, stored.size - 1)
                val high = (low + 1).coerceAtMost(stored.size - 1)
                val frac = pos - low
                val value = stored[low] + (stored[high] - stored[low]) * frac
                gains[i] = value.coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
            }
        } else if (stored.size == 1) {
            gains[0] = stored[0].coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
        }
    }

    fun saveToPrefs() {
        prefs.saveEqualizer(
            EqualizerData(
                bands = AudioProcessingManager.BAND_COUNT,
                enabled = masterEnabled,
                singleBandAdjustment = false,
                values = gains.toMutableList()
            )
        )
    }

    fun updateBandGain(index: Int, gain: Float) {
        if (index !in gains.indices) return
        val value = gain.coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
        gains[index] = value
        AudioProcessingManager.updateBandGain(index, value)
        saveToPrefs()
    }

    fun resetGains() {
        for (i in gains.indices) gains[i] = 0f
        AudioProcessingManager.setGains(gains.toList())
        saveToPrefs()
    }

    fun updateDspEnabled(enabled: Boolean) {
        masterEnabled = enabled
        AudioProcessingManager.setEnabled(enabled)
        saveToPrefs()
    }
}
