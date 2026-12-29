package com.auramusic.app

import android.media.audiofx.Visualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioVisualizer {
    private var visualizer: Visualizer? = null
    private val _levels = MutableStateFlow(List(32) { 0.08f })
    val levels = _levels.asStateFlow()

    fun start(sessionId: Int) {
        stop()
        if (sessionId <= 0) return
        runCatching {
            val effect = Visualizer(sessionId)
            effect.captureSize = Visualizer.getCaptureSizeRange()[1]
            effect.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) = Unit
                override fun onFftDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
                    if (data == null || data.size < 4) return
                    val bars = (1..32).map { i ->
                        val index = (i * (data.size - 3) / 34).coerceIn(2, data.lastIndex - 1)
                        val real = data[index].toInt()
                        val imag = data[index + 1].toInt()
                        (((real * real + imag * imag).toFloat().let { kotlin.math.sqrt(it) }) / 48f).coerceIn(0.08f, 1f)
                    }
                    _levels.value = bars
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true)
            effect.enabled = true
            visualizer = effect
        }
    }

    fun stop() {
        runCatching { visualizer?.enabled = false; visualizer?.release() }
        visualizer = null
        _levels.value = List(32) { 0.08f }
    }
}
