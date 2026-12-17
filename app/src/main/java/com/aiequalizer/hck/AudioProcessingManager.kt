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
    val message: String = "Inactive"
)

object AudioProcessingManager {

    const val BAND_COUNT = 31
    const val MIN_GAIN = -48f
    const val MAX_GAIN = 48f
    private const val EFFECT_PRIORITY = 1000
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
            gains[i] = values.getOrElse(i) { 0f }.coerceIn(MIN_GAIN, MAX_GAIN)
        }
        if (dspEnabled) {
            if (processor == null || processorSessionId != activeSessionId) {
                releaseProcessorLocked()
                createEffectLocked()
            } else {
                if (applyAllGainsLocked()) setProcessorEnabledLocked()
            }
        }
    }

    @Synchronized
    fun updateBandGain(index: Int, gain: Float) {
        if (index !in 0 until BAND_COUNT) return
        val value = gain.coerceIn(MIN_GAIN, MAX_GAIN)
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
                DynamicsProcessing.EqBand(true, FREQUENCIES[index], value)
            )
        } catch (t: Throwable) {
            markFailedLocked(t)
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
        limiterThreshold = threshold.coerceIn(LIMITER_MIN_THRESHOLD, LIMITER_MAX_THRESHOLD)
        limiterAttackTime = attackTime.coerceIn(LIMITER_MIN_ATTACK, LIMITER_MAX_ATTACK)
        limiterReleaseTime = releaseTime.coerceIn(LIMITER_MIN_RELEASE, LIMITER_MAX_RELEASE)
        limiterRatio = ratio.coerceIn(LIMITER_MIN_RATIO, LIMITER_MAX_RATIO)
        limiterPostGain = postGain.coerceIn(LIMITER_MIN_POST_GAIN, LIMITER_MAX_POST_GAIN)
        if (!dspEnabled) return
        if (processor == null || processorSessionId != activeSessionId) {
            releaseProcessorLocked()
            createEffectLocked()
            return
        }
        val p = processor ?: return
        if (applyLimiterLocked()) {
            if (!p.hasControl()) {
                releaseProcessorLocked()
                updateStatusLocked(
                    active = false,
                    failed = true,
                    message = "No control over DynamicsProcessing effect (session $activeSessionId)"
                )
            } else {
                updateStatusLocked(active = true, failed = false, message = "Active")
            }
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        dspEnabled = enabled
        if (enabled) {
            if (processor == null || processorSessionId != activeSessionId) {
                releaseProcessorLocked()
                createEffectLocked()
            } else {
                if (applyAllGainsLocked() && applyLimiterLocked()) setProcessorEnabledLocked()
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
        val session = activeSessionId
        try {
            val config = DynamicsProcessing.Config.Builder(
                0,
                2,
                true,
                BAND_COUNT,
                false,
                0,
                false,
                0,
                true
            ).build()
            val dp = DynamicsProcessing(EFFECT_PRIORITY, session, config)
            processor = dp
            processorSessionId = session
            if (!applyAllGainsLocked()) {
                releaseProcessorLocked()
                return
            }
            if (!applyLimiterLocked()) {
                releaseProcessorLocked()
                return
            }
            dp.setEnabled(true)
            if (!dp.hasControl()) {
                releaseProcessorLocked()
                updateStatusLocked(
                    active = false,
                    failed = true,
                    message = "No control over DynamicsProcessing effect (session $session)"
                )
            } else {
                updateStatusLocked(active = true, failed = false, message = "Active")
            }
        } catch (t: Throwable) {
            processor = null
            processorSessionId = null
            markFailedLocked(t)
        }
    }

    private fun applyAllGainsLocked(): Boolean {
        val p = processor ?: return false
        return try {
            for (i in 0 until BAND_COUNT) {
                p.setPreEqBandAllChannelsTo(
                    i,
                    DynamicsProcessing.EqBand(true, FREQUENCIES[i], gains[i])
                )
            }
            true
        } catch (t: Throwable) {
            markFailedLocked(t, "EQ")
            false
        }
    }

    private fun applyLimiterLocked(): Boolean {
        val p = processor ?: return false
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
            true
        } catch (t: Throwable) {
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
                    message = "No control over DynamicsProcessing effect (session $activeSessionId)"
                )
            } else {
                updateStatusLocked(active = true, failed = false, message = "Active")
            }
        } catch (t: Throwable) {
            markFailedLocked(t, "Enable")
        }
    }

    private fun markFailedLocked(t: Throwable, context: String = "") {
        val rawDetail = t.message?.take(120) ?: t.javaClass.simpleName
        val detail = if (context.isBlank()) rawDetail else "$context: $rawDetail"
        updateStatusLocked(active = false, failed = true, message = detail)
    }

    private fun updateStatusLocked(active: Boolean, failed: Boolean, message: String) {
        dspStatus = DspStatus(
            active = active,
            failed = failed,
            sessionId = activeSessionId,
            message = message
        )
    }

    private fun releaseProcessorLocked() {
        val p = processor
        processor = null
        processorSessionId = null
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
