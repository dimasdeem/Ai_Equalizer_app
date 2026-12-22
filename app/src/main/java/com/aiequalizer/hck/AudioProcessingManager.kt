package com.aiequalizer.hck

import android.content.Context
import android.content.Intent
import android.media.audiofx.DynamicsProcessing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class DspStatus(
    val active: Boolean = false,
    val failed: Boolean = false,
    val sessionId: Int = 0,
    val message: String = "Inactive",
    val frameDurationMs: Int = 0,
    val requestedFrameDurationMs: Int = 0,
    val frameFallbackUsed: Boolean = false
)

private data class EffectAttempt(
    val mbcInUse: Boolean,
    val frameDurationMs: Int,
    val frameFallbackUsed: Boolean
)

private data class EffectAttemptResult(
    val success: Boolean,
    val failureMessage: String = "",
    val failedStage: String = ""
)

object AudioProcessingManager {

    const val BAND_COUNT = 31
    const val MIN_GAIN = -48f
    const val MAX_GAIN = 48f
    private const val EFFECT_PRIORITY = 1000
    private const val HIGH_BAND_TAPER_START_HZ = 1000f
    private const val HIGH_BAND_TAPER_END_HZ = 12500f
    private const val HIGH_BAND_TAPER_START_FACTOR = 0.85f
    private const val HIGH_BAND_TAPER_END_FACTOR = 0.50f
    // 50 ms = one full 20 Hz period (lowest band): better low-frequency resolution,
    // at the cost of higher latency and slower limiter/Noise Gate response.
    const val PREFERRED_FRAME_DURATION_MS = 50
    private const val DEFAULT_FRAME_DURATION_MS = 10
    const val LIMITER_MIN_THRESHOLD = -30f
    const val LIMITER_MAX_THRESHOLD = 0f
    const val LIMITER_MIN_ATTACK = 0.1f
    const val LIMITER_MAX_ATTACK = 100f
    const val LIMITER_MIN_RELEASE = 10f
    const val LIMITER_MAX_RELEASE = 1000f
    const val LIMITER_MIN_RATIO = 1f
    const val LIMITER_MAX_RATIO = 20f
    const val LIMITER_MIN_POST_GAIN = -12f
    const val LIMITER_MAX_POST_GAIN = 12f
    const val LIMITER_DEFAULT_THRESHOLD = -3f
    const val LIMITER_DEFAULT_ATTACK = 10f
    const val LIMITER_DEFAULT_RELEASE = 200f
    const val LIMITER_DEFAULT_RATIO = 10f
    const val LIMITER_DEFAULT_POST_GAIN = 0f
    const val NOISE_GATE_MIN_THRESHOLD = -90f
    const val NOISE_GATE_MAX_THRESHOLD = 0f
    const val NOISE_GATE_MIN_CUTOFF = 20f
    const val NOISE_GATE_MAX_CUTOFF = 20000f
    const val NOISE_GATE_MIN_ATTACK = 0f
    const val NOISE_GATE_MAX_ATTACK = 1000f
    const val NOISE_GATE_MIN_RELEASE = 0f
    const val NOISE_GATE_MAX_RELEASE = 5000f
    const val NOISE_GATE_MIN_HOLD = 0f
    const val NOISE_GATE_MAX_HOLD = 10000f
    const val NOISE_GATE_MIN_RATIO = 1f
    const val NOISE_GATE_MAX_RATIO = 200f
    const val NOISE_GATE_MIN_KNEE = -96f
    const val NOISE_GATE_MAX_KNEE = 0f
    const val NOISE_GATE_MIN_EXPANDER_THRESHOLD = -120f
    const val NOISE_GATE_MAX_EXPANDER_THRESHOLD = -20f
    const val NOISE_GATE_MIN_EXPANDER_RATIO = 0.1f
    const val NOISE_GATE_MAX_EXPANDER_RATIO = 1f
    const val NOISE_GATE_MIN_PRE_GAIN = -12f
    const val NOISE_GATE_MAX_PRE_GAIN = 12f
    const val NOISE_GATE_MIN_POST_GAIN = -12f
    const val NOISE_GATE_MAX_POST_GAIN = 12f
    const val NOISE_GATE_DEFAULT_THRESHOLD = -60f
    const val NOISE_GATE_DEFAULT_CUTOFF = 20f
    const val NOISE_GATE_DEFAULT_ATTACK = 10f
    const val NOISE_GATE_DEFAULT_RELEASE = 100f
    const val NOISE_GATE_DEFAULT_HOLD = 200f
    const val NOISE_GATE_DEFAULT_RATIO = 20f
    const val NOISE_GATE_DEFAULT_KNEE = -96f
    const val NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD = -90f
    const val NOISE_GATE_DEFAULT_EXPANDER_RATIO = 0.5f
    const val NOISE_GATE_DEFAULT_PRE_GAIN = 0f
    const val NOISE_GATE_DEFAULT_POST_GAIN = 0f

    val FREQUENCIES: List<Float> = listOf(
        20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
        200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
        2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
    )

    private val gains = FloatArray(BAND_COUNT)
    private var processor: DynamicsProcessing? = null
    private var processorSessionId: Int? = null
    private var dspEnabled = false
    @Volatile private var activeSessionId = 0
    @Volatile private var sessionListenerRef: ((Int) -> Unit)? = null
    private var activePackage = ""
    private var contextRef: Context? = null
    private var limiterEnabled = false
    private var limiterThreshold = LIMITER_DEFAULT_THRESHOLD
    private var limiterAttackTime = LIMITER_DEFAULT_ATTACK
    private var limiterReleaseTime = LIMITER_DEFAULT_RELEASE
    private var limiterRatio = LIMITER_DEFAULT_RATIO
    private var limiterPostGain = LIMITER_DEFAULT_POST_GAIN
    private var processorMbcInUse = false
    private var eqStageOk = false
    private var noiseGateStageOk = false
    private var limiterStageOk = false
    private var lastFailedStage = ""
    private var processorFrameDurationMs = 0
    private var processorRequestedFrameDurationMs = 0
    private var processorFrameFallbackUsed = false
    private var processorActiveNote = ""
    private var noiseGateEnabled = false
    private var noiseGateThreshold = NOISE_GATE_DEFAULT_THRESHOLD
    private var noiseGateCutoffFrequency = NOISE_GATE_DEFAULT_CUTOFF
    private var noiseGateAttackTime = NOISE_GATE_DEFAULT_ATTACK
    private var noiseGateReleaseTime = NOISE_GATE_DEFAULT_RELEASE
    private var noiseGateHoldTime = NOISE_GATE_DEFAULT_HOLD
    private var noiseGateRatio = NOISE_GATE_DEFAULT_RATIO
    private var noiseGateKneeWidth = NOISE_GATE_DEFAULT_KNEE
    private var noiseGateExpanderThreshold = NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD
    private var noiseGateExpanderRatio = NOISE_GATE_DEFAULT_EXPANDER_RATIO
    private var noiseGatePreGain = NOISE_GATE_DEFAULT_PRE_GAIN
    private var noiseGatePostGain = NOISE_GATE_DEFAULT_POST_GAIN

    var dspStatus by mutableStateOf(DspStatus())
        private set

    val currentSession: Int
        get() = activeSessionId

    fun getFrequencyBands(bands: Int): List<Float> = FREQUENCIES

    fun setSessionChangeListener(listener: ((Int) -> Unit)?) {
        sessionListenerRef = listener
    }

    @Synchronized
    fun attachContext(context: Context) {
        contextRef = context.applicationContext
    }

    @Synchronized
    fun setGains(values: List<Float>) {
        for (i in 0 until BAND_COUNT) {
            gains[i] = sanitize(values.getOrElse(i) { 0f }, MIN_GAIN, MAX_GAIN, 0f)
        }
        if (dspEnabled) {
            if (processor == null || processorSessionId != activeSessionId ||
                (noiseGateEnabled && !processorMbcInUse)
            ) {
                releaseProcessorLocked()
                createEffectLocked()
            } else {
                if (applyAllStagesLocked()) setProcessorEnabledLocked()
            }
        }
    }

    @Synchronized
    fun updateBandGain(index: Int, gain: Float) {
        if (index !in 0 until BAND_COUNT) return
        val value = sanitize(gain, MIN_GAIN, MAX_GAIN, 0f)
        gains[index] = value
        if (!dspEnabled) return
        if (processor == null || processorSessionId != activeSessionId) {
            releaseProcessorLocked()
            createEffectLocked()
            return
        }
        val p = processor ?: return
        try {
            p.setPreEqBandAllChannelsTo(
                index,
                DynamicsProcessing.EqBand(true, FREQUENCIES[index], effectiveBandGain(index, value))
            )
        } catch (t: Throwable) {
            eqStageOk = false
            lastFailedStage = "EQ"
            markFailedLocked(t, "EQ")
        }
    }

    @Synchronized
    fun setLimiter(
        enabled: Boolean,
        threshold: Float,
        attackTime: Float,
        releaseTime: Float,
        ratio: Float,
        postGain: Float
    ) {
        limiterEnabled = enabled
        limiterThreshold = sanitize(
            threshold,
            LIMITER_MIN_THRESHOLD,
            LIMITER_MAX_THRESHOLD,
            LIMITER_DEFAULT_THRESHOLD
        )
        limiterAttackTime = sanitize(
            attackTime,
            LIMITER_MIN_ATTACK,
            LIMITER_MAX_ATTACK,
            LIMITER_DEFAULT_ATTACK
        )
        limiterReleaseTime = sanitize(
            releaseTime,
            LIMITER_MIN_RELEASE,
            LIMITER_MAX_RELEASE,
            LIMITER_DEFAULT_RELEASE
        )
        limiterRatio = sanitize(ratio, LIMITER_MIN_RATIO, LIMITER_MAX_RATIO, LIMITER_DEFAULT_RATIO)
        limiterPostGain = sanitize(
            postGain,
            LIMITER_MIN_POST_GAIN,
            LIMITER_MAX_POST_GAIN,
            LIMITER_DEFAULT_POST_GAIN
        )
        if (!dspEnabled) return
        if (processor == null || processorSessionId != activeSessionId ||
            (noiseGateEnabled && !processorMbcInUse)
        ) {
            releaseProcessorLocked()
            createEffectLocked()
            return
        }
        if (applyNoiseGateLocked() && applyLimiterLocked()) {
            setProcessorEnabledLocked()
        }
    }

    @Synchronized
    fun setNoiseGate(
        enabled: Boolean,
        threshold: Float,
        cutoffFrequency: Float,
        attackTime: Float,
        releaseTime: Float,
        holdTime: Float,
        ratio: Float,
        kneeWidth: Float,
        expanderThreshold: Float,
        expanderRatio: Float,
        preGain: Float,
        postGain: Float
    ) {
        noiseGateEnabled = enabled
        noiseGateThreshold = sanitize(
            threshold,
            NOISE_GATE_MIN_THRESHOLD,
            NOISE_GATE_MAX_THRESHOLD,
            NOISE_GATE_DEFAULT_THRESHOLD
        )
        noiseGateCutoffFrequency = sanitize(
            cutoffFrequency,
            NOISE_GATE_MIN_CUTOFF,
            NOISE_GATE_MAX_CUTOFF,
            NOISE_GATE_DEFAULT_CUTOFF
        )
        noiseGateAttackTime = sanitize(
            attackTime,
            NOISE_GATE_MIN_ATTACK,
            NOISE_GATE_MAX_ATTACK,
            NOISE_GATE_DEFAULT_ATTACK
        )
        noiseGateReleaseTime = sanitize(
            releaseTime,
            NOISE_GATE_MIN_RELEASE,
            NOISE_GATE_MAX_RELEASE,
            NOISE_GATE_DEFAULT_RELEASE
        )
        noiseGateHoldTime = sanitize(
            holdTime,
            NOISE_GATE_MIN_HOLD,
            NOISE_GATE_MAX_HOLD,
            NOISE_GATE_DEFAULT_HOLD
        )
        noiseGateRatio = sanitize(
            ratio,
            NOISE_GATE_MIN_RATIO,
            NOISE_GATE_MAX_RATIO,
            NOISE_GATE_DEFAULT_RATIO
        )
        noiseGateKneeWidth = sanitize(
            kneeWidth,
            NOISE_GATE_MIN_KNEE,
            NOISE_GATE_MAX_KNEE,
            NOISE_GATE_DEFAULT_KNEE
        )
        noiseGateExpanderThreshold = sanitize(
            expanderThreshold,
            NOISE_GATE_MIN_EXPANDER_THRESHOLD,
            NOISE_GATE_MAX_EXPANDER_THRESHOLD,
            NOISE_GATE_DEFAULT_EXPANDER_THRESHOLD
        )
        noiseGateExpanderRatio = sanitize(
            expanderRatio,
            NOISE_GATE_MIN_EXPANDER_RATIO,
            NOISE_GATE_MAX_EXPANDER_RATIO,
            NOISE_GATE_DEFAULT_EXPANDER_RATIO
        )
        noiseGatePreGain = sanitize(
            preGain,
            NOISE_GATE_MIN_PRE_GAIN,
            NOISE_GATE_MAX_PRE_GAIN,
            NOISE_GATE_DEFAULT_PRE_GAIN
        )
        noiseGatePostGain = sanitize(
            postGain,
            NOISE_GATE_MIN_POST_GAIN,
            NOISE_GATE_MAX_POST_GAIN,
            NOISE_GATE_DEFAULT_POST_GAIN
        )
        if (!dspEnabled) return
        if (processor == null || processorSessionId != activeSessionId ||
            (noiseGateEnabled && !processorMbcInUse)
        ) {
            releaseProcessorLocked()
            createEffectLocked()
            return
        }
        if (applyNoiseGateLocked() && applyLimiterLocked()) {
            setProcessorEnabledLocked()
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        dspEnabled = enabled
        if (enabled) {
            if (processor == null || processorSessionId != activeSessionId ||
                (noiseGateEnabled && !processorMbcInUse)
            ) {
                releaseProcessorLocked()
                createEffectLocked()
            } else {
                if (applyAllStagesLocked()) setProcessorEnabledLocked()
            }
            startServiceLocked()
        } else {
            releaseProcessorLocked()
            updateStatusLocked(active = false, failed = false, message = "Inactive")
            stopServiceLocked()
        }
    }

    @Synchronized
    fun onSessionOpened(sessionId: Int, packageName: String) {
        if (sessionId <= 0) return
        activeSessionId = sessionId
        activePackage = packageName
        if (dspEnabled) {
            releaseProcessorLocked()
            createEffectLocked()
        } else {
            updateStatusLocked(active = false, failed = false, message = "Inactive")
        }
        sessionListenerRef?.invoke(activeSessionId)
    }

    @Synchronized
    fun onSessionClosed(sessionId: Int) {
        if (sessionId != activeSessionId) return
        releaseProcessorLocked()
        activeSessionId = 0
        activePackage = ""
        if (dspEnabled) {
            createEffectLocked()
        } else {
            updateStatusLocked(active = false, failed = false, message = "Inactive")
        }
        sessionListenerRef?.invoke(activeSessionId)
    }

    @Synchronized
    fun updateSessionId(sessionId: Int, packageName: String) {
        onSessionOpened(sessionId, packageName)
    }

    @Synchronized
    fun setActivePlaybackFromListener(packageName: String) {
        activePackage = packageName
    }

    @Synchronized
    fun setActivePlaybackFromListener(packageName: String, sessionId: Int) {
        onSessionOpened(sessionId, packageName)
    }

    @Synchronized
    fun disableAllEffectsFromNotification() {
        dspEnabled = false
        releaseProcessorLocked()
        updateStatusLocked(active = false, failed = false, message = "Disabled")
    }

    fun refreshPlayerDetection() {
    }

    private fun createEffectLocked() {
        releaseProcessorLocked()
        val attempts = mutableListOf(
            EffectAttempt(
                mbcInUse = true,
                frameDurationMs = PREFERRED_FRAME_DURATION_MS,
                frameFallbackUsed = false
            ),
            EffectAttempt(
                mbcInUse = true,
                frameDurationMs = DEFAULT_FRAME_DURATION_MS,
                frameFallbackUsed = true
            )
        )
        if (!noiseGateEnabled) {
            attempts.add(
                EffectAttempt(
                    mbcInUse = false,
                    frameDurationMs = DEFAULT_FRAME_DURATION_MS,
                    frameFallbackUsed = true
                )
            )
        }
        var longFrameFailure: String? = null
        var mbcFailure: String? = null
        var lastFailure = ""
        attempts.forEachIndexed { index, attempt ->
            val outcome = tryCreateEffectLocked(attempt)
            if (outcome.success) {
                val notes = mutableListOf<String>()
                if (attempt.frameFallbackUsed) {
                    val reason = longFrameFailure?.takeIf { it.isNotBlank() }
                    notes.add(
                        if (reason != null) {
                            "frame ${attempt.frameDurationMs} ms fallback " +
                                "(${PREFERRED_FRAME_DURATION_MS} ms attempt failed: $reason)"
                        } else {
                            "frame ${attempt.frameDurationMs} ms fallback"
                        }
                    )
                }
                if (!attempt.mbcInUse) {
                    val reason = mbcFailure?.takeIf { it.isNotBlank() }
                    notes.add(
                        if (reason != null) {
                            "Noise Gate MBC unavailable: $reason"
                        } else {
                            "Noise Gate MBC unavailable"
                        }
                    )
                }
                processorActiveNote = notes.joinToString("; ")
                updateStatusLocked(active = true, failed = false, message = "Active")
                return
            }
            lastFailure = outcome.failureMessage
            if (index == 0) longFrameFailure = outcome.failureMessage
            if (attempt.mbcInUse) mbcFailure = outcome.failureMessage
        }
        updateStatusLocked(
            active = false,
            failed = true,
            message = lastFailure.ifBlank { "DynamicsProcessing unavailable" }
        )
    }

    private fun tryCreateEffectLocked(attempt: EffectAttempt): EffectAttemptResult {
        val session = activeSessionId
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true,
                BAND_COUNT,
                attempt.mbcInUse,
                if (attempt.mbcInUse) 1 else 0,
                false,
                0,
                true
            ).setPreferredFrameDuration(attempt.frameDurationMs.toFloat()).build()
            val dp = DynamicsProcessing(EFFECT_PRIORITY, session, config)
            processor = dp
            processorSessionId = session
            processorMbcInUse = attempt.mbcInUse
            processorRequestedFrameDurationMs = attempt.frameDurationMs
            processorFrameFallbackUsed = attempt.frameFallbackUsed
            processorFrameDurationMs = runCatching {
                dp.getConfig().getPreferredFrameDuration()
            }.getOrNull()?.takeIf { it > 0f }?.toInt() ?: attempt.frameDurationMs
            lastFailedStage = ""
            if (!applyAllStagesLocked()) {
                val failure = dspStatus.message
                val stage = lastFailedStage
                releaseProcessorLocked()
                return EffectAttemptResult(false, failure, stage)
            }
            dp.setEnabled(true)
            if (!dp.hasControl()) {
                val failure = if (noiseGateEnabled) {
                    "Noise Gate: No control over DynamicsProcessing effect (session $session)"
                } else {
                    "No control over DynamicsProcessing effect (session $session)"
                }
                val stage = if (noiseGateEnabled) "Noise Gate" else ""
                releaseProcessorLocked()
                return EffectAttemptResult(false, failure, stage)
            }
            EffectAttemptResult(true)
        } catch (t: Throwable) {
            releaseProcessorLocked()
            val rawDetail = t.message?.take(120) ?: t.javaClass.simpleName
            val context = if (noiseGateEnabled) "Noise Gate" else ""
            val failure = if (context.isBlank()) rawDetail else "$context: $rawDetail"
            EffectAttemptResult(false, failure, context)
        }
    }

    private fun applyAllStagesLocked(): Boolean =
        applyAllGainsLocked() && applyNoiseGateLocked() && applyLimiterLocked()

    private fun applyAllGainsLocked(): Boolean {
        val p = processor ?: run {
            eqStageOk = false
            return false
        }
        return try {
            for (i in 0 until BAND_COUNT) {
                p.setPreEqBandAllChannelsTo(
                    i,
                    DynamicsProcessing.EqBand(true, FREQUENCIES[i], effectiveBandGain(i, gains[i]))
                )
            }
            eqStageOk = true
            true
        } catch (t: Throwable) {
            eqStageOk = false
            lastFailedStage = "EQ"
            markFailedLocked(t, "EQ")
            false
        }
    }

    private fun applyNoiseGateLocked(): Boolean {
        val p = processor ?: run {
            noiseGateStageOk = false
            return false
        }
        if (!processorMbcInUse) {
            noiseGateStageOk = !noiseGateEnabled
            if (noiseGateEnabled) {
                lastFailedStage = "Noise Gate"
                markFailedLocked(
                    IllegalStateException("MBC stage unavailable"),
                    "Noise Gate"
                )
            }
            return noiseGateStageOk
        }
        return try {
            p.setMbcAllChannelsTo(DynamicsProcessing.Mbc(true, noiseGateEnabled, 1))
            val band = if (noiseGateEnabled) {
                DynamicsProcessing.MbcBand(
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
            } else {
                DynamicsProcessing.MbcBand(
                    false,
                    20f,
                    10f,
                    100f,
                    2f,
                    -60f,
                    0f,
                    -90f,
                    0.5f,
                    0f,
                    0f
                )
            }
            p.setMbcBandAllChannelsTo(0, band)
            noiseGateStageOk = true
            true
        } catch (t: Throwable) {
            noiseGateStageOk = false
            lastFailedStage = "Noise Gate"
            markFailedLocked(t, "Noise Gate")
            false
        }
    }

    private fun applyLimiterLocked(): Boolean {
        val p = processor ?: run {
            limiterStageOk = false
            return false
        }
        return try {
            val limiter = DynamicsProcessing.Limiter(
                true,
                limiterEnabled,
                0,
                limiterAttackTime,
                limiterReleaseTime,
                limiterRatio,
                limiterThreshold,
                limiterPostGain
            )
            p.setLimiterAllChannelsTo(limiter)
            limiterStageOk = true
            true
        } catch (t: Throwable) {
            limiterStageOk = false
            lastFailedStage = "Limiter"
            markFailedLocked(t, "Limiter")
            false
        }
    }

    private fun setProcessorEnabledLocked() {
        val p = processor ?: return
        try {
            p.setEnabled(true)
            if (!p.hasControl()) {
                releaseProcessorLocked()
                updateStatusLocked(
                    active = false,
                    failed = true,
                    message = if (noiseGateEnabled) {
                        "Noise Gate: No control over DynamicsProcessing effect " +
                            "(session $activeSessionId)"
                    } else {
                        "No control over DynamicsProcessing effect (session $activeSessionId)"
                    }
                )
            } else if (eqStageOk && noiseGateStageOk && limiterStageOk) {
                updateStatusLocked(active = true, failed = false, message = "Active")
            }
        } catch (t: Throwable) {
            eqStageOk = false
            noiseGateStageOk = false
            limiterStageOk = false
            lastFailedStage = "Enable"
            markFailedLocked(t, "Enable")
        }
    }

    private fun effectiveBandGain(index: Int, gain: Float): Float {
        if (gain <= 0f) return gain
        val frequency = FREQUENCIES.getOrElse(index) { 0f }
        if (frequency < HIGH_BAND_TAPER_START_HZ || frequency > HIGH_BAND_TAPER_END_HZ) {
            return gain
        }
        val position = (
            kotlin.math.ln(frequency / HIGH_BAND_TAPER_START_HZ) /
                kotlin.math.ln(HIGH_BAND_TAPER_END_HZ / HIGH_BAND_TAPER_START_HZ)
            ).coerceIn(0f, 1f)
        val factor = HIGH_BAND_TAPER_START_FACTOR +
            (HIGH_BAND_TAPER_END_FACTOR - HIGH_BAND_TAPER_START_FACTOR) * position
        return gain * factor
    }

    private fun sanitize(value: Float, min: Float, max: Float, defaultValue: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else defaultValue

    private fun markFailedLocked(t: Throwable, context: String = "") {
        val rawDetail = t.message?.take(120) ?: t.javaClass.simpleName
        val detail = if (context.isBlank()) rawDetail else "$context: $rawDetail"
        updateStatusLocked(active = false, failed = true, message = detail)
    }

    private fun updateStatusLocked(active: Boolean, failed: Boolean, message: String) {
        val resolvedMessage = if (active && !failed && message == "Active" &&
            processorActiveNote.isNotBlank()
        ) {
            "Active (${processorActiveNote})"
        } else {
            message
        }
        dspStatus = DspStatus(
            active = active,
            failed = failed,
            sessionId = activeSessionId,
            message = resolvedMessage,
            frameDurationMs = if (active) processorFrameDurationMs else 0,
            requestedFrameDurationMs = if (active) processorRequestedFrameDurationMs else 0,
            frameFallbackUsed = active && processorFrameFallbackUsed
        )
    }

    private fun releaseProcessorLocked() {
        val p = processor
        processor = null
        processorSessionId = null
        processorMbcInUse = false
        eqStageOk = false
        noiseGateStageOk = false
        limiterStageOk = false
        lastFailedStage = ""
        processorFrameDurationMs = 0
        processorRequestedFrameDurationMs = 0
        processorFrameFallbackUsed = false
        processorActiveNote = ""
        if (p != null) {
            runCatching { p.setEnabled(false) }
            runCatching { p.release() }
        }
    }

    private fun startServiceLocked() {
        val ctx = contextRef ?: return
        runCatching {
            ctx.startForegroundService(Intent(ctx, AudioProcessingService::class.java))
        }
    }

    private fun stopServiceLocked() {
        val ctx = contextRef ?: return
        runCatching {
            ctx.stopService(Intent(ctx, AudioProcessingService::class.java))
        }
    }
}
