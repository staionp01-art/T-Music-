package com.tmusic.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

const val UNKNOWN_ARTIST = "فنان غير معروف"
const val UNKNOWN_ALBUM = "ألبوم غير معروف"

data class Track(
    val path: String, val title: String, val artist: String,
    val album: String, val durationMs: Long, val added: Long
)

object Library {
    /** الصيغ التي يشغّلها JavaFX Media. (FLAC/OGG غير مدعومة حاليًا) */
    private val exts = setOf("mp3", "m4a", "aac", "wav", "aif", "aiff")
    private val cacheFile = File(Store.dir, "library.tsv")

    init { Logger.getLogger("org.jaudiotagger").level = Level.OFF }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    private fun loadCache(): Map<String, Pair<Long, Track>> {
        val out = HashMap<String, Pair<Long, Track>>()
        try {
            if (!cacheFile.exists()) return out
            cacheFile.forEachLine(Charsets.UTF_8) { line ->
                val c = line.split("\t")
                if (c.size == 7) {
                    val mt = c[1].toLongOrNull(); val d = c[5].toLongOrNull(); val a = c[6].toLongOrNull()
                    if (mt != null && d != null && a != null) out[c[0]] = mt to Track(c[0], c[2], c[3], c[4], d, a)
                }
            }
        } catch (e: Exception) { }
        return out
    }

    private fun saveCache(entries: Map<String, Pair<Long, Track>>) {
        try {
            cacheFile.bufferedWriter(Charsets.UTF_8).use { w ->
                for ((path, e) in entries) {
                    val t = e.second
                    w.write(listOf(clean(path), e.first, clean(t.title), clean(t.artist), clean(t.album), t.durationMs, t.added).joinToString("\t"))
                    w.newLine()
                }
            }
        } catch (e: Exception) { }
    }

    private fun readTrack(f: File): Track {
        var title = f.nameWithoutExtension
        var artist = ""
        var album = ""
        var dur = 0L
        try {
            val af = AudioFileIO.read(f)
            dur = af.audioHeader.trackLength * 1000L
            val t = af.tag
            if (t != null) {
                val ti = t.getFirst(FieldKey.TITLE)
                if (!ti.isNullOrBlank()) title = ti
                artist = t.getFirst(FieldKey.ARTIST) ?: ""
                album = t.getFirst(FieldKey.ALBUM) ?: ""
            }
        } catch (e: Throwable) { }
        return Track(f.absolutePath, title, artist.ifBlank { UNKNOWN_ARTIST }, album.ifBlank { UNKNOWN_ALBUM }, dur, f.lastModified())
    }

    suspend fun scan(folders: List<String>): List<Track> = withContext(Dispatchers.IO) {
        val cache = loadCache()
        val entries = LinkedHashMap<String, Pair<Long, Track>>()
        for (dir in folders) {
            val root = File(dir)
            if (!root.isDirectory) continue
            root.walkTopDown()
                .onEnter { it == root || (!it.name.startsWith("\$") && !it.isHidden) }
                .filter { it.isFile && it.extension.lowercase() in exts }
                .forEach { f ->
                    ensureActive()
                    val key = f.absolutePath
                    if (entries.containsKey(key)) return@forEach
                    val mt = f.lastModified()
                    val c = cache[key]
                    entries[key] = mt to (if (c != null && c.first == mt) c.second else readTrack(f))
                }
        }
        saveCache(entries)
        entries.values.map { it.second }.sortedBy { it.title.lowercase() }
    }

    // ---- أغلفة الألبومات (ذاكرة مؤقتة صغيرة) ----
    private val artCache = object : LinkedHashMap<String, ImageBitmap?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap?>?) = size > 200
    }

    fun artwork(path: String): ImageBitmap? {
        synchronized(artCache) { if (artCache.containsKey(path)) return artCache[path] }
        var bmp: ImageBitmap? = null
        try {
            val data = AudioFileIO.read(File(path)).tag?.firstArtwork?.binaryData
            if (data != null) bmp = org.jetbrains.skia.Image.makeFromEncoded(data).toComposeImageBitmap()
        } catch (e: Throwable) { }
        synchronized(artCache) { artCache[path] = bmp }
        return bmp
    }
}
