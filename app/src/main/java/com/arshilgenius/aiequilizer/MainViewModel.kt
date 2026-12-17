package com.arshilgenius.aiequilizer

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.util.UUID

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = PreferenceManager.getInstance(app)

    var masterEnabled by mutableStateOf(false)
        private set

    var eqEnabled by mutableStateOf(false)
        private set
    var bandCount by mutableStateOf(12)
        private set
    var gainRangeDb by mutableStateOf(15f)
    var singleBandAdjustment by mutableStateOf(false)
        private set
    val eqValues = mutableStateListOf<Float>()
    val parametricBands = mutableStateListOf<ParametricBand>()

    var bassBoostEnabled by mutableStateOf(false)
    var bassBoostGain by mutableStateOf(0f)
    var bassBoostFrequency by mutableStateOf(60)

    var balanceEnabled by mutableStateOf(false)
    var balanceValue by mutableStateOf(0f)

    var compressorEnabled by mutableStateOf(false)
    var loudnessEnabled by mutableStateOf(false)
    var loudnessValue by mutableStateOf(0f)

    var limiterEnabled by mutableStateOf(false)
    var limiterThreshold by mutableStateOf(-3f)
    var limiterRatio by mutableStateOf(10f)
    var limiterAttack by mutableStateOf(10f)
    var limiterRelease by mutableStateOf(200f)
    var limiterPostGain by mutableStateOf(0f)
    var limiterAutoGain by mutableStateOf(true)

    var noiseGateEnabled by mutableStateOf(false)
    var noiseGateThreshold by mutableStateOf(-60f)
    var noiseGateRatio by mutableStateOf(20f)
    var noiseGateAttack by mutableStateOf(10f)
    var noiseGateRelease by mutableStateOf(100f)
    var noiseGateHold by mutableStateOf(50f)
    var noiseGateKnee by mutableStateOf(0f)
    var noiseGatePreGain by mutableStateOf(0f)
    var noiseGatePostGain by mutableStateOf(0f)
    var noiseGateExpanderThreshold by mutableStateOf(-90f)
    var noiseGateExpanderRatio by mutableStateOf(0.5f)
    var noiseGateCutoff by mutableStateOf(20f)

    var hapticEnabled by mutableStateOf(false)

    var reverbEnabled by mutableStateOf(false)
    var reverbPreset by mutableStateOf(0)

    var virtualizerEnabled by mutableStateOf(false)
    var virtualizerStrength by mutableStateOf(0f)
    var virtualizerMode by mutableStateOf(0)

    var volumeValue by mutableStateOf(1f)
    var numberOfMBCBands by mutableStateOf(1)

    val profiles = mutableStateListOf<EqualizerProfile>()
    var activeProfileId by mutableStateOf<String?>(null)
    var currentPresetName by mutableStateOf("Flat")
    var currentProfileName by mutableStateOf("")

    var themeMode by mutableStateOf(ThemeMode.OLED_BLACK)
    var language by mutableStateOf("system")
    var explanatoryTextEnabled by mutableStateOf(true)
    var hideBandSelector by mutableStateOf(false)
    var hideManualEq by mutableStateOf(false)
    var hideSingleBandToggle by mutableStateOf(false)
    var keepConnectedToGlobalMix by mutableStateOf(false)
    var keepConnectedToMusicPlayer by mutableStateOf(false)
    var legacyEffects by mutableStateOf(false)
    var metersVisualizationEnabled by mutableStateOf(false)
    var showBackgroundPill by mutableStateOf(true)
    var showPlayerPill by mutableStateOf(true)
    var showEffectInfoLinks by mutableStateOf(true)
    var processingTime by mutableStateOf(10)
    var volumeSliderEnabled by mutableStateOf(false)
    var customThemeBg by mutableStateOf<Int?>(null)
    var customThemeSeed by mutableStateOf<Int?>(null)

    init {
        AudioProcessingManager.attachContext(app)
        loadFromPrefs()
        AudioProcessingManager.connectViewModel(this)
    }

    private fun loadFromPrefs() {
        val settings = prefs.getAppSettings()
        themeMode = ThemeMode.fromValue(settings.theme)
        language = settings.language
        explanatoryTextEnabled = settings.explanatoryTextEnabled ?: true
        hideBandSelector = settings.hideBandSelector ?: false
        hideManualEq = settings.hideManualEq ?: false
        hideSingleBandToggle = settings.hideSingleBandToggle ?: false
        keepConnectedToGlobalMix = settings.keepConnectedToGlobalMix
        keepConnectedToMusicPlayer = settings.keepConnectedToMusicPlayer
        legacyEffects = settings.legacyEffects
        metersVisualizationEnabled = settings.metersVisualizationEnabled ?: false
        numberOfMBCBands = settings.numberOfMBCBands ?: 1
        processingTime = settings.processingTime
        showBackgroundPill = settings.showBackgroundPill ?: true
        showEffectInfoLinks = settings.showEffectInfoLinks ?: true
        showPlayerPill = settings.showPlayerPill ?: true
        volumeSliderEnabled = settings.volumeSliderEnabled ?: false
        volumeValue = settings.volumeValue
        customThemeBg = settings.customThemeBg
        customThemeSeed = settings.customThemeSeed
        currentPresetName = settings.currentPresetName
        currentProfileName = settings.currentProfileName
        gainRangeDb = settings.eqGainRangeDb ?: 15f

        val eq = prefs.getEqualizer()
        eqEnabled = eq.enabled
        singleBandAdjustment = eq.singleBandAdjustment
        bandCount = if (eq.bands in AudioProcessingManager.SUPPORTED_BAND_COUNTS) eq.bands else 12
        eqValues.clear()
        for (i in 0 until bandCount) {
            eqValues.add((eq.values.getOrElse(i) { 0f }).coerceIn(-gainRangeDb, gainRangeDb))
        }
        loadParametricBands()

        val bass = prefs.getBassBoost()
        bassBoostEnabled = bass.enabled
        bassBoostGain = bass.gain
        bassBoostFrequency = bass.frequency

        val balance = prefs.getBalance()
        balanceEnabled = balance.enabled
        balanceValue = balance.value

        val comp = prefs.getCompressor()
        compressorEnabled = comp.enabled

        val loud = prefs.getLoudness()
        loudnessEnabled = loud.enabled
        loudnessValue = loud.value

        val haptic = prefs.getHaptic()
        hapticEnabled = haptic.enabled

        val lim = prefs.getLimiter()
        limiterEnabled = lim.enabled
        limiterThreshold = lim.threshold
        limiterRatio = lim.ratio
        limiterAttack = lim.attackTime
        limiterRelease = lim.releaseTime
        limiterPostGain = lim.postGain
        limiterAutoGain = lim.autoGainEnabled

        val gate = prefs.getNoiseGate()
        noiseGateEnabled = gate.enabled
        noiseGateThreshold = gate.threshold
        noiseGateRatio = gate.ratio
        noiseGateAttack = gate.attackTime
        noiseGateRelease = gate.releaseTime
        noiseGateHold = gate.holdTime
        noiseGateKnee = gate.kneeWidth
        noiseGatePreGain = gate.preGain
        noiseGatePostGain = gate.postGain
        noiseGateExpanderThreshold = gate.expanderThreshold
        noiseGateExpanderRatio = gate.expanderRatio
        noiseGateCutoff = gate.cutoffFrequency

        val rev = prefs.getReverb()
        reverbEnabled = rev.enabled
        reverbPreset = rev.preset

        val virt = prefs.getVirtualizer()
        virtualizerEnabled = virt.enabled
        virtualizerStrength = virt.strength
        virtualizerMode = virt.mode

        profiles.clear()
        profiles.addAll(prefs.getProfiles())
    }

    private fun loadParametricBands() {
        val stored = prefs.getParametricBands()
        parametricBands.clear()
        if (stored.size == bandCount) {
            parametricBands.addAll(stored)
        } else {
            resetParametricBandsInMemory()
        }
    }

    private fun resetParametricBandsInMemory() {
        val freqs = AudioProcessingManager.getFrequencyBands(bandCount)
        parametricBands.clear()
        for (i in 0 until bandCount) {
            parametricBands.add(ParametricBand(freqHz = freqs.getOrElse(i) { 1000f }, gainDb = eqValues.getOrElse(i) { 0f }))
        }
    }

    fun resetParametricFrequencies() {
        resetParametricBandsInMemory()
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
        saveToPrefs()
    }

    fun saveToPrefs() {
        prefs.saveAppSettings(AppSettingsData(
            currentPresetName = currentPresetName,
            currentProfileName = currentProfileName,
            customThemeBg = customThemeBg,
            customThemeSeed = customThemeSeed,
            eqGainRangeDb = gainRangeDb,
            explanatoryTextEnabled = explanatoryTextEnabled,
            hideBandSelector = hideBandSelector,
            hideManualEq = hideManualEq,
            hideSingleBandToggle = hideSingleBandToggle,
            keepConnectedToGlobalMix = keepConnectedToGlobalMix,
            keepConnectedToMusicPlayer = keepConnectedToMusicPlayer,
            language = language,
            legacyEffects = legacyEffects,
            metersVisualizationEnabled = metersVisualizationEnabled,
            numberOfMBCBands = numberOfMBCBands,
            processingTime = processingTime,
            showBackgroundPill = showBackgroundPill,
            showEffectInfoLinks = showEffectInfoLinks,
            showPlayerPill = showPlayerPill,
            theme = themeMode.value,
            volumeSliderEnabled = volumeSliderEnabled,
            volumeValue = volumeValue
        ))
        prefs.saveEqualizer(EqualizerData(
            bands = bandCount,
            enabled = eqEnabled,
            singleBandAdjustment = singleBandAdjustment,
            values = eqValues.toMutableList()
        ))
        prefs.saveBassBoost(BassBoostData(bassBoostEnabled, bassBoostFrequency, bassBoostGain))
        prefs.saveBalance(AudioBalanceData(balanceEnabled, balanceValue))
        prefs.saveCompressor(CompressorData(compressorEnabled))
        prefs.saveHaptic(HapticBassData(hapticEnabled))
        prefs.saveLimiter(LimiterData(
            enabled = limiterEnabled,
            threshold = limiterThreshold,
            ratio = limiterRatio,
            attackTime = limiterAttack,
            releaseTime = limiterRelease,
            postGain = limiterPostGain,
            autoGainEnabled = limiterAutoGain
        ))
        prefs.saveLoudness(LoudnessData(loudnessEnabled, loudnessValue))
        prefs.saveNoiseGate(NoiseGateData(
            enabled = noiseGateEnabled,
            threshold = noiseGateThreshold,
            ratio = noiseGateRatio,
            attackTime = noiseGateAttack,
            releaseTime = noiseGateRelease,
            holdTime = noiseGateHold,
            kneeWidth = noiseGateKnee,
            preGain = noiseGatePreGain,
            postGain = noiseGatePostGain,
            expanderThreshold = noiseGateExpanderThreshold,
            expanderRatio = noiseGateExpanderRatio,
            cutoffFrequency = noiseGateCutoff
        ))
        prefs.saveReverb(ReverbData(reverbEnabled, reverbPreset))
        prefs.saveVirtualizer(VirtualizerData(virtualizerEnabled, virtualizerMode, virtualizerStrength))
        prefs.saveParametricBands(parametricBands.toList())
        prefs.saveProfiles(profiles)
    }

    fun setMaster(enabled: Boolean) {
        masterEnabled = enabled
        if (enabled) {
            AudioProcessingManager.applyProfile(buildProfile())
            AudioProcessingManager.updateMasterEnabled(true)
        } else {
            AudioProcessingManager.updateMasterEnabled(false)
        }
    }

    fun updateEqEnabled(enabled: Boolean) {
        eqEnabled = enabled
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
        saveToPrefs()
    }

    fun setBandValue(index: Int, value: Float) {
        if (index !in eqValues.indices) return
        val v = value.coerceIn(-gainRangeDb, gainRangeDb)
        eqValues[index] = v
        if (index < parametricBands.size) parametricBands[index] = parametricBands[index].copy(gainDb = v)
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
    }

    fun setCurve(curve: List<Float>) {
        for (i in eqValues.indices) {
            eqValues[i] = curve.getOrElse(i) { 0f }.coerceIn(-gainRangeDb, gainRangeDb)
        }
        for (i in parametricBands.indices) {
            parametricBands[i] = parametricBands[i].copy(gainDb = eqValues.getOrElse(i) { 0f })
        }
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
    }

    fun updateBandCount(count: Int) {
        if (count == bandCount || count !in AudioProcessingManager.SUPPORTED_BAND_COUNTS) return
        val old = eqValues.toList()
        val oldBands = bandCount
        bandCount = count
        eqValues.clear()
        for (i in 0 until count) {
            val oldIndex = if (oldBands > 1 && count > 1) {
                Math.round(i.toFloat() * (oldBands - 1) / (count - 1)).toInt().coerceIn(0, oldBands - 1)
            } else 0
            eqValues.add((old.getOrElse(oldIndex) { 0f }).coerceIn(-gainRangeDb, gainRangeDb))
        }
        resetParametricBandsInMemory()
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
        saveToPrefs()
    }

    fun setGainRange(rangeDb: Float) {
        gainRangeDb = rangeDb
        for (i in eqValues.indices) eqValues[i] = eqValues[i].coerceIn(-rangeDb, rangeDb)
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
        saveToPrefs()
    }

    fun updateSingleBandAdjustment(enabled: Boolean) {
        singleBandAdjustment = enabled
        saveToPrefs()
    }

    fun setParametricBandFrequency(index: Int, freqHz: Float) {
        if (index !in parametricBands.indices) return
        parametricBands[index] = parametricBands[index].copy(freqHz = freqHz.coerceIn(20f, 20000f))
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
    }

    fun resetEqToFlat() {
        for (i in eqValues.indices) eqValues[i] = 0f
        for (i in parametricBands.indices) parametricBands[i] = parametricBands[i].copy(gainDb = 0f)
        AudioProcessingManager.updateEqConfiguration(bandCount, eqValues.toList(), eqEnabled, gainRangeDb, parametricBands.toList())
    }

    fun updateBassBoost() {
        AudioProcessingManager.updateBassBoost(bassBoostEnabled, bassBoostGain, bassBoostFrequency)
        saveToPrefs()
    }

    fun updateBalance() {
        AudioProcessingManager.updateBalance(balanceEnabled, balanceValue)
        saveToPrefs()
    }

    fun updateCompressor() {
        if (compressorEnabled) noiseGateEnabled = false
        AudioProcessingManager.updateCompressor(compressorEnabled)
        saveToPrefs()
    }

    fun updateLoudness() {
        AudioProcessingManager.updateLoudness(loudnessEnabled, loudnessValue)
        saveToPrefs()
    }

    fun updateLimiter() {
        AudioProcessingManager.updateLimiter(
            limiterEnabled,
            LimiterData(
                enabled = limiterEnabled,
                threshold = limiterThreshold,
                ratio = limiterRatio,
                attackTime = limiterAttack,
                releaseTime = limiterRelease,
                postGain = limiterPostGain,
                autoGainEnabled = limiterAutoGain
            )
        )
        saveToPrefs()
    }

    fun updateNoiseGate() {
        if (noiseGateEnabled) compressorEnabled = false
        AudioProcessingManager.updateNoiseGate(
            noiseGateEnabled,
            NoiseGateData(
                enabled = noiseGateEnabled,
                threshold = noiseGateThreshold,
                ratio = noiseGateRatio,
                attackTime = noiseGateAttack,
                releaseTime = noiseGateRelease,
                holdTime = noiseGateHold,
                kneeWidth = noiseGateKnee,
                preGain = noiseGatePreGain,
                postGain = noiseGatePostGain,
                expanderThreshold = noiseGateExpanderThreshold,
                expanderRatio = noiseGateExpanderRatio,
                cutoffFrequency = noiseGateCutoff
            )
        )
        saveToPrefs()
    }

    fun updateHaptic() {
        AudioProcessingManager.updateHapticGenerator(hapticEnabled)
        saveToPrefs()
    }

    fun updateReverb() {
        AudioProcessingManager.updateReverb(reverbEnabled, reverbPreset)
        saveToPrefs()
    }

    fun updateVirtualizer() {
        AudioProcessingManager.updateVirtualizer(virtualizerEnabled, virtualizerStrength, virtualizerMode)
        saveToPrefs()
    }

    fun saveCurrentAsProfile(name: String, applyAutomatically: Boolean = false, deviceTypes: List<String> = emptyList()) {
        if (name.isBlank()) return
        val existing = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull { it.name == name }
        val profile = buildProfile().copy(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            presetName = currentPresetName,
            applyAutomatically = applyAutomatically,
            deviceTypes = deviceTypes.toMutableList()
        )
        profiles.removeAll { it.id == profile.id }
        profiles.add(profile)
        activeProfileId = profile.id
        currentProfileName = profile.name
        prefs.saveProfiles(profiles)
        saveToPrefs()
    }

    fun updateCurrentProfile() {
        if (activeProfileId != null) {
            saveCurrentAsProfile(currentProfileName.ifBlank { "Profile" })
        } else {
            saveCurrentAsProfile(currentProfileName.ifBlank { "Profile" })
        }
    }

    fun applyProfile(profile: EqualizerProfile) {
        eqEnabled = profile.isEqualizerEnabled
        eqValues.clear()
        val values = profile.equalizerValues
        if (values.size == bandCount) {
            eqValues.addAll(values.map { it.coerceIn(-gainRangeDb, gainRangeDb) })
        } else {
            for (i in 0 until bandCount) {
                val idx = if (values.size > 1 && bandCount > 1) {
                    Math.round(i.toFloat() * (values.size - 1) / (bandCount - 1)).toInt().coerceIn(0, values.size - 1)
                } else 0
                eqValues.add((values.getOrElse(idx) { 0f }).coerceIn(-gainRangeDb, gainRangeDb))
            }
        }
        parametricBands.clear()
        if (profile.parametricBands.size == bandCount) {
            parametricBands.addAll(profile.parametricBands)
        } else {
            resetParametricBandsInMemory()
        }
        bassBoostEnabled = profile.isBassBoostEnabled
        bassBoostGain = profile.bassBoostGain
        bassBoostFrequency = profile.bassBoostFrequency
        balanceEnabled = profile.isBalanceEnabled
        balanceValue = profile.balanceValue
        compressorEnabled = profile.isCompressorEnabled
        loudnessValue = profile.loudnessValue
        loudnessEnabled = profile.isLoudnessEnabled
        virtualizerEnabled = profile.isVirtualizerEnabled
        virtualizerStrength = profile.virtualizerStrength
        limiterEnabled = profile.isLimiterEnabled
        limiterThreshold = profile.limiterThreshold
        limiterRatio = profile.limiterRatio
        limiterAttack = profile.limiterAttackTime
        limiterRelease = profile.limiterReleaseTime
        limiterPostGain = profile.limiterPostGain
        limiterAutoGain = profile.limiterAutoGain
        noiseGateEnabled = profile.isNoiseGateEnabled
        noiseGateThreshold = profile.noiseGateThreshold
        noiseGateRatio = profile.noiseGateRatio
        noiseGateAttack = profile.noiseGateAttackTime
        noiseGateRelease = profile.noiseGateReleaseTime
        noiseGateHold = profile.noiseGateHoldTime
        noiseGateKnee = profile.noiseGateKneeWidth
        noiseGatePreGain = profile.noiseGatePreGain
        noiseGatePostGain = profile.noiseGatePostGain
        noiseGateExpanderThreshold = profile.noiseGateExpanderThreshold
        noiseGateExpanderRatio = profile.noiseGateExpanderRatio
        noiseGateCutoff = profile.noiseGateCutoffFrequency
        hapticEnabled = profile.isHapticGeneratorEnabled == true
        reverbEnabled = profile.isReverbEnabled == true
        virtualizerMode = profile.virtualizerMode ?: 0
        reverbPreset = profile.reverbPreset ?: 0
        numberOfMBCBands = profile.numberofMBCBands
        gainRangeDb = profile.eqGainRangeDb ?: gainRangeDb
        volumeValue = profile.volumeValue
        currentProfileName = profile.name
        currentPresetName = profile.presetName.ifBlank { currentPresetName }
        activeProfileId = profile.id
        if (masterEnabled) AudioProcessingManager.applyProfile(buildProfile())
        saveToPrefs()
    }

    fun deleteProfile(id: String) {
        profiles.removeAll { it.id == id }
        if (activeProfileId == id) {
            activeProfileId = null
            currentProfileName = ""
        }
        prefs.deleteProfile(id)
        saveToPrefs()
    }

    fun createBackupData(): BackupData = BackupData(
        appSettings = AppSettingsData(
            currentPresetName = currentPresetName,
            currentProfileName = currentProfileName,
            customThemeBg = customThemeBg,
            customThemeSeed = customThemeSeed,
            eqGainRangeDb = gainRangeDb,
            explanatoryTextEnabled = explanatoryTextEnabled,
            hideBandSelector = hideBandSelector,
            hideManualEq = hideManualEq,
            hideSingleBandToggle = hideSingleBandToggle,
            keepConnectedToGlobalMix = keepConnectedToGlobalMix,
            keepConnectedToMusicPlayer = keepConnectedToMusicPlayer,
            language = language,
            legacyEffects = legacyEffects,
            metersVisualizationEnabled = metersVisualizationEnabled,
            numberOfMBCBands = numberOfMBCBands,
            processingTime = processingTime,
            showBackgroundPill = showBackgroundPill,
            showEffectInfoLinks = showEffectInfoLinks,
            showPlayerPill = showPlayerPill,
            theme = themeMode.value,
            volumeSliderEnabled = volumeSliderEnabled,
            volumeValue = volumeValue
        ),
        equalizer = EqualizerData(bandCount, eqEnabled, singleBandAdjustment, eqValues.toMutableList()),
        bassBoost = BassBoostData(bassBoostEnabled, bassBoostFrequency, bassBoostGain),
        audioBalance = AudioBalanceData(balanceEnabled, balanceValue),
        compressor = CompressorData(compressorEnabled),
        hapticBass = HapticBassData(hapticEnabled),
        limiter = LimiterData(limiterEnabled, limiterThreshold, limiterRatio, limiterAttack, limiterRelease, limiterPostGain, limiterAutoGain),
        loudness = LoudnessData(loudnessEnabled, loudnessValue),
        noiseGate = NoiseGateData(
            enabled = noiseGateEnabled,
            threshold = noiseGateThreshold,
            ratio = noiseGateRatio,
            attackTime = noiseGateAttack,
            releaseTime = noiseGateRelease,
            holdTime = noiseGateHold,
            kneeWidth = noiseGateKnee,
            preGain = noiseGatePreGain,
            postGain = noiseGatePostGain,
            expanderThreshold = noiseGateExpanderThreshold,
            expanderRatio = noiseGateExpanderRatio,
            cutoffFrequency = noiseGateCutoff
        ),
        reverb = ReverbData(reverbEnabled, reverbPreset),
        virtualizer = VirtualizerData(virtualizerEnabled, virtualizerMode, virtualizerStrength),
        savedProfiles = profiles.toMutableList(),
        parametricBands = parametricBands.toMutableList(),
        customPreset = prefs.getCustomPresets()
    )

    fun restoreBackup(backup: BackupData) {
        prefs.loadBackup(backup)
        loadFromPrefs()
        resetParametricBandsFromLoaded()
        if (masterEnabled) AudioProcessingManager.applyProfile(buildProfile())
    }

    private fun resetParametricBandsFromLoaded() {
        val stored = prefs.getParametricBands()
        parametricBands.clear()
        if (stored.size == bandCount) parametricBands.addAll(stored) else resetParametricBandsInMemory()
    }

    fun resetAllAudioSettings() {
        eqEnabled = false
        bandCount = 12
        gainRangeDb = 15f
        singleBandAdjustment = false
        eqValues.clear()
        repeat(12) { eqValues.add(0f) }
        resetParametricBandsInMemory()
        bassBoostEnabled = false
        bassBoostGain = 0f
        bassBoostFrequency = 60
        balanceEnabled = false
        balanceValue = 0f
        compressorEnabled = false
        loudnessEnabled = false
        loudnessValue = 0f
        limiterEnabled = false
        limiterThreshold = -3f
        limiterRatio = 10f
        limiterAttack = 10f
        limiterRelease = 200f
        limiterPostGain = 0f
        limiterAutoGain = true
        noiseGateEnabled = false
        noiseGateThreshold = -60f
        noiseGateRatio = 20f
        noiseGateAttack = 10f
        noiseGateRelease = 100f
        noiseGateHold = 50f
        noiseGateKnee = 0f
        noiseGatePreGain = 0f
        noiseGatePostGain = 0f
        noiseGateExpanderThreshold = -90f
        noiseGateExpanderRatio = 0.5f
        noiseGateCutoff = 20f
        hapticEnabled = false
        reverbEnabled = false
        reverbPreset = 0
        virtualizerEnabled = false
        virtualizerStrength = 0f
        virtualizerMode = 0
        numberOfMBCBands = 1
        currentPresetName = "Flat"
        activeProfileId = null
        currentProfileName = ""
        saveToPrefs()
        if (masterEnabled) AudioProcessingManager.applyProfile(buildProfile())
    }

    fun buildProfile(): EqualizerProfile = EqualizerProfile(
        id = activeProfileId ?: "",
        name = currentProfileName,
        presetName = currentPresetName,
        isEqualizerEnabled = eqEnabled,
        equalizerValues = eqValues.toMutableList(),
        isBassBoostEnabled = bassBoostEnabled,
        bassBoostGain = bassBoostGain,
        bassBoostFrequency = bassBoostFrequency,
        isBalanceEnabled = balanceEnabled,
        balanceValue = balanceValue,
        isCompressorEnabled = compressorEnabled,
        loudnessValue = loudnessValue,
        isLoudnessEnabled = loudnessEnabled,
        isVirtualizerEnabled = virtualizerEnabled,
        virtualizerStrength = virtualizerStrength,
        isLimiterEnabled = limiterEnabled,
        limiterThreshold = limiterThreshold,
        limiterRatio = limiterRatio,
        limiterAttackTime = limiterAttack,
        limiterReleaseTime = limiterRelease,
        limiterPostGain = limiterPostGain,
        limiterAutoGain = limiterAutoGain,
        isNoiseGateEnabled = noiseGateEnabled,
        noiseGateThreshold = noiseGateThreshold,
        noiseGateRatio = noiseGateRatio,
        noiseGateAttackTime = noiseGateAttack,
        noiseGateReleaseTime = noiseGateRelease,
        noiseGateHoldTime = noiseGateHold,
        noiseGateKneeWidth = noiseGateKnee,
        noiseGatePreGain = noiseGatePreGain,
        noiseGatePostGain = noiseGatePostGain,
        noiseGateExpanderThreshold = noiseGateExpanderThreshold,
        noiseGateExpanderRatio = noiseGateExpanderRatio,
        noiseGateCutoffFrequency = noiseGateCutoff,
        isHapticGeneratorEnabled = hapticEnabled,
        isReverbEnabled = reverbEnabled,
        virtualizerMode = virtualizerMode,
        reverbPreset = reverbPreset,
        numberofMBCBands = numberOfMBCBands,
        parametricBands = parametricBands.toMutableList(),
        volumeValue = volumeValue,
        applyAutomatically = profiles.firstOrNull { it.id == activeProfileId }?.applyAutomatically ?: false,
        deviceTypes = profiles.firstOrNull { it.id == activeProfileId }?.deviceTypes?.toMutableList() ?: mutableListOf(),
        eqGainRangeDb = gainRangeDb
    )
}
