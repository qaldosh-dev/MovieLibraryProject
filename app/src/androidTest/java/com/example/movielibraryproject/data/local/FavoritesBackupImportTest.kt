package com.example.movielibraryproject.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.movielibraryproject.data.backup.FavoritesBackupParser
import com.example.movielibraryproject.data.preferences.FavoritesSortOrder
import com.example.movielibraryproject.viewmodel.MovieUiState
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoritesBackupImportTest {
    private lateinit var context: Context
    private lateinit var database: MovieDatabase
    private lateinit var repository: FavoritesRepository
    private val databaseName = "backup_import_test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(databaseName)
        openDatabase()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    private fun openDatabase() {
        database = Room.databaseBuilder(context, MovieDatabase::class.java, databaseName).build()
        repository = FavoritesRepository(database.favoriteMovieDao())
    }

    private fun reopenDatabase() {
        database.close()
        openDatabase()
    }

    private fun sample(): String =
        InstrumentationRegistry.getInstrumentation().context.assets.open("favorites-v1.json")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

    // Exercise the real parser and repository together, without a fake DAO.
    // The production ViewModel import callback is supplied by W14-08.
    private suspend fun importJson(json: String): Int =
        repository.restoreBackup(FavoritesBackupParser.parse(json))

    private fun expectedSample() = FavoriteMovieEntity(
        id = 1726,
        title = "Iron Man",
        overview = "Example movie overview.",
        posterPath = null,
        releaseYear = 2008,
        genres = "Action|Science Fiction",
        rating = 7.7,
        note = "Rewatch this weekend.",
        addedAt = 1_760_000_000_000L,
    )

    @Test
    fun validSampleRestoresDetailsNoteAndTimestampAfterReopen(): Unit = runBlocking {
        assertEquals(1, importJson(sample()))

        reopenDatabase()

        assertEquals(listOf(expectedSample()), database.favoriteMovieDao().getAll())
        val favorite = repository.observeFavorite(1726).first()
        assertEquals(expectedSample().toFavoriteMovie(), favorite)
    }

    @Test
    fun duplicateIdsKeepLocalValuesAndRepeatedImportAddsNoRows(): Unit = runBlocking {
        val local = expectedSample().copy(
            title = "Local title",
            note = "Newer local note — keep this 🎬",
            addedAt = 1_770_000_000_000L,
        )
        database.favoriteMovieDao().insert(local)
        val backup = FavoritesBackupParser.parse(sample())
        val second = backup.movies.single().copy(id = 603, title = "The Matrix")
        val json = Gson().toJson(backup.copy(movies = backup.movies + second + second))

        assertEquals(1, importJson(json))
        assertEquals(0, importJson(json))
        reopenDatabase()
        assertEquals(0, importJson(json))

        val rows = database.favoriteMovieDao().getAll()
        assertEquals(2, rows.size)
        assertEquals(local, rows.single { it.id == local.id })
        assertEquals("The Matrix", rows.single { it.id == 603 }.title)
    }

    @Test
    fun malformedJsonLeavesExistingRowsUnchanged(): Unit = runBlocking {
        database.favoriteMovieDao().insert(expectedSample())
        val before = database.favoriteMovieDao().getAll()

        try {
            importJson(sample().dropLast(5))
            fail("Malformed JSON must be rejected before restore.")
        } catch (_: IllegalArgumentException) {
            // Expected parser failure; Room must retain the complete original row.
        }

        reopenDatabase()
        assertEquals(before, database.favoriteMovieDao().getAll())
    }

    @Test
    fun invalidSecondRecordDoesNotPartiallyImportFirstRecord(): Unit = runBlocking {
        val original = expectedSample().copy(id = 999, note = "Keep existing row")
        database.favoriteMovieDao().insert(original)
        val backup = FavoritesBackupParser.parse(sample())
        val invalid = backup.movies.single().copy(id = 0)
        val json = Gson().toJson(backup.copy(movies = backup.movies + invalid))

        try {
            importJson(json)
            fail("The whole document must be validated before any rows are inserted.")
        } catch (_: IllegalArgumentException) {
            // The valid first entry must not be inserted when the next entry is invalid.
        }

        assertEquals(listOf(original), database.favoriteMovieDao().getAll())
    }

    @Test
    fun exportRemoveImportPreservesRecentOrderAndOfflineDetailsAfterReopen(): Unit = runBlocking {
        val older = expectedSample().copy(title = "Alpha", note = "Older note\nЗаметка 🎬")
        val newer = expectedSample().copy(
            id = 603,
            title = "Zulu",
            posterPath = "https://image.tmdb.org/t/p/w500/example.jpg",
            addedAt = older.addedAt + 10_000L,
        )
        val dao = database.favoriteMovieDao()
        dao.insert(older)
        dao.insert(newer)
        val exported = repository.exportBackup()
        assertEquals(setOf(older.id, newer.id),
            FavoritesBackupParser.parse(exported).movies.map { it.id }.toSet())

        assertEquals(true, repository.remove(older.id))
        assertEquals(listOf(newer), dao.getAll())
        assertEquals(1, importJson(exported))
        reopenDatabase()

        // Restoring the older row now must not assign it the newest timestamp.
        assertEquals(listOf(newer, older), database.favoriteMovieDao().getAll())
        val state = MovieUiState(
            movies = emptyList(), // No online catalog or TMDB request is needed.
            savedFavorites = repository.observeFavorites().first(),
            favoriteSortOrder = FavoritesSortOrder.RECENTLY_ADDED,
        )
        assertEquals(listOf(newer.id, older.id), state.favoriteMovies.map { it.id })
        assertEquals(listOf(older.id, newer.id),
            state.copy(favoriteSortOrder = FavoritesSortOrder.TITLE).favoriteMovies.map { it.id })
        assertEquals(older.toFavoriteMovie(), state.savedFavorites.single { it.movie.id == older.id })
        assertEquals(newer.toFavoriteMovie(), state.savedFavorites.single { it.movie.id == newer.id })
    }
}
