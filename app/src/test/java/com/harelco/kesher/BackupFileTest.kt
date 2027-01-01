package com.harelco.kesher

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.harelco.kesher.data.BackupFile
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/**
 * The backup write, against a provider that behaves like the system file picker.
 *
 * The bug this covers: a real phone produced a 0-byte backup. The stream accepted the bytes and the
 * file stayed empty, and the app still said "saved". These tests fail if either half of that comes
 * back - the write has to land, and a write that lands nothing has to be reported as a failure.
 */
@RunWith(RobolectricTestRunner::class)
class BackupFileTest {

    /** A provider backed by a real file, with a switch for the failure mode seen on the phone. */
    class FileProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val file = File(context!!.cacheDir, "backup-${uri.lastPathSegment}.json")
            if (FAIL_SILENTLY) {
                // The bytes go somewhere else and the picked file stays empty - the failure mode
                // seen on the phone, where the stream accepted everything and nothing landed.
                file.createNewFile()
                val sink = File(context!!.cacheDir, "backup-sink.json")
                return ParcelFileDescriptor.open(
                    sink,
                    ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_WRITE_ONLY or
                        ParcelFileDescriptor.MODE_TRUNCATE,
                )
            }
            val truncate = mode.contains("t")
            return ParcelFileDescriptor.open(
                file,
                ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_WRITE_ONLY or
                    (if (truncate) ParcelFileDescriptor.MODE_TRUNCATE else 0),
            )
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor? = null
        override fun getType(uri: Uri): String = "application/json"
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int = 0

        companion object {
            @Volatile
            var FAIL_SILENTLY = false
        }
    }

    @Before
    fun registerProvider() {
        Robolectric.setupContentProvider(FileProvider::class.java, "com.harelco.kesher.test.backup")
    }

    private val json = """{"app":"kesher","version":2,"favorites":[1],"labels":{},"labelOrder":[]}"""

    @Test
    fun theBackupLandsAndIsReadBack() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://com.harelco.kesher.test.backup/good")
        val wrote = BackupFile.write(context, uri, json)
        assertTrue("write reported failure", wrote)
        val file = File(context.cacheDir, "backup-good.json")
        assertEquals(json, file.readText())
    }

    @Test
    fun aProviderThatWritesNothingIsReportedAsAFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://com.harelco.kesher.test.backup/silent")
        FileProvider.FAIL_SILENTLY = true
        try {
            val wrote = BackupFile.write(context, uri, json)
            assertFalse("an empty file was reported as a saved backup", wrote)
            val file = File(context.cacheDir, "backup-silent.json")
            assertEquals(0L, file.length())
        } finally {
            FileProvider.FAIL_SILENTLY = false
        }
    }

    @Test
    fun anEmptyBackupIsNeverWritten() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://com.harelco.kesher.test.backup/empty")
        assertFalse(BackupFile.write(context, uri, ""))
        // The file is not even created: there was nothing to say.
        assertFalse(File(context.cacheDir, "backup-empty.json").exists())
    }
}
