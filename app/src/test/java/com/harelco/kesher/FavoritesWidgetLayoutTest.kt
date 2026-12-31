package com.harelco.kesher

import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The widget's layout, without a home screen.
 *
 * The screenshot harness draws at device size, so a picture of this layout would say nothing about
 * the widget he actually places. What can be checked here is that the layout inflates, that the four
 * rows and the title are where the provider expects them, and that the row style resolves.
 */
@RunWith(RobolectricTestRunner::class)
class FavoritesWidgetLayoutTest {

    @Test
    fun layoutHasTheRowsTheProviderFills() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val view = LayoutInflater.from(context).inflate(R.layout.widget_favorites, null)
        val rows = intArrayOf(R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3)
        for (id in rows) {
            val row = view.findViewById<TextView>(id)
            assertNotNull("row $id missing", row)
            // The style sets one line with an ellipsis, which is what keeps a long name in the box.
            assertEquals(1, row.maxLines)
        }
        assertNotNull(view.findViewById<View>(R.id.widget_title))
    }
}
