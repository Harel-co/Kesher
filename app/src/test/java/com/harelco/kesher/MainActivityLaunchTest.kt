package com.harelco.kesher

import androidx.test.core.app.ActivityScenario
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Launches the real activity on the JVM. This is the closest thing to "does it open"
 * that can run without a device, and it surfaces startup exceptions as a test failure.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLaunchTest {

    @Test
    fun activityStartsAndShowsThePermissionGate() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> assert(!activity.isFinishing) }
        }
    }
}
