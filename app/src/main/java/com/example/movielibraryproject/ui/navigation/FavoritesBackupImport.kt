package com.example.movielibraryproject.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.example.movielibraryproject.data.backup.BackupFileReadResult
import com.example.movielibraryproject.data.backup.FavoritesBackupDocumentReader
import kotlinx.coroutines.launch

@Composable
fun rememberFavoritesBackupImport(
    onResult: (BackupFileReadResult) -> Unit
): () -> Unit {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val reader = remember(resolver) { FavoritesBackupDocumentReader(resolver) }
    val scope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        scope.launch {
            currentOnResult(readBackupDocument(uri, reader::read))
        }
    }

    return remember(launcher) {
        {
            try {
                launcher.launch(arrayOf("application/json"))
            } catch (error: Exception) {
                currentOnResult(BackupFileReadResult.Failure(error))
            }
        }
    }
}
