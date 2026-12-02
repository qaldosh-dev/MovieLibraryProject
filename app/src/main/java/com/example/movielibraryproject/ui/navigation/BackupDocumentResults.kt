package com.example.movielibraryproject.ui.navigation

import android.net.Uri
import com.example.movielibraryproject.data.backup.BackupFileReadResult
import com.example.movielibraryproject.data.backup.BackupFileWriteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun readBackupDocument(
    uri: Uri?,
    read: suspend (Uri) -> String
): BackupFileReadResult {
    if (uri == null) return BackupFileReadResult.Cancelled
    return try {
        BackupFileReadResult.Success(uri, read(uri))
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        BackupFileReadResult.Failure(error)
    }
}

internal suspend fun writeBackupDocument(
    uri: Uri?,
    createJson: suspend () -> String,
    write: suspend (Uri, String) -> Unit
): BackupFileWriteResult {
    if (uri == null) return BackupFileWriteResult.Cancelled
    return try {
        val json = withContext(Dispatchers.IO) { createJson() }
        write(uri, json)
        BackupFileWriteResult.Success(uri)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        BackupFileWriteResult.Failure(error)
    }
}
