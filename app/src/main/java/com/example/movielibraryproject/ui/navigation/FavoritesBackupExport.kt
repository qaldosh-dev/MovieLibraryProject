package com.example.movielibraryproject.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.example.movielibraryproject.data.backup.BackupFileWriteResult
import com.example.movielibraryproject.data.backup.FavoritesBackupDocumentWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun rememberFavoritesBackupExport(
    createJson: suspend () -> String,
    onResult: (BackupFileWriteResult) -> Unit
): () -> Unit {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val writer = remember(resolver) { FavoritesBackupDocumentWriter(resolver) }
    val scope = rememberCoroutineScope()
    val currentCreateJson by rememberUpdatedState(createJson)
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) {
            currentOnResult(BackupFileWriteResult.Cancelled)
        } else {
            scope.launch {
                val result = try {
                    val json = withContext(Dispatchers.IO) { currentCreateJson() }
                    writer.write(uri, json)
                    BackupFileWriteResult.Success(uri)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    BackupFileWriteResult.Failure(error)
                }
                currentOnResult(result)
            }
        }
    }

    return remember(launcher) {
        {
            try {
                launcher.launch("favorites.json")
            } catch (error: Exception) {
                currentOnResult(BackupFileWriteResult.Failure(error))
            }
        }
    }
}
