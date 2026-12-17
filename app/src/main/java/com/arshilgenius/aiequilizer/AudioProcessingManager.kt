package com.arshilgenius.aiequilizer

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.HapticGenerator
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object AudioProcessingManager {

    private const val TAG = "AudioProcessingManager"

    val SUPPORTED_BAND_COUNTS = intArrayOf(5, 7, 10, 12, 15, 18, 21, 24, 27, 30, 31)

    fun getFrequencyBands(bands: Int): List<Float> {
        if (bands <= 0) return listOf(60f, 230f, 910f, 3000f, 14000f)
        fun defaultLog(): List<Float> {
            val ratio = 16000.0 / 30.0
            return List(bands) { i ->
                val t = if (bands > 1) i.toDouble() / (bands - 1).toDouble() else 0.0
                (30.0 * Math.pow(ratio, t)).toFloat()
            }
        }
        return when (bands) {
            5 -> listOf(60f, 230f, 910f, 3000f, 14000f)
            7 -> listOf(63f, 160f, 400f, 1000f, 2000f, 6000f, 16000f)
            10 -> listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
            15 -> listOf(25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f, 1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 16000f)
            18 -> listOf(20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 250f, 400f, 630f, 1000f, 2000f, 4000f, 8000f, 16000f)
            21 -> listOf(20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f, 315f, 400f, 630f, 1000f, 1600f, 2500f, 4000f, 8000f, 16000f)
            24 -> listOf(20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f, 2500f, 4000f, 8000f, 16000f)
            27 -> listOf(20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f, 2000f, 2500f, 3150f, 4000f, 8000f, 12500f, 16000f)
            30 -> listOf(20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f, 2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 16000f, 20000f)
            31 -> listOf(20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f, 2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f)
            else -> defaultLog()
        }
    }

    @Volatile private var initialized = false

    private var dynamicsProcessor: DynamicsProcessing? = null
    private var virtualizer: Virtualizer? = null
    private var environmentalReverb: EnvironmentalReverb? = null
    private var hapticGenerator: HapticGenerator? = null
    private var eqBands: Int = 12
    private var activeSessionId: Int = 0
    private var activePackage: String = ""
    private var contextRef: Context? = null
    private var initEqBands: Int = -1
    private var initMbcBands: Int = -1

    private val effectMutex = Mutex()
    private val scope = CoroutineScope(Dispatchers.Main)

    @Volatile private var masterEnabled: Boolean = false
    @Volatile private var eqEnabled: Boolean = false
    @Volatile private var eqValues: List<Float> = List(12) { 0f }
    @Volatile private var parametricBands: List<ParametricBand> = emptyList()
    @Volatile private var eqGainRangeDb: Float = 15f
    @Volatile private var bassBoostEnabled: Boolean = false
    @Volatile private var bassBoostGain: Float = 0f
    @Volatile private var bassBoostFrequency: Int = 60
    @Volatile private var balanceEnabled: Boolean = false
    @Volatile private var balanceValue: Float = 0f
    @Volatile private var compressorEnabled: Boolean = false
    @Volatile private var loudnessValue: Float = 0f
    @Volatile private var loudnessEnabled: Boolean = false
    @Volatile private var limiterEnabled: Boolean = false
    @Volatile private var limiterThreshold: Float = -3f
    @Volatile private var limiterRatio: Float = 10f
    @Volatile private var limiterAttackTime: Float = 10f
    @Volatile private var limiterReleaseTime: Float = 200f
    @Volatile private var limiterPostGain: Float = 0f
    @Volatile private var limiterAutoGain: Boolean = true
    @Volatile private var noiseGateEnabled: Boolean = false
    @Volatile private var noiseGateThreshold: Float = -60f
    @Volatile private var noiseGateRatio: Float = 20f
    @Volatile private var noiseGateAttackTime: Float = 10f
    @Volatile private var noiseGateReleaseTime: Float = 100f
    @Volatile private var noiseGateHoldTime: Float = 50f
    @Volatile private var noiseGateKneeWidth: Float = 0f
    @Volatile private var noiseGatePreGain: Float = 0f
    @Volatile private var noiseGatePostGain: Float = 0f
    @Volatile private var noiseGateExpanderThreshold: Float = -90f
    @Volatile private var noiseGateExpanderRatio: Float = 0.5f
    @Volatile private var noiseGateCutoffFrequency: Float = 20f
    @Volatile private var reverbEnabled: Boolean = false
    @Volatile private var reverbPreset: Int = 0
    @Volatile private var virtualizerEnabled: Boolean = false
    @Volatile private var virtualizerStrength: Float = 0f
    @Volatile private var virtualizerMode: Int = 0
    @Volatile private var hapticEnabled: Boolean = false
    @Volatile private var numberOfMBCBands: Int = 1
    @Volatile private var volumeValue: Float = 1f

    private var playbackCallback: AudioManager.AudioPlaybackCallback? = null
    private var audioManagerRef: AudioManager? = null

    val supportsHapticGenerator: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { HapticGenerator.isAvailable() }.getOrDefault(false)

    val supportsReverb: Boolean
        get() = runCatching {
            AudioEffect.queryEffects()?.any { it.type == AudioEffect.EFFECT_TYPE_ENV_REVERB } == true
        }.getOrDefault(false)

    val isInitialized: Boolean get() = initialized
    val sessionId: Int get() = activeSessionId
    val connectedPackage: String get() = activePackage
    val isAnyEffectEnabled: Boolean get() = anyEffectEnabled()

    fun anyEffectEnabled(): Boolean =
        masterEnabled && (eqEnabled || bassBoostEnabled || balanceEnabled || compressorEnabled ||
            loudnessEnabled || limiterEnabled || noiseGateEnabled || reverbEnabled ||
            virtualizerEnabled || hapticEnabled)

    fun attachContext(context: Context) {
        contextRef = context.applicationContext
    }

    fun connectViewModel(viewModel: MainViewModel) {
        applyProfile(viewModel.buildProfile())
        if (contextRef != null) refreshPlayerDetection()
    }

    fun applyProfile(profile: EqualizerProfile) {
        val profileBands = profile.equalizerValues.size
        if (profileBands > 0 && profileBands != eqBands) {
            eqBands = profileBands
            releaseEffectsLocked()
        }
        eqEnabled = profile.isEqualizerEnabled
        eqValues = profile.equalizerValues.toList()
        parametricBands = profile.parametricBands.toList()
        eqGainRangeDb = profile.eqGainRangeDb ?: 15f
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
        limiterAttackTime = profile.limiterAttackTime
        limiterReleaseTime = profile.limiterReleaseTime
        limiterPostGain = profile.limiterPostGain
        limiterAutoGain = profile.limiterAutoGain
        noiseGateEnabled = profile.isNoiseGateEnabled
        noiseGateThreshold = profile.noiseGateThreshold
        noiseGateRatio = profile.noiseGateRatio
        noiseGateAttackTime = profile.noiseGateAttackTime
        noiseGateReleaseTime = profile.noiseGateReleaseTime
        noiseGateKneeWidth = profile.noiseGateKneeWidth
        noiseGatePreGain = profile.noiseGatePreGain
        noiseGatePostGain = profile.noiseGatePostGain
        noiseGateExpanderThreshold = profile.noiseGateExpanderThreshold
        noiseGateExpanderRatio = profile.noiseGateExpanderRatio
        noiseGateCutoffFrequency = profile.noiseGateCutoffFrequency
        hapticEnabled = profile.isHapticGeneratorEnabled == true
        reverbEnabled = profile.isReverbEnabled == true
        virtualizerMode = profile.virtualizerMode ?: 0
        reverbPreset = profile.reverbPreset ?: 0
        numberOfMBCBands = profile.numberofMBCBands
        volumeValue = profile.volumeValue
        applyAllEffectParams()
    }

    fun updateMasterEnabled(enabled: Boolean) {
        masterEnabled = enabled
        if (enabled) applyAllEffectParams() else releaseEffects()
    }

    fun updateEqBandValues(values: List<Float>, enabled: Boolean) {
        eqValues = values
        eqEnabled = enabled
        applyAllEffectParams()
    }

    fun updateEqConfiguration(bands: Int, values: List<Float>, enabled: Boolean, gainRangeDb: Float, bandsList: List<ParametricBand>) {
        if (eqBands != bands) {
            eqBands = bands
            releaseEffects()
        }
        eqValues = values
        eqEnabled = enabled
        eqGainRangeDb = gainRangeDb
        parametricBands = bandsList
        applyAllEffectParams()
    }

    fun updateBassBoost(enabled: Boolean, gain: Float, frequency: Int) {
        bassBoostEnabled = enabled
        bassBoostGain = gain
        bassBoostFrequency = frequency
        applyAllEffectParams()
    }

    fun updateBalance(enabled: Boolean, balance: Float) {
        balanceEnabled = enabled
        balanceValue = balance
        applyAllEffectParams()
    }

    fun updateCompressor(enabled: Boolean) {
        compressorEnabled = enabled
        if (enabled) noiseGateEnabled = false
        applyAllEffectParams()
    }

    fun updateLoudness(enabled: Boolean, gain: Float) {
        loudnessEnabled = enabled
        loudnessValue = gain
        applyAllEffectParams()
    }

    fun updateLimiter(enabled: Boolean, data: LimiterData) {
        limiterEnabled = enabled
        limiterThreshold = data.threshold
        limiterRatio = data.ratio
        limiterAttackTime = data.attackTime
        limiterReleaseTime = data.releaseTime
        limiterPostGain = data.postGain
        limiterAutoGain = data.autoGainEnabled
        applyAllEffectParams()
    }

    fun updateNoiseGate(enabled: Boolean, data: NoiseGateData) {
        noiseGateEnabled = enabled
        if (enabled) compressorEnabled = false
        noiseGateThreshold = data.threshold
        noiseGateRatio = data.ratio
        noiseGateAttackTime = data.attackTime
        noiseGateReleaseTime = data.releaseTime
        noiseGateHoldTime = data.holdTime
        noiseGateKneeWidth = data.kneeWidth
        noiseGatePreGain = data.preGain
        noiseGatePostGain = data.postGain
        noiseGateExpanderThreshold = data.expanderThreshold
        noiseGateExpanderRatio = data.expanderRatio
        noiseGateCutoffFrequency = data.cutoffFrequency
        applyAllEffectParams()
    }

    fun updateReverb(enabled: Boolean, preset: Int) {
        reverbEnabled = enabled
        reverbPreset = preset
        scope.launch {
            effectMutex.withLock { updateReverbLocked() }
        }
    }

    fun updateVirtualizer(enabled: Boolean, strength: Float, mode: Int) {
        virtualizerEnabled = enabled
        virtualizerStrength = strength
        virtualizerMode = mode
        scope.launch {
            effectMutex.withLock { updateVirtualizerLocked() }
        }
    }

    fun updateHapticGenerator(enabled: Boolean) {
        hapticEnabled = enabled
        scope.launch {
            effectMutex.withLock { updateHapticGeneratorLocked() }
        }
    }

    fun updateEqBands(bands: Int) {
        if (eqBands == bands) return
        eqBands = bands
        releaseEffects()
        applyAllEffectParams()
    }

    fun setEqGainRange(rangeDb: Float) {
        eqGainRangeDb = rangeDb
        applyAllEffectParams()
    }

    fun updateParametricBands(bands: List<ParametricBand>) {
        parametricBands = bands
        applyAllEffectParams()
    }

    private fun currentMbcBands(): Int = if (compressorEnabled) 3 else 1

    private fun initializeEffectsLocked(sessionId: Int) {
        val channels = 2
        val mbcBands = currentMbcBands()
        try {
            val config = DynamicsProcessing.Config.Builder(
                0,
                channels,
                true,
                eqBands,
                true,
                mbcBands,
                false,
                0,
                true
            ).build()
            dynamicsProcessor = DynamicsProcessing(0, sessionId, config)
        } catch (t: Throwable) {
            dynamicsProcessor = null
        }
        runCatching {
            virtualizer?.release()
            virtualizer = Virtualizer(0, sessionId)
        }
        initEqBands = eqBands
        initMbcBands = mbcBands
        initialized = dynamicsProcessor != null
        applyAllEffectParamsLocked()
    }

    fun applyAllEffectParams() {
        if (!masterEnabled) {
            releaseEffects()
            return
        }
        val session = activeSessionId
        if (session == 0) return
        scope.launch {
            effectMutex.withLock {
                if (!initialized || dynamicsProcessor == null ||
                    initEqBands != eqBands || initMbcBands != currentMbcBands()
                ) {
                    releaseEffectsLocked()
                    initializeEffectsLocked(session)
                    return@withLock
                }
                applyAllEffectParamsLocked()
            }
        }
    }

    private fun applyAllEffectParamsLocked() {
        val dp = dynamicsProcessor ?: return
        val gainRange = eqGainRangeDb.coerceIn(6f, 60f)
        val minGain = -gainRange
        val maxGain = gainRange

        val defaultFreqs = getFrequencyBands(eqBands)
        val freqs: List<Float> = if (parametricBands.isNotEmpty()) {
            val custom = parametricBands.take(eqBands).map { it.freqHz.coerceIn(20f, 20000f) }
            if (custom.size < eqBands) {
                custom + defaultFreqs.drop(custom.size).let { rest ->
                    if (custom.size + rest.size < eqBands) {
                        rest + List(eqBands - custom.size - rest.size) { 1000f }
                    } else rest.take(eqBands - custom.size)
                }
            } else custom
        } else defaultFreqs

        if (freqs.isEmpty() || eqBands <= 0) return

        var values = eqValues.toMutableList()
        while (values.size < eqBands) values.add(0f)
        if (values.size > eqBands) values = values.take(eqBands).toMutableList()
        if (!eqEnabled) values = MutableList(eqBands) { 0f }

        var bassIndex = -1
        var bassOffset = 0f
        if (bassBoostEnabled) {
            val target = bassBoostFrequency.toFloat()
            var idx = 0
            while (idx < freqs.size && freqs[idx] < target) idx++
            bassIndex = if (idx >= freqs.size) freqs.lastIndex else idx
            bassOffset = (bassBoostGain / 100f * 22f) / 2f
        }

        updateVirtualizerLocked()

        var leftOffset = 0f
        var rightOffset = 0f
        if (balanceEnabled) {
            val b = balanceValue.coerceIn(-50f, 50f)
            if (b > 0f) {
                leftOffset = -(b / 50f * 15f)
            } else if (b < 0f) {
                rightOffset = -((-b) / 50f * 15f)
            }
        }

        for (i in 0 until eqBands) {
            var gain = values[i]
            if (i == bassIndex) gain += bassOffset
            gain = gain.coerceIn(minGain, maxGain)
            if (balanceEnabled) {
                val leftGain = (gain + leftOffset).coerceIn(minGain, maxGain)
                val rightGain = (gain + rightOffset).coerceIn(minGain, maxGain)
                dp.setPreEqBandByChannelIndex(0, i, DynamicsProcessing.EqBand(true, freqs[i], leftGain))
                dp.setPreEqBandByChannelIndex(1, i, DynamicsProcessing.EqBand(true, freqs[i], rightGain))
            } else {
                dp.setPreEqBandAllChannelsTo(i, DynamicsProcessing.EqBand(true, freqs[i], gain))
            }
        }

        val inputGain = if (loudnessEnabled) loudnessValue else 0f
        dp.setInputGainbyChannel(0, inputGain)
        dp.setInputGainbyChannel(1, inputGain)

        if (limiterEnabled) {
            val autoPostGain = if (limiterAutoGain) {
                ((1f - 1f / limiterRatio.coerceAtLeast(0.001f)) * kotlin.math.abs(limiterThreshold)).coerceIn(0f, 12f)
            } else limiterPostGain
            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                limiterAttackTime,
                limiterReleaseTime,
                limiterRatio,
                limiterThreshold,
                autoPostGain
            )
            dp.setLimiterAllChannelsTo(limiter)
        } else {
            dp.setLimiterAllChannelsTo(
                DynamicsProcessing.Limiter(true, false, 0, 10f, 100f, 10f, -6f, 0f)
            )
        }

        if (noiseGateEnabled) {
            val band = DynamicsProcessing.MbcBand(
                true,
                noiseGateCutoffFrequency,
                noiseGateAttackTime,
                noiseGateReleaseTime,
                noiseGateRatio,
                noiseGateThreshold,
                noiseGateKneeWidth,
                noiseGateExpanderThreshold,
                noiseGateExpanderRatio,
                noiseGatePreGain,
                noiseGatePostGain
            )
            dp.setMbcBandAllChannelsTo(0, band)
        } else if (compressorEnabled) {
            val band0 = DynamicsProcessing.MbcBand(
                true, 200f, 15f, 250f, 5f, -20f, 5f, -90f, 1f, 0f, 8f
            )
            val band1 = DynamicsProcessing.MbcBand(
                true, 5000f, 10f, 200f, 3f, -25f, 4f, -90f, 1f, 0f, 4f
            )
            val band2 = DynamicsProcessing.MbcBand(
                true, 20000f, 5f, 150f, 4f, -30f, 3f, -90f, 1f, 0f, 7f
            )
            dp.setMbcBandAllChannelsTo(0, band0)
            dp.setMbcBandAllChannelsTo(1, band1)
            dp.setMbcBandAllChannelsTo(2, band2)
        } else {
            val disabled = DynamicsProcessing.MbcBand(
                false, 20f, 10f, 100f, 2f, -60f, 0f, -90f, 0.5f, 0f, 0f
            )
            dp.setMbcBandAllChannelsTo(0, disabled)
            if (numberOfMBCBands > 1) {
                dp.setMbcBandAllChannelsTo(1, disabled)
                dp.setMbcBandAllChannelsTo(2, disabled)
            }
        }
        updateReverbLocked()
        updateHapticGeneratorLocked()
    }

    private fun updateReverbLocked() {
        val session = activeSessionId
        if (session == 0) return
        if (environmentalReverb == null && reverbEnabled && supportsReverb) {
            runCatching { environmentalReverb = EnvironmentalReverb(0, session) }
            runCatching {
                environmentalReverb?.roomHFLevel = -2000
                environmentalReverb?.reverbDelay = 20
                environmentalReverb?.reflectionsLevel = -1500
                environmentalReverb?.reflectionsDelay = 10
            }
        }
        val reverb = environmentalReverb ?: return
        try {
            if (!reverbEnabled) {
                reverb.enabled = false
                return
            }
            val p: IntArray = when (reverbPreset) {
                1 -> intArrayOf(-2000, 1000, -2000, 800, 700, 800)
                2 -> intArrayOf(-300, 1500, -300, 1000, 1000, 1000)
                3 -> intArrayOf(-400, 2500, -400, 600, 800, 500)
                4 -> intArrayOf(-500, 1800, -700, 700, 700, 600)
                5 -> intArrayOf(-200, 4500, -100, 500, 900, 400)
                6 -> intArrayOf(-800, 1200, -1000, 800, 600, 700)
                else -> intArrayOf(-2000, 1000, -2000, 800, 700, 800)
            }
            reverb.roomLevel = p[0].toShort()
            reverb.decayTime = p[1]
            reverb.reverbLevel = p[2].toShort()
            reverb.density = p[3].toShort()
            reverb.diffusion = p[4].toShort()
            reverb.decayHFRatio = p[5].toShort()
            if (reverbPreset == 0) {
                reverb.reverbLevel = -6000
                reverb.reflectionsLevel = -6000
            }
            reverb.enabled = true
        } catch (t: Throwable) {
            environmentalReverb = null
        }
    }

    private fun updateVirtualizerLocked() {
        val session = activeSessionId
        if (session == 0) return
        val v = virtualizer ?: runCatching { Virtualizer(0, session).also { virtualizer = it } }.getOrNull() ?: return
        try {
            if (!virtualizerEnabled) {
                v.enabled = false
                return
            }
            val strength = (virtualizerStrength * 10f).toInt().coerceIn(0, 1000).toShort()
            v.setStrength(strength)
            val forced = when (virtualizerMode) {
                1 -> 2
                2 -> 3
                else -> 1
            }
            runCatching { v.forceVirtualizationMode(forced) }
            v.enabled = true
        } catch (t: Throwable) {
            virtualizer = null
        }
    }

    private fun updateHapticGeneratorLocked() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val session = activeSessionId
        if (session == 0) return
        try {
            if (supportsHapticGenerator) {
                if (hapticGenerator == null) hapticGenerator = HapticGenerator.create(session)
                hapticGenerator?.setEnabled(hapticEnabled)
            }
        } catch (t: Throwable) {
            hapticGenerator = null
        }
    }

    private fun releaseEffectsLocked() {
        runCatching { dynamicsProcessor?.enabled = false; dynamicsProcessor?.release() }
        runCatching { virtualizer?.enabled = false; virtualizer?.release() }
        runCatching { environmentalReverb?.enabled = false; environmentalReverb?.release() }
        runCatching { hapticGenerator?.setEnabled(false); hapticGenerator?.release() }
        dynamicsProcessor = null
        virtualizer = null
        environmentalReverb = null
        hapticGenerator = null
        initialized = false
        initEqBands = -1
        initMbcBands = -1
    }

    fun releaseEffects() {
        releaseEffectsLocked()
    }

    fun cleanup() {
        unregisterPlaybackCallback()
        releaseEffectsLocked()
        activeSessionId = 0
        activePackage = ""
    }

    fun disableAllEffectsFromNotification() {
        masterEnabled = false
        releaseEffectsLocked()
    }

    fun refreshPlayerDetection() {
        val ctx = contextRef ?: return
        unregisterPlaybackCallback()
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManagerRef = am
        val callback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
                handlePlaybackConfigs(configs)
            }
        }
        playbackCallback = callback
        runCatching { am.registerAudioPlaybackCallback(callback, null) }
    }

    private fun unregisterPlaybackCallback() {
        val am = audioManagerRef ?: return
        playbackCallback?.let { runCatching { am.unregisterAudioPlaybackCallback(it) } }
        playbackCallback = null
    }

    fun handlePlaybackConfigs(configs: List<AudioPlaybackConfiguration>) {
        val active = configs.firstOrNull { playbackBoolean(it, "isActive") ?: true }
        if (active == null) {
            activeSessionId = 0
            activePackage = ""
            releaseEffects()
            return
        }
        val sessionId = playbackInt(active, "getAudioSessionId")
            ?: playbackInt(active, "getSessionId")
        if (sessionId != null && sessionId != 0) activeSessionId = sessionId
        activePackage = extractPackageName(active) ?: activePackage
        if (masterEnabled && activeSessionId != 0) applyAllEffectParams()
    }

    private fun playbackInt(config: AudioPlaybackConfiguration, method: String): Int? =
        runCatching { config.javaClass.getMethod(method).invoke(config) as? Int }.getOrNull()

    private fun playbackBoolean(config: AudioPlaybackConfiguration, method: String): Boolean? =
        runCatching { config.javaClass.getMethod(method).invoke(config) as? Boolean }.getOrNull()

    private fun extractPackageName(config: AudioPlaybackConfiguration): String? {
        val ctx = contextRef ?: return null
        val uid = playbackInt(config, "getClientUid") ?: return null
        if (uid < 0) return null
        return runCatching {
            ctx.packageManager.getPackagesForUid(uid)?.firstOrNull()
        }.getOrNull()
    }

    fun setActivePlaybackFromListener(packageName: String) {
        activePackage = packageName
        if (activeSessionId != 0 && masterEnabled) applyAllEffectParams()
    }

    fun setActivePlaybackFromListener(packageName: String, sessionId: Int) {
        activePackage = packageName
        activeSessionId = sessionId
        if (masterEnabled) applyAllEffectParams()
    }

    fun updateSessionId(sessionId: Int, packageName: String) {
        activeSessionId = sessionId
        activePackage = packageName
        if (masterEnabled) {
            releaseEffects()
            applyAllEffectParams()
        }
    }

    fun canStartForegroundService(context: Context): Boolean = true

    fun startAudioProcessingService(context: Context) {
        val intent = Intent(context, AudioProcessingService::class.java)
        runCatching { context.startForegroundService(intent) }
    }

    fun stopAudioProcessingService(context: Context) {
        val intent = Intent(context, AudioProcessingService::class.java)
        intent.action = AudioProcessingService.ACTION_STOP
        runCatching { context.startService(intent) }
    }
}
