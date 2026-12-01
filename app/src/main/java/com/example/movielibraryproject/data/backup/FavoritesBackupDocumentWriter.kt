package com.example.movielibraryproject.data.backup

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FavoritesBackupDocumentWriter(
    private val contentResolver: ContentResolver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun write(uri: Uri, json: String) = withContext(ioDispatcher) {
        val stream = contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Could not open the backup document for writing.")
        stream.writer(Charsets.UTF_8).use { writer ->
            writer.write(json)
        }
    }
}

sealed interface BackupFileWriteResult {
    data class Success(val uri: Uri) : BackupFileWriteResult
    data object Cancelled : BackupFileWriteResult
    data class Failure(val error: Exception) : BackupFileWriteResult
}
