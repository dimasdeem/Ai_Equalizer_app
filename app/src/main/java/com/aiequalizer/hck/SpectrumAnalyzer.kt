package com.aiequalizer.hck

import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper

class SpectrumAnalyzer {

    private var visualizer: Visualizer? = null
    private val handler = Handler(Looper.getMainLooper())

    fun start(sessionId: Int, onBands: (List<Float>) -> Unit): String? {
        release()
        return try {
            val v = Visualizer(sessionId)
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
                    val bands = computeBands(fft, samplingRate)
                    handler.post { onBands(bands) }
                }
            }
            v.setDataCaptureListener(listener, Visualizer.getMaxCaptureRate(), false, true)
            v.setEnabled(true)
            visualizer = v
            null
        } catch (t: Throwable) {
            release()
            t.message?.take(120) ?: t.javaClass.simpleName
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        val v = visualizer
        visualizer = null
        if (v != null) {
            runCatching { v.setEnabled(false) }
            runCatching { v.release() }
        }
    }

    private fun computeBands(fft: ByteArray, samplingRate: Int): List<Float> {
        val bins = fft.size / 2
        if (bins <= 0) return List(AudioProcessingManager.BAND_COUNT) { 0f }
        val binHz = if (samplingRate > 0) {
            (samplingRate.toFloat() / 1000f) / fft.size.toFloat()
        } else {
            44100f / 1024f
        }
        val result = FloatArray(AudioProcessingManager.BAND_COUNT)
        for (band in 0 until AudioProcessingManager.BAND_COUNT) {
            val targetBin = (AudioProcessingManager.FREQUENCIES[band] / binHz)
                .toInt()
                .coerceIn(0, bins - 1)
            val start = (targetBin - 1).coerceAtLeast(0)
            val end = (targetBin + 1).coerceAtMost(bins - 1)
            var best = 0f
            for (i in start..end) {
                val re = fft[i * 2].toFloat()
                val im = fft[i * 2 + 1].toFloat()
                val mag = kotlin.math.sqrt(re * re + im * im) / 128f
                if (mag > best) best = mag
            }
            result[band] = best.coerceIn(0f, 1f)
        }
        return result.toList()
    }
}
