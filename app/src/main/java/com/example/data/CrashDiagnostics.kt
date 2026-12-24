package com.example.data

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight, app-private crash & error diagnostic logger.
 * Writes timestamp, active stage, last player action, JVM memory stats, and stack traces
 * to `filesDir/crash_logs/latest.log` with automatic 64 KB cap.
 */
object CrashDiagnostics {
    private const val TAG = "ZombieCrashDiag"
    private const val LOG_DIR = "crash_logs"
    private const val LOG_FILE = "latest.log"
    private const val MAX_LOG_BYTES = 64 * 1024L

    private val installed = AtomicBoolean(false)
    private val fileLock = Any()

    @Volatile private var logDir: File? = null
    @Volatile private var lastStage: Int = 0
    @Volatile private var lastAction: String = "APP_INIT"
    @Volatile private var previousHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        initDir(context.applicationContext.filesDir)
        if (!installed.compareAndSet(false, true)) return
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                writeEntry(
                    level = "FATAL",
                    tag = "UNCAUGHT:${thread.name}",
                    message = throwable.message ?: throwable.javaClass.simpleName,
                    throwable = throwable
                )
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
        recordAction("APP_STARTED", 0)
    }

    /** Exposed for unit/Robolectric tests without touching global uncaught exception handlers. */
    fun initDir(filesDir: File) {
        runCatching {
            val dir = File(filesDir, LOG_DIR)
            if (!dir.exists()) dir.mkdirs()
            logDir = dir
        }
    }

    fun recordAction(action: String, stage: Int = lastStage) {
        lastAction = action.take(96)
        if (stage > 0) lastStage = stage
    }

    fun recordInfo(tag: String, message: String) {
        writeEntry(level = "INFO", tag = tag, message = message, throwable = null)
    }

    fun recordError(tag: String, throwable: Throwable, extra: String = "") {
        val msg = buildString {
            append(throwable.javaClass.simpleName)
            throwable.message?.let { append(": ").append(it) }
            if (extra.isNotBlank()) append(" | ").append(extra)
        }
        Log.e(TAG, "[$tag] $msg", throwable)
        writeEntry(level = "ERROR", tag = tag, message = msg, throwable = throwable)
    }

    fun memorySummary(): String {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        val maxMb = rt.maxMemory() / (1024L * 1024L)
        val freeMb = (maxMb - usedMb).coerceAtLeast(0L)
        return "RAM ${usedMb}/${maxMb} MB (${freeMb} MB free)"
    }

    fun readRecentLogs(maxChars: Int = 8000): String {
        val dir = logDir ?: return ""
        return synchronized(fileLock) {
            runCatching {
                val file = File(dir, LOG_FILE)
                if (!file.exists()) return@runCatching ""
                val text = file.readText()
                if (text.length <= maxChars) text else text.takeLast(maxChars)
            }.getOrDefault("")
        }
    }

    fun logCount(): Int {
        val text = readRecentLogs(64_000)
        if (text.isBlank()) return 0
        return text.lineSequence().count { it.startsWith("[") && (it.contains("] ERROR ") || it.contains("] FATAL ")) }
    }

    fun clearLogs() {
        val dir = logDir ?: return
        synchronized(fileLock) {
            runCatching {
                val file = File(dir, LOG_FILE)
                if (file.exists()) file.writeText("")
            }
        }
    }

    fun lastActionSnapshot(): String = lastAction

    fun lastStageSnapshot(): Int = lastStage

    private fun writeEntry(level: String, tag: String, message: String, throwable: Throwable?) {
        val dir = logDir ?: return
        val timestamp = formatUtcNow()
        val entry = buildString {
            append('[').append(timestamp).append("] ")
            append(level).append(' ')
            append(tag)
            append(" | stage=").append(lastStage)
            append(" | action=").append(lastAction)
            append(" | ").append(memorySummary())
            append('\n')
            append("  ").append(message).append('\n')
            if (throwable != null) {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                append(sw.toString().take(3200))
                if (!endsWith('\n')) append('\n')
            }
        }
        synchronized(fileLock) {
            runCatching {
                val file = File(dir, LOG_FILE)
                if (file.exists() && file.length() > MAX_LOG_BYTES) {
                    val kept = file.readText().takeLast((MAX_LOG_BYTES / 2).toInt())
                    file.writeText(kept)
                }
                file.appendText(entry)
            }
        }
    }

    private fun formatUtcNow(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
