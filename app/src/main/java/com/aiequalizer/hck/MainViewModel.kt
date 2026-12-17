package com.aiequalizer.hck

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import kotlin.math.abs

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = PreferenceManager.getInstance(app)

    val gains = mutableStateListOf<Float>()

    var masterEnabled by mutableStateOf(false)
        private set

    var limiterEnabled by mutableStateOf(false)
        private set

    var limiterThreshold by mutableStateOf(-3f)
        private set

    val profiles = mutableStateListOf<StoredEqProfile>()

    var activeProfileName by mutableStateOf<String?>(null)
        private set

    var profileModified by mutableStateOf(false)
        private set

    var profileMessage by mutableStateOf("")
        private set

    val spectrumBands = mutableStateListOf<Float>()

    var spectrumEnabled by mutableStateOf(false)
        private set

    var spectrumStatus by mutableStateOf("Spectrum off")
        private set

    private val analyzer = SpectrumAnalyzer()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activityStarted = false

    init {
        repeat(AudioProcessingManager.BAND_COUNT) {
            gains.add(0f)
            spectrumBands.add(0f)
        }
        AudioProcessingManager.attachContext(app)
        loadFromPrefs()
        loadProfiles()
        AudioProcessingManager.setSessionChangeListener {
            mainHandler.post {
                if (spectrumEnabled && activityStarted) startSpectrum()
            }
        }
        AudioProcessingManager.setGains(gains.toList())
        AudioProcessingManager.setLimiter(limiterEnabled, limiterThreshold)
        AudioProcessingManager.setEnabled(masterEnabled)
    }

    private fun loadFromPrefs() {
        val eq = prefs.getEqualizer()
        masterEnabled = eq.enabled
        val stored = eq.values
        for (i in gains.indices) gains[i] = 0f
        if (stored.size == AudioProcessingManager.BAND_COUNT) {
            for (i in gains.indices) {
                gains[i] = stored[i].coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
            }
        } else if (stored.size > 1) {
            for (i in gains.indices) {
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
        val lim = prefs.getLimiter()
        limiterEnabled = lim.enabled
        limiterThreshold = lim.threshold.coerceIn(-30f, 0f)
    }

    private fun flatProfile(): StoredEqProfile =
        StoredEqProfile(
            name = "Flat",
            values = MutableList(AudioProcessingManager.BAND_COUNT) { 0f },
            limiterEnabled = false,
            limiterThreshold = -3f
        )

    private fun loadProfiles() {
        profiles.clear()
        profiles.add(flatProfile())
        val seen = mutableSetOf("flat")
        prefs.getEqProfiles().forEach { stored ->
            val name = stored.name.trim()
            if (name.isNotEmpty() && !name.equals("Flat", true) && seen.add(name.lowercase())) {
                val values = MutableList(AudioProcessingManager.BAND_COUNT) { i ->
                    stored.values.getOrElse(i) { 0f }
                        .coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
                }
                profiles.add(
                    StoredEqProfile(
                        name = name,
                        values = values,
                        limiterEnabled = stored.limiterEnabled,
                        limiterThreshold = stored.limiterThreshold.coerceIn(-30f, 0f)
                    )
                )
            }
        }
    }

    private fun saveProfilesToPrefs() {
        prefs.saveEqProfiles(profiles.toList())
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
        prefs.saveLimiter(
            LimiterData(
                enabled = limiterEnabled,
                threshold = limiterThreshold,
                ratio = 10f,
                attackTime = 10f,
                releaseTime = 200f,
                postGain = 0f,
                autoGainEnabled = false
            )
        )
    }

    private fun updateProfileModified() {
        val active = activeProfileName?.let { name ->
            profiles.firstOrNull { it.name.equals(name, true) }
        }
        profileModified = if (active == null) {
            false
        } else {
            active.limiterEnabled != limiterEnabled ||
                abs(active.limiterThreshold - limiterThreshold) > 0.001f ||
                gains.indices.any { i ->
                    abs(gains[i] - active.values.getOrElse(i) { 0f }) > 0.001f
                }
        }
    }

    fun updateBandGain(index: Int, gain: Float) {
        if (index !in gains.indices) return
        val value = gain.coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
        gains[index] = value
        AudioProcessingManager.updateBandGain(index, value)
        updateProfileModified()
        saveToPrefs()
    }

    fun resetGains() {
        for (i in gains.indices) gains[i] = 0f
        AudioProcessingManager.setGains(gains.toList())
        updateProfileModified()
        saveToPrefs()
    }

    fun updateDspEnabled(enabled: Boolean) {
        masterEnabled = enabled
        AudioProcessingManager.setEnabled(enabled)
        saveToPrefs()
    }

    fun updateLimiterEnabled(enabled: Boolean) {
        limiterEnabled = enabled
        AudioProcessingManager.setLimiter(limiterEnabled, limiterThreshold)
        updateProfileModified()
        saveToPrefs()
    }

    fun updateLimiterThreshold(value: Float) {
        limiterThreshold = value.coerceIn(-30f, 0f)
        AudioProcessingManager.setLimiter(limiterEnabled, limiterThreshold)
        updateProfileModified()
        saveToPrefs()
    }

    fun loadProfile(profile: StoredEqProfile) {
        for (i in gains.indices) {
            gains[i] = profile.values.getOrElse(i) { 0f }
                .coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
        }
        limiterEnabled = profile.limiterEnabled
        limiterThreshold = profile.limiterThreshold.coerceIn(-30f, 0f)
        AudioProcessingManager.setGains(gains.toList())
        AudioProcessingManager.setLimiter(limiterEnabled, limiterThreshold)
        activeProfileName = profile.name
        profileModified = false
        profileMessage = "Profile \"${profile.name}\" loaded"
        saveToPrefs()
    }

    fun saveProfile(nameInput: String) {
        val trimmed = nameInput.trim()
        if (trimmed.isEmpty()) {
            profileMessage = "Enter a profile name"
            return
        }
        if (trimmed.equals("Flat", true)) {
            profileMessage = "Flat is built-in and cannot be overwritten"
            return
        }
        val currentValues = gains.toMutableList()
        val existingIndex = profiles.indexOfFirst {
            !it.name.equals("Flat", true) && it.name.equals(trimmed, true)
        }
        if (existingIndex >= 0) {
            val existingName = profiles[existingIndex].name
            profiles[existingIndex] = StoredEqProfile(
                name = existingName,
                values = currentValues,
                limiterEnabled = limiterEnabled,
                limiterThreshold = limiterThreshold
            )
            activeProfileName = existingName
            profileMessage = "Profile \"$existingName\" overwritten"
        } else {
            profiles.add(
                StoredEqProfile(
                    name = trimmed,
                    values = currentValues,
                    limiterEnabled = limiterEnabled,
                    limiterThreshold = limiterThreshold
                )
            )
            activeProfileName = trimmed
            profileMessage = "Profile \"$trimmed\" saved"
        }
        profileModified = false
        saveProfilesToPrefs()
        saveToPrefs()
    }

    fun updateProfileWithCurrent(profile: StoredEqProfile) {
        if (profile.name.equals("Flat", true)) {
            profileMessage = "Flat is built-in and cannot be overwritten"
            return
        }
        val index = profiles.indexOfFirst { it.name.equals(profile.name, true) }
        if (index < 0) {
            profileMessage = "Profile not found"
            return
        }
        val name = profiles[index].name
        profiles[index] = StoredEqProfile(
            name = name,
            values = gains.toMutableList(),
            limiterEnabled = limiterEnabled,
            limiterThreshold = limiterThreshold
        )
        activeProfileName = name
        profileModified = false
        profileMessage = "Profile \"$name\" updated"
        saveProfilesToPrefs()
        saveToPrefs()
    }

    fun updateActiveProfile() {
        val active = activeProfileName?.let { name ->
            profiles.firstOrNull { it.name.equals(name, true) }
        }
        if (active == null) {
            profileMessage = "No active profile to update"
            return
        }
        updateProfileWithCurrent(active)
    }

    fun deleteProfile(profile: StoredEqProfile) {
        if (profile.name.equals("Flat", true)) {
            profileMessage = "Flat is built-in and cannot be deleted"
            return
        }
        val wasActive = activeProfileName?.equals(profile.name, true) == true
        profiles.removeAll { it.name.equals(profile.name, true) }
        if (wasActive) {
            activeProfileName = null
            profileModified = false
        }
        profileMessage = "Profile \"${profile.name}\" deleted"
        saveProfilesToPrefs()
    }

    private fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication<Application>(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    private fun clearSpectrumBands() {
        for (i in spectrumBands.indices) spectrumBands[i] = 0f
    }

    private fun startSpectrum() {
        val session = AudioProcessingManager.currentSession
        val error = analyzer.start(session) { bands ->
            for (i in spectrumBands.indices) {
                spectrumBands[i] = bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            }
        }
        if (error != null) {
            spectrumEnabled = false
            clearSpectrumBands()
            spectrumStatus = "Unavailable: $error"
        } else {
            spectrumStatus = "Live (session $session)"
        }
    }

    fun updateSpectrumEnabled(enabled: Boolean) {
        if (!enabled) {
            analyzer.release()
            clearSpectrumBands()
            spectrumEnabled = false
            spectrumStatus = "Spectrum off"
            return
        }
        if (!hasRecordPermission()) {
            spectrumEnabled = false
            spectrumStatus = "Permission required"
            return
        }
        spectrumEnabled = true
        if (activityStarted) startSpectrum() else spectrumStatus = "Waiting"
    }

    fun onRecordAudioPermissionResult(granted: Boolean) {
        if (granted) {
            spectrumEnabled = true
            if (activityStarted) startSpectrum() else spectrumStatus = "Waiting"
        } else {
            analyzer.release()
            clearSpectrumBands()
            spectrumEnabled = false
            spectrumStatus = "Permission denied"
        }
    }

    fun onActivityStarted() {
        activityStarted = true
        if (spectrumEnabled) {
            if (hasRecordPermission()) {
                startSpectrum()
            } else {
                spectrumEnabled = false
                spectrumStatus = "Permission required"
            }
        }
    }

    fun onActivityStopped() {
        activityStarted = false
        analyzer.release()
        clearSpectrumBands()
        if (spectrumEnabled) spectrumStatus = "Paused"
    }

    override fun onCleared() {
        analyzer.release()
        AudioProcessingManager.setSessionChangeListener(null)
        super.onCleared()
    }
}
