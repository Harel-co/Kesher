package com.harelco.kesher

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Callback reminders shipped as dead code once: the sheet existed, long-press set the state it
 * needed, and nothing ever drew it, so the feature silently did nothing and no test noticed.
 *
 * This is a wiring guard, not a behaviour test: it checks the sheet is actually rendered and the
 * alarm actually scheduled. A screenshot test cannot catch this class of bug - it renders a screen
 * in isolation and would happily render the sheet nobody calls.
 */
class ReminderWiringTest {

    private fun source(relative: String): String? {
        val roots = listOf(".", "app", "../app")
        for (root in roots) {
            val file = File(root, relative)
            if (file.exists()) return file.readText()
        }
        return null
    }

    @Test
    fun theReminderSheetIsRenderedAndTheAlarmIsScheduled() {
        val root = source("src/main/java/com/harelco/kesher/ui/KesherRoot.kt")
        assertTrue("could not read KesherRoot.kt from the test working directory", root != null)
        val text = root!!
        assertTrue("CallbackReminderSheet is never rendered", text.contains("CallbackReminderSheet("))
        assertTrue("Reminders.schedule is never called", text.contains("Reminders.schedule("))
        assertTrue("Reminders.cancel is never called", text.contains("Reminders.cancel("))
    }
}
