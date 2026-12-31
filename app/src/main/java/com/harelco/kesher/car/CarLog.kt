package com.harelco.kesher.car

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the car path did, kept on disk.
 *
 * The car host answers any exception from a session or a template with its own
 * "has encountered an unexpected error" screen and never shows the stack trace, and because
 * the host catches it the process survives - so the default crash handler in KesherApp never
 * runs. Everything the car path hits is therefore recorded here, and the settings screen
 * offers it alongside the last crash.
 */
object CarLog {

    private const val MAX_BYTES = 64 * 1024

    private fun file(context: Context): File = File(context.filesDir, "car-log.txt")

    fun line(context: Context, message: String) {
        runCatching { append(context, "${stamp()} $message") }
    }

    fun error(context: Context, where: String, error: Throwable) {
        runCatching {
            append(
                context,
                "${stamp()} ERROR in $where: ${error.javaClass.name}: ${error.message}\n" +
                    error.stackTraceToString(),
            )
        }
    }

    /** Device facts the host does not tell us anywhere else. */
    fun sessionStart(context: Context, apiLevel: Int, hostPackage: String?, hostVersion: String?) {
        line(
            context,
            "session start apiLevel=$apiLevel host=$hostPackage hostVersion=$hostVersion " +
                "android=${Build.VERSION.SDK_INT} device=${Build.MANUFACTURER} ${Build.MODEL}",
        )
    }

    fun read(context: Context): String? =
        runCatching { file(context).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } }
            .getOrNull()

    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    private fun append(context: Context, text: String) {
        val target = file(context)
        if (target.exists() && target.length() > MAX_BYTES) target.delete()
        target.appendText(text + "\n")
    }
}
