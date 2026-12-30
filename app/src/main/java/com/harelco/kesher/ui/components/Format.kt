package com.harelco.kesher.ui.components

import android.provider.CallLog
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import com.harelco.kesher.R
import androidx.compose.runtime.Composable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Formatting shared by the call log, the contact card and the car screens. */
object Format {

    private val locale = Locale("he", "IL")

    fun callTypeIcon(type: Int): Int = when (type) {
        CallLog.Calls.MISSED_TYPE -> R.drawable.ic_call_missed
        CallLog.Calls.OUTGOING_TYPE -> R.drawable.ic_call_made
        CallLog.Calls.REJECTED_TYPE -> R.drawable.ic_call_blocked
        CallLog.Calls.BLOCKED_TYPE -> R.drawable.ic_call_blocked
        else -> R.drawable.ic_call_received
    }

    @Composable
    fun callTypeColor(type: Int): Color = when (type) {
        CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    fun callTypeLabel(type: Int): String = when (type) {
        CallLog.Calls.INCOMING_TYPE -> "נכנסת"
        CallLog.Calls.OUTGOING_TYPE -> "יוצאת"
        CallLog.Calls.MISSED_TYPE -> "שהוחמצה"
        CallLog.Calls.REJECTED_TYPE -> "נדחתה"
        CallLog.Calls.BLOCKED_TYPE -> "חסומה"
        CallLog.Calls.VOICEMAIL_TYPE -> "תא קולי"
        else -> "שיחה"
    }

    fun time(dateMillis: Long): String =
        SimpleDateFormat("HH:mm", locale).format(Date(dateMillis))

    fun dayLabel(dateMillis: Long): String {
        val today = Calendar.getInstance()
        val day = Calendar.getInstance().apply { timeInMillis = dateMillis }
        val sameYear = today.get(Calendar.YEAR) == day.get(Calendar.YEAR)
        val startOfToday = today.clone() as Calendar
        startOfToday.set(Calendar.HOUR_OF_DAY, 0)
        startOfToday.set(Calendar.MINUTE, 0)
        startOfToday.set(Calendar.SECOND, 0)
        startOfToday.set(Calendar.MILLISECOND, 0)
        val startOfDay = day.clone() as Calendar
        startOfDay.set(Calendar.HOUR_OF_DAY, 0)
        startOfDay.set(Calendar.MINUTE, 0)
        startOfDay.set(Calendar.SECOND, 0)
        startOfDay.set(Calendar.MILLISECOND, 0)
        val diffDays = ((startOfToday.timeInMillis - startOfDay.timeInMillis) / 86_400_000L).toInt()
        return when {
            diffDays == 0 -> "היום"
            diffDays == 1 -> "אתמול"
            sameYear -> SimpleDateFormat("EEEE, d בMMMM", locale).format(Date(dateMillis))
            else -> SimpleDateFormat("d בMMMM yyyy", locale).format(Date(dateMillis))
        }
    }

    fun duration(seconds: Long): String {
        if (seconds <= 0) return ""
        val minutes = seconds / 60
        val rest = seconds % 60
        return if (minutes > 0) "$minutes:${rest.toString().padStart(2, '0')} דק׳" else "$rest שנ׳"
    }
}
