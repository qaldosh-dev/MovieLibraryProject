
package com.example.movielibraryproject.data.local

import com.example.movielibraryproject.model.Movie
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.example.movielibraryproject.data.backup.FavoritesBackup
import com.example.movielibraryproject.data.backup.BackupMovie
import com.google.gson.GsonBuilder

class FavoritesRepository(
    private val dao: FavoriteMovieDao
) {

    fun observeFavorites(): Flow<List<FavoriteMovie>> =
        dao.observeAll().map { list ->
            list.map { it.toFavoriteMovie() }
        }

    fun observeFavorite(id: Int): Flow<FavoriteMovie?> =
        dao.observeById(id).map { entity ->
            entity?.toFavoriteMovie()
        }

    suspend fun save(movie: Movie): Boolean =
        dao.insert(movie.toEntity()) != -1L

    suspend fun restoreBackup(backup: FavoritesBackup): Int {
        val movies = backup.movies.map { it.toEntity() }
        return dao.insertAll(movies).count { it != -1L }
    }

    suspend fun updateNote(id: Int, note: String): Boolean =
        dao.updateNote(id, note) > 0

    suspend fun remove(id: Int): Boolean =
        dao.deleteById(id) > 0

    suspend fun exportBackup(): String {
        val movies = dao.getAll().map { entity ->
            BackupMovie(
                id = entity.id,
                title = entity.title,
                year = entity.releaseYear,
                genres = entity.genres
                    .split(GENRE_SEPARATOR)
                    .filter { it.isNotBlank() },
                rating = entity.rating,
                overview = entity.overview,
                posterUrl = entity.posterPath,
                note = entity.note,
                addedAt = entity.addedAt
            )
        }

        val backup = FavoritesBackup(
            version = 1,
            movies = movies
        )

        return GsonBuilder().create().toJson(backup)
    }
}
