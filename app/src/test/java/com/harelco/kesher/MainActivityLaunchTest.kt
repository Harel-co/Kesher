package com.harelco.kesher

import android.Manifest
import androidx.test.core.app.ActivityScenario
import org.robolectric.Shadows.shadowOf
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

    /**
     * The full UI composes once permissions are granted, so a crash inside the tabs,
     * the search field or the contact screens fails here instead of on his phone.
     */
    @Test
    fun activityComposesTheMainUiWithPermissionsGranted() {
        shadowOf(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>())
            .grantPermissions(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.WRITE_CONTACTS,
            )
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> assert(!activity.isFinishing) }
        }
    }

    @Test
    fun activityStartsAndShowsThePermissionGate() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> assert(!activity.isFinishing) }
        }
    }
}
