package com.tmusic.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.util.Duration
import java.io.File
import kotlin.random.Random

/** تهيئة JavaFX مرة واحدة (نستخدم Media فقط، بلا نوافذ JavaFX). */
object Fx {
    private var started = false
    @Synchronized fun ensure() {
        if (started) return
        try { Platform.startup { } } catch (e: IllegalStateException) { /* يعمل مسبقًا */ }
        Platform.setImplicitExit(false)
        started = true
    }
    fun run(block: () -> Unit) { ensure(); Platform.runLater(block) }
}

object Player {
    var queue by mutableStateOf<List<Track>>(emptyList()); private set
    var index by mutableIntStateOf(-1); private set
    var playing by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var volume by mutableFloatStateOf(Store.get("volume", "0.8").toFloatOrNull() ?: 0.8f); private set
    var shuffle by mutableStateOf(Store.get("shuffle", "false").toBoolean()); private set
    /** 0 بدون تكرار، 1 تكرار الكل، 2 تكرار أغنية */
    var repeat by mutableIntStateOf(Store.get("repeat", "0").toIntOrNull() ?: 0); private set
    val current: Track? get() = queue.getOrNull(index)

    private var mp: MediaPlayer? = null
    private var errorStreak = 0

    fun play(list: List<Track>, start: Int) {
        if (list.isEmpty()) return
        queue = list
        errorStreak = 0
        load(start.coerceIn(0, list.lastIndex))
    }

    private fun load(i: Int) {
        val t = queue.getOrNull(i) ?: return
        index = i; positionMs = 0; durationMs = t.durationMs; playing = false
        Store.set("last", t.path)
        Fx.run {
            mp?.let { try { it.stop(); it.dispose() } catch (e: Exception) { } }
            mp = null
            try {
                val m = MediaPlayer(Media(File(t.path).toURI().toString()))
                m.volume = volume.toDouble()
                m.currentTimeProperty().addListener { _, _, v -> positionMs = v.toMillis().toLong() }
                m.setOnReady {
                    val d = m.totalDuration.toMillis()
                    if (d > 0 && !d.isNaN() && !d.isInfinite()) durationMs = d.toLong()
                    errorStreak = 0
                }
                m.setOnPlaying { playing = true }
                m.setOnPaused { playing = false }
                m.setOnEndOfMedia { onEnded() }
                m.setOnError { if (mp === m) fail() }
                mp = m
                m.play()
            } catch (e: Throwable) { fail() }
        }
    }

    /** ملف غير مدعوم/تالف: تخطَّ للتالي، وتوقف إن فشلت كل القائمة. */
    private fun fail() {
        playing = false
        if (++errorStreak < queue.size) next(auto = true)
    }

    private fun onEnded() {
        if (repeat == 2) { seek(0); Fx.run { mp?.play() } } else next(auto = true)
    }

    fun toggle() {
        val m = mp
        if (m == null) { if (queue.isNotEmpty()) load(index.coerceAtLeast(0)); return }
        if (playing) Fx.run { m.pause() } else Fx.run { m.play() }
    }

    fun next(auto: Boolean = false) {
        if (queue.isEmpty()) return
        val n = when {
            shuffle && queue.size > 1 -> { var r: Int; do { r = Random.nextInt(queue.size) } while (r == index); r }
            index + 1 < queue.size -> index + 1
            repeat == 1 || !auto -> 0
            else -> { playing = false; positionMs = 0; Fx.run { mp?.stop() }; return }
        }
        load(n)
    }

    fun previous() {
        if (queue.isEmpty()) return
        if (positionMs > 3000) { seek(0); return }
        load(if (index > 0) index - 1 else queue.lastIndex)
    }

    fun seek(ms: Long) {
        positionMs = ms
        Fx.run { mp?.seek(Duration.millis(ms.toDouble())) }
    }

    fun changeVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        Store.set("volume", volume.toString())
        Fx.run { mp?.volume = volume.toDouble() }
    }

    fun toggleShuffle() { shuffle = !shuffle; Store.set("shuffle", shuffle.toString()) }
    fun cycleRepeat() { repeat = (repeat + 1) % 3; Store.set("repeat", repeat.toString()) }

    fun shutdown() { Fx.run { mp?.dispose() } }
}
