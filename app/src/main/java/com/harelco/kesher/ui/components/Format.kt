package com.harelco.kesher.ui.components

import android.provider.CallLog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.harelco.kesher.R
import com.harelco.kesher.util.LocalAppLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Formatting shared by the call log, the contact card and the car screens.
 *
 * Labels and dates follow the app's chosen language, which is why the composable
 * variants read the configuration instead of hard-coding a locale.
 */
object Format {

    fun callTypeIcon(type: Int): Int = when (type) {
        CallLog.Calls.MISSED_TYPE -> R.drawable.ic_call_missed
        CallLog.Calls.OUTGOING_TYPE -> R.drawable.ic_call_made
        CallLog.Calls.REJECTED_TYPE -> R.drawable.ic_call_blocked
        CallLog.Calls.BLOCKED_TYPE -> R.drawable.ic_call_blocked
        else -> R.drawable.ic_call_received
    }

    fun callTypeLabelRes(type: Int): Int = when (type) {
        CallLog.Calls.INCOMING_TYPE -> R.string.call_incoming
        CallLog.Calls.OUTGOING_TYPE -> R.string.call_outgoing
        CallLog.Calls.MISSED_TYPE -> R.string.call_missed
        CallLog.Calls.REJECTED_TYPE -> R.string.call_rejected
        CallLog.Calls.BLOCKED_TYPE -> R.string.call_blocked
        CallLog.Calls.VOICEMAIL_TYPE -> R.string.call_voicemail
        else -> R.string.call_other
    }

    @Composable
    fun callTypeLabel(type: Int): String = stringResource(callTypeLabelRes(type))

    @Composable
    fun callTypeColor(type: Int): Color = when (type) {
        CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    /** Time of day in the app's current language. */
    @Composable
    fun time(dateMillis: Long): String {
        val locale = LocalConfiguration.current.locales[0]
        return SimpleDateFormat("HH:mm", locale).format(Date(dateMillis))
    }

    fun time(dateMillis: Long, locale: Locale): String =
        SimpleDateFormat("HH:mm", locale).format(Date(dateMillis))

    /** The locale the app renders in, taken from the language he picked in settings. */
    fun localeFor(language: String): Locale =
        if (language == "en") Locale.ENGLISH else Locale("he", "IL")

    /** Today / Yesterday / a date, in the app's chosen language. */
    @Composable
    fun dayLabel(dateMillis: Long): String = dayLabel(dateMillis, localeFor(LocalAppLanguage.current))

    fun dayLabel(dateMillis: Long, locale: Locale): String {
        val today = Calendar.getInstance()
        val day = Calendar.getInstance().apply { timeInMillis = dateMillis }
        val startOfToday = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val diffDays = ((startOfToday.timeInMillis - startOfDay.timeInMillis) / 86_400_000L).toInt()
        return when {
            diffDays == 0 -> if (locale.language == "he") "היום" else "Today"
            diffDays == 1 -> if (locale.language == "he") "אתמול" else "Yesterday"
            today.get(Calendar.YEAR) == day.get(Calendar.YEAR) ->
                SimpleDateFormat(if (locale.language == "he") "EEEE, d בMMMM" else "EEEE, d MMMM", locale).format(Date(dateMillis))
            else ->
                SimpleDateFormat(if (locale.language == "he") "d בMMMM yyyy" else "d MMMM yyyy", locale).format(Date(dateMillis))
        }
    }

    /** Call length as m:ss, which reads the same in either language. */
    fun duration(seconds: Long): String {
        if (seconds <= 0) return ""
        val minutes = seconds / 60
        val rest = seconds % 60
        return "$minutes:${rest.toString().padStart(2, '0')}"
    }
}
