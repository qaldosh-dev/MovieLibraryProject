package com.example.movielibraryproject.data.backup

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FavoritesBackupDocumentReader(
    private val contentResolver: ContentResolver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun read(uri: Uri): String = withContext(ioDispatcher) {
        val stream = contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open the backup document for reading.")
        stream.reader(Charsets.UTF_8).use { reader ->
            reader.readText()
        }
    }
}

sealed interface BackupFileReadResult {
    data class Success(val uri: Uri, val json: String) : BackupFileReadResult
    data object Cancelled : BackupFileReadResult
    data class Failure(val error: Exception) : BackupFileReadResult
}
