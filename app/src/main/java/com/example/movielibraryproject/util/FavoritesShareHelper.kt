package com.example.movielibraryproject.util

import android.content.Context
import android.content.Intent
import com.example.movielibraryproject.model.Movie

fun shareFavorites(context: Context, movies: List<Movie>) {
    if (movies.isEmpty()) return

    val text = formatFavoritesForShare(movies)

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }

    context.startActivity(Intent.createChooser(intent, null))
}
