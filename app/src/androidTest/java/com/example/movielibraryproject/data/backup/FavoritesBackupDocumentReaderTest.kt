package com.example.movielibraryproject.data.backup

import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class FavoritesBackupDocumentReaderTest {
    @Test
    fun readsExactUtf8TextWithoutParsing() = runBlocking {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "backup-reader-test-${System.nanoTime()}.json")
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        try {
            val reader = FavoritesBackupDocumentReader(resolver)
            for (text in listOf("{\"note\":\"Заметка 🎬\"}\nSecond line\n", "", "{ malformed JSON")) {
                withContext(Dispatchers.IO) {
                    requireNotNull(resolver.openOutputStream(uri, "wt"))
                        .writer(Charsets.UTF_8).use { it.write(text) }
                }
                val actual = withContext(Dispatchers.Main) { reader.read(uri) }
                assertEquals(text, actual)
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test(expected = IOException::class)
    fun unavailableProviderPropagatesFileError(): Unit = runBlocking {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        FavoritesBackupDocumentReader(resolver).read(
            Uri.parse("content://com.example.movielibraryproject.missing/document/1")
        )
    }
}
