package com.example.movielibraryproject.ui.navigation

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.movielibraryproject.data.backup.BackupFileReadResult
import com.example.movielibraryproject.data.backup.BackupFileWriteResult
import com.example.movielibraryproject.data.backup.FavoritesBackupDocumentReader
import com.example.movielibraryproject.data.backup.FavoritesBackupDocumentWriter
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class BackupDocumentResultsTest {
    private val uri = Uri.parse("content://backup-errors/sample")

    @Test
    fun cancellationSkipsReadJsonCreationAndWrite(): Unit = runBlocking {
        assertSame(BackupFileReadResult.Cancelled,
            readBackupDocument(null) { error("Cancelled read must not open a stream") })
        assertSame(BackupFileWriteResult.Cancelled,
            writeBackupDocument(null,
                createJson = { error("Cancelled export must not prepare JSON") },
                write = { _, _ -> error("Cancelled export must not open a stream") }))
    }

    @Test
    fun failedReadsNeverProvideImportText(): Unit = runBlocking {
        val reader = FavoritesBackupDocumentReader(failingResolver())
        var importsStarted = 0
        for (path in listOf("null", "missing", "denied", "read-error")) {
            val result = readBackupDocument(uri.buildUpon().path(path).build(), reader::read)
            if (result is BackupFileReadResult.Success) importsStarted++
            assertTrue("Expected a failed read for $path", result is BackupFileReadResult.Failure)
            val error = (result as BackupFileReadResult.Failure).error
            assertTrue(error is IOException || error is SecurityException)
        }
        assertEquals(0, importsStarted)
    }

    @Test
    fun failedWritesNeverReportSuccess(): Unit = runBlocking {
        val writer = FavoritesBackupDocumentWriter(failingResolver())
        for (path in listOf("null", "missing", "denied", "write-error")) {
            val result = writeBackupDocument(uri.buildUpon().path(path).build(),
                createJson = { "{\"version\":1,\"movies\":[]}" }, write = writer::write)
            assertTrue("Expected a failed write for $path", result is BackupFileWriteResult.Failure)
            val error = (result as BackupFileWriteResult.Failure).error
            assertTrue(error is IOException || error is SecurityException)
        }
    }

    @Test
    fun exportPreparationFailureSkipsWriting(): Unit = runBlocking {
        val error = IOException("Controlled export preparation failure")
        val result = writeBackupDocument(uri, createJson = { throw error },
            write = { _, _ -> fail("Failed export preparation must not write") })
        assertSame(error, (result as BackupFileWriteResult.Failure).error)
    }

    @Test
    fun coroutineCancellationIsNotReportedAsFileFailure(): Unit = runBlocking {
        val cancellation = CancellationException("Controlled lifecycle cancellation")
        try {
            readBackupDocument(uri) { throw cancellation }
            fail("Read must propagate coroutine cancellation")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
        try {
            writeBackupDocument(uri, createJson = { "{}" }, write = { _, _ -> throw cancellation })
            fail("Write must propagate coroutine cancellation")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
    }

    @Test
    fun successReturnsExactReadTextAndWaitsForWriteCompletion(): Unit = runBlocking {
        val json = "{\"note\":\"Заметка 🎬\"}\n"
        assertEquals(BackupFileReadResult.Success(uri, json), readBackupDocument(uri) { json })
        var written: String? = null
        val result = writeBackupDocument(uri, createJson = {
            assertTrue(Looper.myLooper() != Looper.getMainLooper())
            json
        }, write = { selected, text ->
            assertEquals(uri, selected)
            written = text
        })
        assertEquals(json, written)
        assertEquals(BackupFileWriteResult.Success(uri), result)
    }

    private fun failingResolver(): ContentResolver {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val provider = FailingBackupProvider()
        provider.attachInfo(context, ProviderInfo().apply {
            authority = "backup-errors"
            exported = true
        })
        return ContentResolver.wrap(provider)
    }
}

/** Test-only provider: no manifest registration, permissions or production files. */
private class FailingBackupProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri) = "application/json"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        check(Looper.myLooper() != Looper.getMainLooper())
        return when (uri.lastPathSegment) {
            "null" -> null
            "missing" -> throw FileNotFoundException("Controlled missing backup")
            "denied" -> throw SecurityException("Controlled backup access denial")
            "read-error" -> {
                val pipe = ParcelFileDescriptor.createReliablePipe()
                pipe[1].closeWithError("Controlled backup read failure")
                AssetFileDescriptor(pipe[0], 0, AssetFileDescriptor.UNKNOWN_LENGTH)
            }
            "write-error" -> {
                val pipe = ParcelFileDescriptor.createReliablePipe()
                pipe[0].closeWithError("Controlled backup write failure")
                AssetFileDescriptor(pipe[1], 0, AssetFileDescriptor.UNKNOWN_LENGTH)
            }
            else -> error("Unexpected test URI: $uri")
        }
    }
}
