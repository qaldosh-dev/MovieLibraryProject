package com.example.movielibraryproject.viewmodel

import com.example.movielibraryproject.data.local.FavoriteMovie
import com.example.movielibraryproject.model.Movie
import com.example.movielibraryproject.data.preferences.FavoritesSortOrder

sealed interface BackupOperationState {
    data object Idle : BackupOperationState
    data object Exporting : BackupOperationState
    data object Importing : BackupOperationState
    data class Success(val operation: BackupOperation) : BackupOperationState
    data class Error(val message: String) : BackupOperationState
}

enum class BackupOperation {
    EXPORT,
    IMPORT
}

data class MovieUiState(
    val movies: List<Movie> = emptyList(),
    val genres: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedGenre: String? = null,
    val savedFavorites: List<FavoriteMovie> = emptyList(),
    val catalogLoadState: CatalogLoadState = CatalogLoadState.Success,
    val favoriteSortOrder: FavoritesSortOrder = FavoritesSortOrder.TITLE,
    val backupOperationState: BackupOperationState = BackupOperationState.Idle
) {
    val filteredMovies: List<Movie>
        get() = movies.filter { movie ->
            val matchesQuery = movie.title.contains(searchQuery.trim(), ignoreCase = true)
            val matchesGenre = selectedGenre == null || selectedGenre in movie.genres
            matchesQuery && matchesGenre
        }

    val favoriteIds: Set<Int>
        get() = savedFavorites.map { it.movie.id }.toSet()

    val favoriteMovies: List<Movie>
        get() {
            val movies = savedFavorites.map { it.movie }

            return when (favoriteSortOrder) {
                FavoritesSortOrder.TITLE -> movies.sortedBy { it.title.lowercase() }
                FavoritesSortOrder.RECENTLY_ADDED -> movies
            }
        }
}
