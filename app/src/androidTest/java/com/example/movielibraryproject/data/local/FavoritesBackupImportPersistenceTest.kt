package com.example.movielibraryproject.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.movielibraryproject.data.backup.FavoritesBackupParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoritesBackupImportPersistenceTest {
    private lateinit var context: Context
    private lateinit var database: MovieDatabase
    private val databaseName = "backup-import-${System.nanoTime()}.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = openDatabase()
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun exportDeleteImportAndRestartRestoresDetailsNoteTimestampAndOrder() = runBlocking {
        val dao = database.favoriteMovieDao()
        val restoredTimestamp = 1_760_000_000_100L
        val existingTimestamp = 1_760_000_000_200L
        dao.insert(movie(id = 1726, title = "Iron Man", addedAt = restoredTimestamp))
        dao.insert(
            movie(
                id = 603,
                title = "The Matrix",
                note = "Original local note",
                addedAt = existingTimestamp
            )
        )
        dao.updateNote(1726, "Rewatch after the credits")

        val repository = FavoritesRepository(dao)
        val exportedJson = repository.exportBackup()
        val backup = FavoritesBackupParser.parse(exportedJson)
        val exportedIronMan = backup.movies.single { it.id == 1726 }
        assertEquals("Rewatch after the credits", exportedIronMan.note)
        assertEquals(restoredTimestamp, exportedIronMan.addedAt)
        assertEquals(2, backup.movies.size)

        // A note edited after export must win when the same ID is imported again.
        dao.updateNote(603, "Newer local note")
        assertEquals(1, dao.deleteById(1726))
        assertEquals(1, dao.getAll().size)

        assertEquals(1, repository.restoreBackup(backup))
        val afterImport = dao.getAll()
        assertEquals(2, afterImport.size)
        assertEquals(listOf(603, 1726), afterImport.map { it.id })
        assertEquals("Newer local note", afterImport[0].note)
        assertEquals("Iron Man", afterImport[1].title)
        assertEquals("Rewatch after the credits", afterImport[1].note)
        assertEquals(restoredTimestamp, afterImport[1].addedAt)
        assertEquals("Iron Man overview", afterImport[1].overview)
        assertEquals("/1726.jpg", afterImport[1].posterPath)
        assertEquals(2008, afterImport[1].releaseYear)
        assertEquals("Action|Drama", afterImport[1].genres)
        assertEquals(7.7, afterImport[1].rating, 0.0)

        database.close()
        database = openDatabase()

        val afterRestart = database.favoriteMovieDao().getAll()
        assertEquals(2, afterRestart.size)
        assertEquals(listOf(603, 1726), afterRestart.map { it.id })
        assertEquals("Newer local note", afterRestart[0].note)
        assertEquals("Rewatch after the credits", afterRestart[1].note)
        assertEquals(restoredTimestamp, afterRestart[1].addedAt)

        val recentlyAdded = FavoritesRepository(database.favoriteMovieDao())
            .observeFavorites()
            .first()
        assertEquals(listOf(603, 1726), recentlyAdded.map { it.movie.id })
    }

    @Test
    fun duplicateBackupIdKeepsNewerLocalNoteAndRowCount() = runBlocking {
        val dao = database.favoriteMovieDao()
        val existingTimestamp = 1_760_000_000_200L
        dao.insert(
            movie(
                id = 603,
                title = "The Matrix",
                note = "Original local note",
                addedAt = existingTimestamp
            )
        )
        val repository = FavoritesRepository(dao)
        val backup = FavoritesBackupParser.parse(repository.exportBackup())

        dao.updateNote(603, "Newer local note")

        assertEquals(0, repository.restoreBackup(backup))
        val saved = dao.getAll()
        assertEquals(1, saved.size)
        assertEquals("Newer local note", saved.single().note)
        assertEquals(existingTimestamp, saved.single().addedAt)
    }

    @Test
    fun malformedJsonDoesNotChangeSavedFavorites() = runBlocking {
        val dao = database.favoriteMovieDao()
        dao.insert(movie(id = 7, title = "Existing movie", note = "Keep this note", addedAt = 700L))
        val repository = FavoritesRepository(dao)

        val error = try {
            importJson(repository, """{"version":1,"movies":[""")
            null
        } catch (error: IllegalArgumentException) {
            error
        }

        assertNotNull(error)
        val saved = dao.getAll()
        assertEquals(1, saved.size)
        assertEquals(7, saved.single().id)
        assertEquals("Keep this note", saved.single().note)
        assertEquals(700L, saved.single().addedAt)
    }

    private fun openDatabase(): MovieDatabase =
        Room.databaseBuilder(context, MovieDatabase::class.java, databaseName).build()

    private suspend fun importJson(repository: FavoritesRepository, json: String): Int =
        repository.restoreBackup(FavoritesBackupParser.parse(json))

    private fun movie(
        id: Int,
        title: String,
        note: String = "",
        addedAt: Long
    ) = FavoriteMovieEntity(
        id = id,
        title = title,
        overview = "$title overview",
        posterPath = "/$id.jpg",
        releaseYear = 2008,
        genres = "Action|Drama",
        rating = 7.7,
        note = note,
        addedAt = addedAt
    )
}
