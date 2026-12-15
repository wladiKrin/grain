package io.github.wladikrin.grain.quicklog

import android.content.Context
import java.io.File

/**
 * The quick-log files under `filesDir/quicklog/`: the app's mirror, the queue for the app (one
 * JSON op per line), the widget's override and the last quick-logged frame. Every access holds
 * one lock, so the receiver, the widgets, the tile and the channel never interleave.
 */
class QuickLogStore(private val dir: File) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, "quicklog"))

    private val mirrorFile = File(dir, "mirror.json")
    private val queueFile = File(dir, "queue.jsonl")
    private val overrideFile = File(dir, "override.json")
    private val lastFile = File(dir, "last.txt")
    private val shootingOffFile = File(dir, "shooting-off")

    /** The last quick-logged frame: its id, label and when it was logged. */
    data class Last(val id: String, val label: String, val atMs: Long)

    fun mirror(): Mirror? = synchronized(LOCK) { read(mirrorFile)?.let(QuickLogJson::mirror) }

    /** Stores the app's mirror; one that says Shooting is off ends a pending Stop. */
    fun writeMirror(json: String) = synchronized(LOCK) {
        write(mirrorFile, json)
        if (QuickLogJson.mirror(json)?.shooting == false) shootingOffFile.delete()
    }

    /** Stop was pressed in the notification and the app has not turned Shooting off yet. */
    fun shootingOff(): Boolean = synchronized(LOCK) { shootingOffFile.exists() }

    fun setShootingOff() = synchronized(LOCK) {
        dir.mkdirs()
        shootingOffFile.writeText("")
    }

    /** Whether Stop was pressed since the last call (the app turns Shooting off); clears it. */
    fun takeShootingOff(): Boolean = synchronized(LOCK) { shootingOffFile.delete() }

    fun ops(): List<Op> = synchronized(LOCK) { lines().mapNotNull(QuickLogJson::op) }

    fun append(op: Op) = synchronized(LOCK) {
        dir.mkdirs()
        queueFile.appendText(QuickLogJson.line(op) + "\n")
    }

    /** The queued lines, oldest first; they stay until [ackQueue]. */
    fun readQueue(): List<String> = synchronized(LOCK) { lines() }

    /** Drops the first [count] lines: the ones the app has applied and saved. */
    fun ackQueue(count: Int) = synchronized(LOCK) {
        val rest = lines().drop(count)
        if (rest.isEmpty()) queueFile.delete() else write(queueFile, rest.joinToString("\n", postfix = "\n"))
    }

    fun override(): Override? = synchronized(LOCK) { read(overrideFile)?.let(QuickLogJson::override) }

    fun setOverride(o: Override?) = synchronized(LOCK) {
        if (o == null) overrideFile.delete() else write(overrideFile, QuickLogJson.override(o))
    }

    fun last(): Last? = synchronized(LOCK) {
        val p = read(lastFile)?.split('\n') ?: return null
        if (p.size < 3) null else p[2].toLongOrNull()?.let { Last(p[0], p[1], it) }
    }

    fun setLast(l: Last?) = synchronized(LOCK) {
        if (l == null) lastFile.delete() else write(lastFile, "${l.id}\n${l.label}\n${l.atMs}")
    }

    private fun lines(): List<String> =
        if (queueFile.exists()) queueFile.readLines().filter { it.isNotBlank() } else emptyList()

    private fun read(f: File): String? = if (f.exists()) f.readText() else null

    /** Whole-file replace through a temporary file, so a reader never sees half of it. */
    private fun write(f: File, s: String) {
        dir.mkdirs()
        val tmp = File(dir, f.name + ".tmp")
        tmp.writeText(s)
        if (!tmp.renameTo(f)) {
            f.writeText(s)
            tmp.delete()
        }
    }

    private companion object {
        val LOCK = Any()
    }
}
