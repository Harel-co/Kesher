package com.harelco.kesher

import android.app.Application
import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import com.harelco.kesher.data.CallLogRepository
import com.harelco.kesher.data.ContactRepository
import com.harelco.kesher.data.PrefsStore

/** Holds the repositories for the lifetime of the process. */
class KesherApp : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
    }

    /**
     * Keeps the last crash on disk. There is no adb in reach most of the time, so the app
     * has to be able to hand over its own stack trace from the settings screen.
     */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val text = StringWriter().also { writer ->
                    PrintWriter(writer).use { printer ->
                        printer.println("thread: ${thread.name}")
                        printer.println("version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        error.printStackTrace(printer)
                    }
                }.toString()
                crashFile(this).writeText(text)
            }
            previous?.uncaughtException(thread, error)
        }
    }
    val contacts: ContactRepository by lazy { ContactRepository(this) }
    val callLog: CallLogRepository by lazy { CallLogRepository(this) }
    val prefs: PrefsStore by lazy { PrefsStore(this) }

    companion object {
        fun crashFile(context: Context): File = File(context.filesDir, "last-crash.txt")
        fun lastCrash(context: Context): String? =
            crashFile(context).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    }
}
