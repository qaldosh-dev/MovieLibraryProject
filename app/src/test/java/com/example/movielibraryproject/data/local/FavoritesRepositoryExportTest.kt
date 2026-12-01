package com.example.movielibraryproject.data.local

import com.example.movielibraryproject.data.backup.FavoritesBackupParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoritesRepositoryExportTest {
    @Test
    fun exportBackupPreservesFavoritesAndCanBeReadByImporter() = runTest {
        val note = "Пересмотреть\nс семьёй — mañana 🎬"
        val timestamp = 1_760_000_000_123L
        val repository = FavoritesRepository(
            FakeFavoriteMovieDao(
                listOf(
                    FavoriteMovieEntity(
                        id = 1726,
                        title = "Iron Man",
                        overview = "A test movie",
                        posterPath = null,
                        releaseYear = 2008,
                        genres = "Action|Science Fiction",
                        rating = 7.7,
                        note = note,
                        addedAt = timestamp,
                    ),
                    FavoriteMovieEntity(
                        id = 603,
                        title = "The Matrix",
                        overview = "Another test movie",
                        posterPath = "/matrix.jpg",
                        releaseYear = 1999,
                        genres = "Action|Science Fiction",
                        rating = 8.7,
                        note = "Classic",
                        addedAt = 1_760_000_000_456L,
                    ),
                )
            )
        )

        val backup = FavoritesBackupParser.parse(repository.exportBackup())
        val movie = backup.movies.single { it.id == 1726 }
        val secondMovie = backup.movies.single { it.id == 603 }

        assertEquals(1, backup.version)
        assertEquals(2, backup.movies.size)
        assertEquals(1726, movie.id)
        assertEquals(listOf("Action", "Science Fiction"), movie.genres)
        assertEquals(note, movie.note)
        assertEquals(timestamp, movie.addedAt)
        assertNull(movie.posterUrl)
        assertEquals("Classic", secondMovie.note)
        assertEquals(1_760_000_000_456L, secondMovie.addedAt)
    }

    @Test
    fun exportBackupProducesAnImportableEmptyCollection() = runTest {
        val repository = FavoritesRepository(FakeFavoriteMovieDao(emptyList()))

        val backup = FavoritesBackupParser.parse(repository.exportBackup())

        assertEquals(1, backup.version)
        assertEquals(0, backup.movies.size)
    }

    private class FakeFavoriteMovieDao(
        private val favorites: List<FavoriteMovieEntity>
    ) : FavoriteMovieDao {
        override suspend fun insert(movie: FavoriteMovieEntity): Long = -1L

        override suspend fun insertAll(movies: List<FavoriteMovieEntity>): List<Long> =
            List(movies.size) { -1L }

        override fun observeAll(): Flow<List<FavoriteMovieEntity>> = emptyFlow()

        override suspend fun getAll(): List<FavoriteMovieEntity> = favorites

        override fun observeById(id: Int): Flow<FavoriteMovieEntity?> = emptyFlow()

        override suspend fun updateNote(id: Int, note: String): Int = 0

        override suspend fun deleteById(id: Int): Int = 0
    }
}
