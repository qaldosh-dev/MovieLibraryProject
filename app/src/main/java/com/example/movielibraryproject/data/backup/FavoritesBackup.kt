package com.example.movielibraryproject.data.backup

data class FavoritesBackup(
    val version: Int,
    val movies: List<BackupMovie>,
)

data class BackupMovie(
    val id: Int,
    val title: String,
    val year: Int?,
    val genres: List<String>,
    val rating: Double,
    val overview: String,
    val posterUrl: String?,
    val note: String,
    val addedAt: Long,
)