package com.tmusic.desktop

import java.io.File
import java.util.Properties

/** تخزين الإعدادات في %APPDATA%\TMusic (أو ~/.config/TMusic على الأنظمة الأخرى). */
object Store {
    val dir: File = File(System.getenv("APPDATA") ?: (System.getProperty("user.home") + "/.config"), "TMusic").also { it.mkdirs() }
    private val file = File(dir, "settings.properties")
    private val p = Properties().apply {
        try { if (file.exists()) file.inputStream().use { load(it) } } catch (e: Exception) { }
    }

    @Synchronized fun get(k: String, d: String): String = p.getProperty(k, d)
    @Synchronized fun getOrNull(k: String): String? = p.getProperty(k)
    @Synchronized fun set(k: String, v: String) {
        p.setProperty(k, v)
        try { file.outputStream().use { p.store(it, null) } } catch (e: Exception) { }
    }

    fun folders(): List<String> {
        val v = getOrNull("folders") ?: return listOf(File(System.getProperty("user.home"), "Music").absolutePath)
        return v.split("|").filter { it.isNotBlank() }
    }
    fun saveFolders(l: List<String>) = set("folders", l.joinToString("|"))
}
