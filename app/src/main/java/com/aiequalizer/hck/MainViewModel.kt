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

    private companion object {
        const val RAW_MIN_DB = -60f
        const val DISPLAY_MIN_DB = -60f
        const val DISPLAY_MAX_DB = 48f
        const val RISE_FACTOR = 0.88f
        const val FALL_FACTOR = 0.55f
        const val PEAK_FALL_FACTOR = 0.35f
        const val PEAK_FALL_MIN = 0.02f
    }

    private val prefs = PreferenceManager.getInstance(app)

    val gains = mutableStateListOf<Float>()

    var masterEnabled by mutableStateOf(false)
        private set

    var limiterEnabled by mutableStateOf(false)
        private set

    var limiterThreshold by mutableStateOf(AudioProcessingManager.LIMITER_DEFAULT_THRESHOLD)
        private set

    var limiterAttackTime by mutableStateOf(AudioProcessingManager.LIMITER_DEFAULT_ATTACK)
        private set

    var limiterReleaseTime by mutableStateOf(AudioProcessingManager.LIMITER_DEFAULT_RELEASE)
        private set

    var limiterRatio by mutableStateOf(AudioProcessingManager.LIMITER_DEFAULT_RATIO)
        private set

    var limiterPostGain by mutableStateOf(AudioProcessingManager.LIMITER_DEFAULT_POST_GAIN)
        private set

    var limiterAutoGain by mutableStateOf(true)
        private set

    val profiles = mutableStateListOf<StoredEqProfile>()

    var activeProfileName by mutableStateOf<String?>(null)
        private set

    var profileModified by mutableStateOf(false)
        private set

    var profileMessage by mutableStateOf("")
        private set

    var showProfilesSection by mutableStateOf(true)
        private set

    var showGraphSection by mutableStateOf(true)
        private set

    var showSpectrumSection by mutableStateOf(true)
        private set

    var showLimiterSection by mutableStateOf(true)
        private set

    val spectrumBands = mutableStateListOf<Float>()
    val spectrumPeaks = mutableStateListOf<Float>()

    var spectrumEnabled by mutableStateOf(false)
        private set

    var spectrumStatus by mutableStateOf("Spectrum off")
        private set

    private val rawSpectrumDb = FloatArray(AudioProcessingManager.BAND_COUNT) { RAW_MIN_DB }
    private val analyzer = SpectrumAnalyzer()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activityStarted = false

    init {
        repeat(AudioProcessingManager.BAND_COUNT) {
            gains.add(0f)
            spectrumBands.add(0f)
            spectrumPeaks.add(0f)
        }
        AudioProcessingManager.attachContext(app)
        loadFromPrefs()
        loadProfiles()
        loadSectionVisibility()
        AudioProcessingManager.setSessionChangeListener {
            mainHandler.post {
                if (spectrumEnabled && activityStarted) startSpectrum()
            }
        }
        AudioProcessingManager.setGains(gains.toList())
        AudioProcessingManager.setLimiter(
            limiterEnabled,
            limiterThreshold,
            limiterAttackTime,
            limiterReleaseTime,
            limiterRatio,
            effectiveLimiterPostGain()
        )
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
        limiterThreshold = lim.threshold.coerceIn(
            AudioProcessingManager.LIMITER_MIN_THRESHOLD,
            AudioProcessingManager.LIMITER_MAX_THRESHOLD
        )
        limiterAttackTime = lim.attackTime.coerceIn(
            AudioProcessingManager.LIMITER_MIN_ATTACK,
            AudioProcessingManager.LIMITER_MAX_ATTACK
        )
        limiterReleaseTime = lim.releaseTime.coerceIn(
            AudioProcessingManager.LIMITER_MIN_RELEASE,
            AudioProcessingManager.LIMITER_MAX_RELEASE
        )
        limiterRatio = lim.ratio.coerceIn(
            AudioProcessingManager.LIMITER_MIN_RATIO,
            AudioProcessingManager.LIMITER_MAX_RATIO
        )
        limiterPostGain = lim.postGain.coerceIn(
            AudioProcessingManager.LIMITER_MIN_POST_GAIN,
            AudioProcessingManager.LIMITER_MAX_POST_GAIN
        )
        limiterAutoGain = lim.autoGainEnabled
    }

    private fun loadSectionVisibility() {
        val visibility = prefs.getSectionVisibility()
        showProfilesSection = visibility.showProfiles
        showGraphSection = visibility.showGraph
        showSpectrumSection = visibility.showSpectrum
        showLimiterSection = visibility.showLimiter
    }

    private fun persistSectionVisibility() {
        prefs.saveSectionVisibility(
            SectionVisibility(
                showProfiles = showProfilesSection,
                showGraph = showGraphSection,
                showSpectrum = showSpectrumSection,
                showLimiter = showLimiterSection
            )
        )
    }

    fun updateShowProfilesSection(show: Boolean) {
        showProfilesSection = show
        persistSectionVisibility()
    }

    fun updateShowGraphSection(show: Boolean) {
        showGraphSection = show
        persistSectionVisibility()
    }

    fun updateShowSpectrumSection(show: Boolean) {
        showSpectrumSection = show
        persistSectionVisibility()
    }

    fun updateShowLimiterSection(show: Boolean) {
        showLimiterSection = show
        persistSectionVisibility()
    }

    private fun flatProfile(): StoredEqProfile =
        StoredEqProfile(
            name = "Flat",
            values = MutableList(AudioProcessingManager.BAND_COUNT) { 0f },
            limiterEnabled = false,
            limiterThreshold = AudioProcessingManager.LIMITER_DEFAULT_THRESHOLD,
            limiterAttackTime = AudioProcessingManager.LIMITER_DEFAULT_ATTACK,
            limiterReleaseTime = AudioProcessingManager.LIMITER_DEFAULT_RELEASE,
            limiterRatio = AudioProcessingManager.LIMITER_DEFAULT_RATIO,
            limiterPostGain = AudioProcessingManager.LIMITER_DEFAULT_POST_GAIN,
            limiterAutoGain = true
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
                        limiterThreshold = stored.limiterThreshold.coerceIn(
                            AudioProcessingManager.LIMITER_MIN_THRESHOLD,
                            AudioProcessingManager.LIMITER_MAX_THRESHOLD
                        ),
                        limiterAttackTime = stored.limiterAttackTime.coerceIn(
                            AudioProcessingManager.LIMITER_MIN_ATTACK,
                            AudioProcessingManager.LIMITER_MAX_ATTACK
                        ),
                        limiterReleaseTime = stored.limiterReleaseTime.coerceIn(
                            AudioProcessingManager.LIMITER_MIN_RELEASE,
                            AudioProcessingManager.LIMITER_MAX_RELEASE
                        ),
                        limiterRatio = stored.limiterRatio.coerceIn(
                            AudioProcessingManager.LIMITER_MIN_RATIO,
                            AudioProcessingManager.LIMITER_MAX_RATIO
                        ),
                        limiterPostGain = stored.limiterPostGain.coerceIn(
                            AudioProcessingManager.LIMITER_MIN_POST_GAIN,
                            AudioProcessingManager.LIMITER_MAX_POST_GAIN
                        ),
                        limiterAutoGain = stored.limiterAutoGain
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
                ratio = limiterRatio,
                attackTime = limiterAttackTime,
                releaseTime = limiterReleaseTime,
                postGain = limiterPostGain,
                autoGainEnabled = limiterAutoGain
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
                abs(active.limiterAttackTime - limiterAttackTime) > 0.001f ||
                abs(active.limiterReleaseTime - limiterReleaseTime) > 0.001f ||
                abs(active.limiterRatio - limiterRatio) > 0.001f ||
                abs(active.limiterPostGain - limiterPostGain) > 0.001f ||
                active.limiterAutoGain != limiterAutoGain ||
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
        recomputeSpectrum(immediate = true)
        updateProfileModified()
        saveToPrefs()
    }

    fun resetGains() {
        for (i in gains.indices) gains[i] = 0f
        AudioProcessingManager.setGains(gains.toList())
        recomputeSpectrum(immediate = true)
        updateProfileModified()
        saveToPrefs()
    }

    fun updateDspEnabled(enabled: Boolean) {
        masterEnabled = enabled
        AudioProcessingManager.setEnabled(enabled)
        recomputeSpectrum(immediate = true)
        saveToPrefs()
    }

    fun effectiveLimiterPostGain(): Float {
        if (!limiterAutoGain) return limiterPostGain
        val makeup = (1f - 1f / limiterRatio.coerceAtLeast(0.001f)) * abs(limiterThreshold)
        return makeup.coerceIn(0f, AudioProcessingManager.LIMITER_MAX_POST_GAIN)
    }

    private fun applyLimiter() {
        AudioProcessingManager.setLimiter(
            limiterEnabled,
            limiterThreshold,
            limiterAttackTime,
            limiterReleaseTime,
            limiterRatio,
            effectiveLimiterPostGain()
        )
        recomputeSpectrum(immediate = true)
        updateProfileModified()
        saveToPrefs()
    }

    fun updateLimiterEnabled(enabled: Boolean) {
        limiterEnabled = enabled
        applyLimiter()
    }

    fun updateLimiterThreshold(value: Float) {
        limiterThreshold = value.coerceIn(
            AudioProcessingManager.LIMITER_MIN_THRESHOLD,
            AudioProcessingManager.LIMITER_MAX_THRESHOLD
        )
        applyLimiter()
    }

    fun updateLimiterAttackTime(value: Float) {
        limiterAttackTime = value.coerceIn(
            AudioProcessingManager.LIMITER_MIN_ATTACK,
            AudioProcessingManager.LIMITER_MAX_ATTACK
        )
        applyLimiter()
    }

    fun updateLimiterReleaseTime(value: Float) {
        limiterReleaseTime = value.coerceIn(
            AudioProcessingManager.LIMITER_MIN_RELEASE,
            AudioProcessingManager.LIMITER_MAX_RELEASE
        )
        applyLimiter()
    }

    fun updateLimiterRatio(value: Float) {
        limiterRatio = value.coerceIn(
            AudioProcessingManager.LIMITER_MIN_RATIO,
            AudioProcessingManager.LIMITER_MAX_RATIO
        )
        applyLimiter()
    }

    fun updateLimiterPostGain(value: Float) {
        limiterPostGain = value.coerceIn(
            AudioProcessingManager.LIMITER_MIN_POST_GAIN,
            AudioProcessingManager.LIMITER_MAX_POST_GAIN
        )
        applyLimiter()
    }

    fun updateLimiterAutoGain(enabled: Boolean) {
        limiterAutoGain = enabled
        applyLimiter()
    }

    fun loadProfile(profile: StoredEqProfile) {
        for (i in gains.indices) {
            gains[i] = profile.values.getOrElse(i) { 0f }
                .coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
        }
        limiterEnabled = profile.limiterEnabled
        limiterThreshold = profile.limiterThreshold.coerceIn(
            AudioProcessingManager.LIMITER_MIN_THRESHOLD,
            AudioProcessingManager.LIMITER_MAX_THRESHOLD
        )
        limiterAttackTime = profile.limiterAttackTime.coerceIn(
            AudioProcessingManager.LIMITER_MIN_ATTACK,
            AudioProcessingManager.LIMITER_MAX_ATTACK
        )
        limiterReleaseTime = profile.limiterReleaseTime.coerceIn(
            AudioProcessingManager.LIMITER_MIN_RELEASE,
            AudioProcessingManager.LIMITER_MAX_RELEASE
        )
        limiterRatio = profile.limiterRatio.coerceIn(
            AudioProcessingManager.LIMITER_MIN_RATIO,
            AudioProcessingManager.LIMITER_MAX_RATIO
        )
        limiterPostGain = profile.limiterPostGain.coerceIn(
            AudioProcessingManager.LIMITER_MIN_POST_GAIN,
            AudioProcessingManager.LIMITER_MAX_POST_GAIN
        )
        limiterAutoGain = profile.limiterAutoGain
        AudioProcessingManager.setGains(gains.toList())
        AudioProcessingManager.setLimiter(
            limiterEnabled,
            limiterThreshold,
            limiterAttackTime,
            limiterReleaseTime,
            limiterRatio,
            effectiveLimiterPostGain()
        )
        activeProfileName = profile.name
        profileModified = false
        profileMessage = "Profile \"${profile.name}\" loaded"
        recomputeSpectrum(immediate = true)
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
                limiterThreshold = limiterThreshold,
                limiterAttackTime = limiterAttackTime,
                limiterReleaseTime = limiterReleaseTime,
                limiterRatio = limiterRatio,
                limiterPostGain = limiterPostGain,
                limiterAutoGain = limiterAutoGain
            )
            activeProfileName = existingName
            profileMessage = "Profile \"$existingName\" overwritten"
        } else {
            profiles.add(
                StoredEqProfile(
                    name = trimmed,
                    values = currentValues,
                    limiterEnabled = limiterEnabled,
                    limiterThreshold = limiterThreshold,
                    limiterAttackTime = limiterAttackTime,
                    limiterReleaseTime = limiterReleaseTime,
                    limiterRatio = limiterRatio,
                    limiterPostGain = limiterPostGain,
                    limiterAutoGain = limiterAutoGain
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
            limiterThreshold = limiterThreshold,
            limiterAttackTime = limiterAttackTime,
            limiterReleaseTime = limiterReleaseTime,
            limiterRatio = limiterRatio,
            limiterPostGain = limiterPostGain,
            limiterAutoGain = limiterAutoGain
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

    fun reportProfileMessage(message: String) {
        profileMessage = message
    }

    fun importProfiles(imported: List<StoredEqProfile>) {
        var skipped = 0
        var overwritten = 0
        val uniqueImported = LinkedHashMap<String, StoredEqProfile>()
        imported.forEach { profile ->
            val name = profile.name.trim()
            if (name.isEmpty() || name.equals("Flat", true)) {
                skipped++
                return@forEach
            }
            val values = MutableList(AudioProcessingManager.BAND_COUNT) { index ->
                profile.values.getOrElse(index) { 0f }
                    .coerceIn(AudioProcessingManager.MIN_GAIN, AudioProcessingManager.MAX_GAIN)
            }
            uniqueImported[name.lowercase()] = StoredEqProfile(
                name = name,
                values = values,
                limiterEnabled = profile.limiterEnabled,
                limiterThreshold = profile.limiterThreshold.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_THRESHOLD,
                    AudioProcessingManager.LIMITER_MAX_THRESHOLD
                ),
                limiterAttackTime = profile.limiterAttackTime.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_ATTACK,
                    AudioProcessingManager.LIMITER_MAX_ATTACK
                ),
                limiterReleaseTime = profile.limiterReleaseTime.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_RELEASE,
                    AudioProcessingManager.LIMITER_MAX_RELEASE
                ),
                limiterRatio = profile.limiterRatio.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_RATIO,
                    AudioProcessingManager.LIMITER_MAX_RATIO
                ),
                limiterPostGain = profile.limiterPostGain.coerceIn(
                    AudioProcessingManager.LIMITER_MIN_POST_GAIN,
                    AudioProcessingManager.LIMITER_MAX_POST_GAIN
                ),
                limiterAutoGain = profile.limiterAutoGain
            )
        }
        uniqueImported.forEach { (key, importedProfile) ->
            val exists = profiles.any {
                !it.name.equals("Flat", true) && it.name.equals(importedProfile.name, true)
            }
            if (exists) overwritten++
            profiles.removeAll {
                !it.name.equals("Flat", true) && it.name.lowercase() == key
            }
            profiles.add(importedProfile)
        }
        if (uniqueImported.isEmpty()) {
            profileMessage = "Import completed: 0 imported, $skipped skipped (Flat is built-in)"
            return
        }
        saveProfilesToPrefs()
        updateProfileModified()
        profileMessage = "Import completed: ${uniqueImported.size} imported, $overwritten overwritten, $skipped skipped"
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

    private fun clearSpectrumState() {
        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
            rawSpectrumDb[i] = RAW_MIN_DB
            spectrumBands[i] = 0f
            spectrumPeaks[i] = 0f
        }
    }

    private fun linearToRawDb(linear: Float): Float {
        if (linear <= 0.0001f) return RAW_MIN_DB
        val db = (20.0 * kotlin.math.log10(linear.toDouble())).toFloat()
        return db.coerceIn(RAW_MIN_DB, 0f)
    }

    private fun targetSpectrumLevel(index: Int): Float {
        val rawDb = rawSpectrumDb[index]
        if (rawDb <= RAW_MIN_DB + 0.01f) return 0f
        var db = rawDb
        if (masterEnabled) {
            db += gains.getOrElse(index) { 0f }
            if (limiterEnabled) {
                db = minOf(db, limiterThreshold + effectiveLimiterPostGain())
            }
        }
        return ((db - DISPLAY_MIN_DB) / (DISPLAY_MAX_DB - DISPLAY_MIN_DB)).coerceIn(0f, 1f)
    }

    private fun recomputeSpectrum(immediate: Boolean) {
        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
            val target = targetSpectrumLevel(i)
            if (immediate) {
                spectrumBands[i] = target
                if (target > spectrumPeaks[i]) spectrumPeaks[i] = target
            } else {
                val current = spectrumBands[i]
                val next = if (target >= current) {
                    current + (target - current) * RISE_FACTOR
                } else {
                    current - (current - target) * FALL_FACTOR
                }
                spectrumBands[i] = next
                val peak = spectrumPeaks[i]
                spectrumPeaks[i] = if (next >= peak) {
                    next
                } else {
                    val drop = maxOf(PEAK_FALL_MIN, (peak - next) * PEAK_FALL_FACTOR)
                    maxOf(next, peak - drop)
                }
            }
        }
    }

    private fun onRawSpectrumFrame(bands: List<Float>) {
        for (i in 0 until AudioProcessingManager.BAND_COUNT) {
            val linear = bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            rawSpectrumDb[i] = linearToRawDb(linear)
        }
        recomputeSpectrum(immediate = false)
    }

    private fun startSpectrum() {
        clearSpectrumState()
        val session = AudioProcessingManager.currentSession
        val error = analyzer.start(session) { bands ->
            onRawSpectrumFrame(bands)
        }
        if (error != null) {
            spectrumEnabled = false
            clearSpectrumState()
            spectrumStatus = "Unavailable: $error"
        } else {
            spectrumStatus = "Live (session $session)"
        }
    }

    fun updateSpectrumEnabled(enabled: Boolean) {
        if (!enabled) {
            analyzer.release()
            clearSpectrumState()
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
            clearSpectrumState()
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
        clearSpectrumState()
        if (spectrumEnabled) spectrumStatus = "Paused"
    }

    override fun onCleared() {
        analyzer.release()
        AudioProcessingManager.setSessionChangeListener(null)
        super.onCleared()
    }
}
