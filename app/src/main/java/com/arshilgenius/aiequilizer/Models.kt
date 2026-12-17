package com.arshilgenius.aiequilizer

data class EqualizerData(
    var bands: Int = 12,
    var enabled: Boolean = false,
    var singleBandAdjustment: Boolean = false,
    var values: MutableList<Float> = mutableListOf()
)

data class EqualizerPreset(
    var name: String = "",
    var values: MutableList<Float> = mutableListOf()
)

data class ParametricBand(
    var freqHz: Float = 1000f,
    var gainDb: Float = 0f
)

data class BassBoostData(
    var enabled: Boolean = false,
    var frequency: Int = 60,
    var gain: Float = 0f
)

data class AudioBalanceData(
    var enabled: Boolean = false,
    var value: Float = 0f
)

data class CompressorData(
    var enabled: Boolean = false
)

data class HapticBassData(
    var enabled: Boolean = false
)

data class LimiterData(
    var enabled: Boolean = false,
    var threshold: Float = -3f,
    var ratio: Float = 10f,
    var attackTime: Float = 10f,
    var releaseTime: Float = 200f,
    var postGain: Float = 0f,
    var autoGainEnabled: Boolean = true
)

data class LoudnessData(
    var enabled: Boolean = false,
    var value: Float = 0f
)

data class NoiseGateData(
    var enabled: Boolean = false,
    var threshold: Float = -60f,
    var ratio: Float = 20f,
    var attackTime: Float = 10f,
    var releaseTime: Float = 100f,
    var holdTime: Float = 50f,
    var kneeWidth: Float = 0f,
    var preGain: Float = 0f,
    var postGain: Float = 0f,
    var expanderThreshold: Float = -90f,
    var expanderRatio: Float = 0.5f,
    var cutoffFrequency: Float = 20f
)

data class ReverbData(
    var enabled: Boolean = false,
    var preset: Int = 0
)

data class VirtualizerData(
    var enabled: Boolean = false,
    var mode: Int = 0,
    var strength: Float = 0f
)

data class HeadphoneEQSetting(
    var name: String = "",
    var values: MutableList<Float> = mutableListOf()
)

object ServiceStateManager {
    @Volatile
    var isAudioServiceRunning: Boolean = false
}

data class EqualizerProfile(
    var id: String = "",
    var name: String = "",
    var presetName: String = "",
    var isEqualizerEnabled: Boolean = true,
    var equalizerValues: MutableList<Float> = mutableListOf(),
    var isBassBoostEnabled: Boolean = false,
    var bassBoostGain: Float = 0f,
    var bassBoostFrequency: Int = 60,
    var isBalanceEnabled: Boolean = false,
    var balanceValue: Float = 0f,
    var isCompressorEnabled: Boolean = false,
    var loudnessValue: Float = 0f,
    var isLoudnessEnabled: Boolean = false,
    var isVirtualizerEnabled: Boolean = false,
    var virtualizerStrength: Float = 0f,
    var isLimiterEnabled: Boolean = false,
    var limiterThreshold: Float = -3f,
    var limiterRatio: Float = 10f,
    var limiterAttackTime: Float = 10f,
    var limiterReleaseTime: Float = 200f,
    var limiterPostGain: Float = 0f,
    var limiterAutoGain: Boolean = true,
    var isNoiseGateEnabled: Boolean = false,
    var noiseGateThreshold: Float = -60f,
    var noiseGateRatio: Float = 20f,
    var noiseGateAttackTime: Float = 10f,
    var noiseGateReleaseTime: Float = 100f,
    var noiseGateHoldTime: Float = 50f,
    var noiseGateKneeWidth: Float = 0f,
    var noiseGatePreGain: Float = 0f,
    var noiseGatePostGain: Float = 0f,
    var noiseGateExpanderThreshold: Float = -90f,
    var noiseGateExpanderRatio: Float = 0.5f,
    var noiseGateCutoffFrequency: Float = 20f,
    var isHapticGeneratorEnabled: Boolean? = false,
    var isReverbEnabled: Boolean? = false,
    var virtualizerMode: Int? = 0,
    var reverbPreset: Int? = 0,
    var numberofMBCBands: Int = 1,
    var parametricBands: MutableList<ParametricBand> = mutableListOf(),
    var volumeValue: Float = 1f,
    var applyAutomatically: Boolean = false,
    var deviceTypes: MutableList<String> = mutableListOf(),
    var eqGainRangeDb: Float? = 15f
)

data class AppSettingsData(
    var currentPresetName: String = "Flat",
    var currentProfileName: String = "",
    var customThemeBg: Int? = null,
    var customThemeSeed: Int? = null,
    var eqGainRangeDb: Float? = 15f,
    var explanatoryTextEnabled: Boolean? = true,
    var hideBandSelector: Boolean? = false,
    var hideManualEq: Boolean? = false,
    var hideSingleBandToggle: Boolean? = false,
    var keepConnectedToGlobalMix: Boolean = false,
    var keepConnectedToMusicPlayer: Boolean = false,
    var language: String = "system",
    var legacyEffects: Boolean = false,
    var metersVisualizationEnabled: Boolean? = false,
    var numberOfMBCBands: Int? = 1,
    var processingTime: Int = 10,
    var showBackgroundPill: Boolean? = true,
    var showEffectInfoLinks: Boolean? = true,
    var showPlayerPill: Boolean? = true,
    var theme: Int = ThemeMode.OLED_BLACK.value,
    var volumeSliderEnabled: Boolean? = false,
    var volumeValue: Float = 1f
)

data class BackupData(
    var appSettings: AppSettingsData? = null,
    var equalizer: EqualizerData? = null,
    var bassBoost: BassBoostData? = null,
    var audioBalance: AudioBalanceData? = null,
    var compressor: CompressorData? = null,
    var hapticBass: HapticBassData? = null,
    var limiter: LimiterData? = null,
    var loudness: LoudnessData? = null,
    var noiseGate: NoiseGateData? = null,
    var reverb: ReverbData? = null,
    var virtualizer: VirtualizerData? = null,
    var savedProfiles: MutableList<EqualizerProfile> = mutableListOf(),
    var parametricBands: MutableList<ParametricBand> = mutableListOf(),
    var customPreset: MutableList<EqualizerPreset> = mutableListOf()
)

data class AppAggregate(
    var packageName: String = "",
    var songCount: Int = 0,
    var totalDurationMs: Long = 0L
)

data class SongAggregate(
    var artist: String = "",
    var playCount: Int = 0,
    var title: String = "",
    var totalDurationMs: Long = 0L
)

data class RecapEvent(
    var album: String = "",
    var artist: String = "",
    var durationMs: Long = 0L,
    var id: String = "",
    var isLiked: Boolean = false,
    var packageName: String = "",
    var songTitle: String = "",
    var timestamp: Long = 0L
)

enum class RecapPeriod { WEEK, MONTH, YEAR, ALL_TIME }
