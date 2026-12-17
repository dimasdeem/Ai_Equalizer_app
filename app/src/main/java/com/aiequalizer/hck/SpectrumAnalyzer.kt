package com.aiequalizer.hck

import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper

class SpectrumAnalyzer {

    private val lock = Any()
    private var visualizer: Visualizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var generation = 0
    private var dispatchScheduled = false
    private var scheduledGeneration = -1
    private var pendingGeneration = -1
    private var pendingBands: List<Float>? = null
    private var pendingCallback: ((List<Float>) -> Unit)? = null

    fun start(sessionId: Int, onBands: (List<Float>) -> Unit): String? {
        release()
        val activeGeneration = synchronized(lock) {
            generation += 1
            generation
        }
        return try {
            val v = Visualizer(sessionId)
            val accepted = synchronized(lock) {
                if (generation == activeGeneration) {
                    visualizer = v
                    true
                } else {
                    false
                }
            }
            if (!accepted) {
                runCatching { v.release() }
                return "Cancelled"
            }
            val range = Visualizer.getCaptureSizeRange()
            val minSize = range.getOrNull(0) ?: 512
            val maxSize = range.getOrNull(1) ?: 1024
            val captureSize = 1024.coerceIn(minSize, maxSize)
            v.setCaptureSize(captureSize)
            val listener = object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(
                    visualizer: Visualizer?,
                    waveform: ByteArray?,
                    samplingRate: Int
                ) {
                }

                override fun onFftDataCapture(
                    visualizer: Visualizer?,
                    fft: ByteArray?,
                    samplingRate: Int
                ) {
                    if (fft == null || fft.isEmpty()) return
                    val isCurrent = synchronized(lock) {
                        generation == activeGeneration
                    }
                    if (!isCurrent) return
                    val bands = computeBands(fft, samplingRate)
                    val shouldSchedule = synchronized(lock) {
                        if (generation != activeGeneration) {
                            false
                        } else {
                            pendingGeneration = activeGeneration
                            pendingBands = bands
                            pendingCallback = onBands
                            if (!dispatchScheduled) {
                                dispatchScheduled = true
                                scheduledGeneration = activeGeneration
                                true
                            } else {
                                false
                            }
                        }
                    }
                    if (shouldSchedule) {
                        handler.post { dispatchLatest(activeGeneration) }
                    }
                }
            }
            v.setDataCaptureListener(listener, Visualizer.getMaxCaptureRate(), false, true)
            v.setEnabled(true)
            null
        } catch (t: Throwable) {
            release()
            t.message?.take(120) ?: t.javaClass.simpleName
        }
    }

    private fun dispatchLatest(activeGeneration: Int) {
        var frame: List<Float>? = null
        var callback: ((List<Float>) -> Unit)? = null
        synchronized(lock) {
            if (scheduledGeneration != activeGeneration) return
            if (generation != activeGeneration) {
                if (pendingGeneration == activeGeneration) {
                    pendingGeneration = -1
                    pendingBands = null
                    pendingCallback = null
                }
                if (scheduledGeneration == activeGeneration) {
                    dispatchScheduled = false
                    scheduledGeneration = -1
                }
                return
            }
            if (pendingGeneration != activeGeneration || pendingBands == null) {
                dispatchScheduled = false
                scheduledGeneration = -1
                return
            }
            frame = pendingBands
            callback = pendingCallback
            pendingGeneration = -1
            pendingBands = null
            pendingCallback = null
        }
        val bands = frame
        if (bands != null) {
            callback?.invoke(bands)
        }
        val reschedule = synchronized(lock) {
            if (scheduledGeneration != activeGeneration) {
                false
            } else if (generation != activeGeneration) {
                if (pendingGeneration == activeGeneration) {
                    pendingGeneration = -1
                    pendingBands = null
                    pendingCallback = null
                }
                dispatchScheduled = false
                scheduledGeneration = -1
                false
            } else if (pendingGeneration == activeGeneration && pendingBands != null) {
                true
            } else {
                dispatchScheduled = false
                scheduledGeneration = -1
                false
            }
        }
        if (reschedule) {
            handler.post { dispatchLatest(activeGeneration) }
        }
    }

    fun release() {
        val old: Visualizer?
        synchronized(lock) {
            generation += 1
            pendingGeneration = -1
            pendingBands = null
            pendingCallback = null
            dispatchScheduled = false
            scheduledGeneration = -1
            old = visualizer
            visualizer = null
        }
        handler.removeCallbacksAndMessages(null)
        if (old != null) {
            runCatching { old.setEnabled(false) }
            runCatching { old.release() }
        }
    }

    private fun computeBands(fft: ByteArray, samplingRate: Int): List<Float> {
        val bins = fft.size / 2
        if (bins <= 1) return List(AudioProcessingManager.BAND_COUNT) { 0f }
        val binHz = if (samplingRate > 0) {
            (samplingRate / 1000f) / fft.size.toFloat()
        } else {
            44100f / 1024f
        }
        val safeBinHz = binHz.coerceAtLeast(0.0001f)
        val result = FloatArray(AudioProcessingManager.BAND_COUNT)
        val frequencies = AudioProcessingManager.FREQUENCIES
        val firstBin = 1
        val lastBin = bins - 1

        fun magnitudeAt(bin: Int): Float {
            val index = bin.coerceIn(firstBin, lastBin)
            val re = fft[index * 2].toFloat()
            val im = fft[index * 2 + 1].toFloat()
            return kotlin.math.sqrt(re * re + im * im) / 128f
        }

        for (band in 0 until AudioProcessingManager.BAND_COUNT) {
            val center = frequencies[band]
            val lowHz = if (band == 0) {
                center * 0.8f
            } else {
                kotlin.math.sqrt(frequencies[band - 1] * center)
            }
            val highHz = if (band == frequencies.lastIndex) {
                center * 1.2f
            } else {
                kotlin.math.sqrt(center * frequencies[band + 1])
            }
            val startBin = kotlin.math.ceil(lowHz / safeBinHz).toInt().coerceIn(firstBin, lastBin)
            val endBin = kotlin.math.floor(highHz / safeBinHz).toInt().coerceIn(firstBin, lastBin)
            val nearestBin = kotlin.math.round(center / safeBinHz).toInt().coerceIn(firstBin, lastBin)
            val best = if (startBin > endBin) {
                magnitudeAt(nearestBin)
            } else {
                val rangeCount = endBin - startBin + 1
                if (rangeCount <= 3) {
                    var maximum = 0f
                    for (i in startBin..endBin) {
                        val magnitude = magnitudeAt(i)
                        if (magnitude > maximum) maximum = magnitude
                    }
                    maximum
                } else {
                    var top1 = 0f
                    var top2 = 0f
                    var top3 = 0f
                    for (i in startBin..endBin) {
                        val magnitude = magnitudeAt(i)
                        if (magnitude > top1) {
                            top3 = top2
                            top2 = top1
                            top1 = magnitude
                        } else if (magnitude > top2) {
                            top3 = top2
                            top2 = magnitude
                        } else if (magnitude > top3) {
                            top3 = magnitude
                        }
                    }
                    (top1 + top2 + top3) / 3f
                }
            }
            result[band] = best.coerceIn(0f, 1f)
        }
        return result.toList()
    }
}
