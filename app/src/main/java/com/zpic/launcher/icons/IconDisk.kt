package com.zpic.launcher.icons

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

/*
 * Finished icons, kept on disk. A launcher is often closed by Android while in the background, and each time it came
 * back every icon was drawn again from nothing: the app's own icon loaded from its package, its colours read, then
 * the plate, shine, shadow and grain. Reading back a small finished picture takes a fraction of that, so home and
 * the app pages come back whole at once. The key holds everything an icon is drawn from, so a changed setting or an
 * updated app simply asks for a new file; old ones are pruned, oldest first.
 */
internal class IconDisk(private val dir: File) {
    // One quiet thread for writing and pruning, so drawing never waits on storage.
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "zpic-icon-disk").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }

    init { writer.execute { prune() } }

    fun name(key: String): String {
        val d = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
        return buildString(40) { for (b in d) { val v = b.toInt() and 0xff; append(HEX[v ushr 4]); append(HEX[v and 15]) } }
    }

    /** The finished icon for [name], or null if it isn't kept (or can't be read). */
    fun read(name: String): Bitmap? {
        val f = File(dir, "$name.png")
        if (!f.exists()) return null
        val b = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() ?: return null
        // Marked as used now and then (not on every read: that would write to storage each time), so pruning keeps it.
        val now = System.currentTimeMillis()
        if (now - f.lastModified() > DAY) writer.execute { f.setLastModified(now) }
        return b
    }

    /** Keeps [bitmap] for [name] in the background. The bitmap must not change afterwards. */
    fun write(name: String, bitmap: Bitmap) = writer.execute {
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, "$name.tmp")
            tmp.outputStream().buffered().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!tmp.renameTo(File(dir, "$name.png"))) tmp.delete()
            if (++written % 200 == 0) prune()
        }
    }

    /** Wipes every kept icon (an icon pack changed, say). */
    fun clear() = writer.execute { dir.listFiles()?.forEach { it.delete() } }

    private var written = 0

    private fun prune() = runCatching {
        val files = dir.listFiles() ?: return@runCatching
        var total = files.sumOf { it.length() }
        if (files.size <= MAX_FILES && total <= MAX_BYTES) return@runCatching
        var count = files.size
        // Down to three quarters, so pruning doesn't run again after every few new icons.
        for (f in files.sortedBy { it.lastModified() }) {
            if (count <= MAX_FILES * 3 / 4 && total <= MAX_BYTES * 3 / 4) break
            total -= f.length(); count--
            f.delete()
        }
    }

    private companion object {
        const val MAX_FILES = 3000
        const val MAX_BYTES = 40L * 1024 * 1024
        const val DAY = 24L * 60 * 60 * 1000
        val HEX = "0123456789abcdef".toCharArray()
    }
}
