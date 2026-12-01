package com.example.movielibraryproject.data.backup

import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class FavoritesBackupDocumentWriterTest {
    @Test(expected = IOException::class)
    fun unavailableProviderPropagatesFileError() = runBlocking {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        FavoritesBackupDocumentWriter(resolver).write(
            Uri.parse("content://com.example.movielibraryproject.missing/document/1"),
            "{\"version\":1,\"movies\":[]}"
        )
    }

    @Test
    fun writesExactUtf8TextAndTruncatesPreviousContent() = runBlocking {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "backup-writer-test-${System.nanoTime()}.json")
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        val json = """{"version":1,"movies":[],"testNote":"Заметка — кино 🎬\nSecond line"}"""
        try {
            val writer = FavoritesBackupDocumentWriter(resolver)
            withContext(Dispatchers.Main) {
                writer.write(uri, " ".repeat(4096))
                writer.write(uri, json)
            }
            val actual = requireNotNull(resolver.openInputStream(uri))
                .reader(Charsets.UTF_8).use { it.readText() }
            assertEquals(json, actual)
        } finally {
            resolver.delete(uri, null, null)
        }
    }
}
