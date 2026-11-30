package com.example.movielibraryproject.data.backup

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.Strictness

object FavoritesBackupParser {
    private val gson = GsonBuilder()
        .setStrictness(Strictness.STRICT)
        .create()

    fun parse(json: String): FavoritesBackup {
        val document = try {
            gson.fromJson(json, JsonObject::class.java)
        } catch (error: JsonParseException) {
            throw IllegalArgumentException("Invalid backup JSON.", error)
        } ?: throw IllegalArgumentException("The backup is empty.")

        require(document.numberText("version")?.toIntOrNull() == 1) {
            "Unsupported backup version."
        }

        val movies = document.get("movies")
        require(movies != null && movies.isJsonArray) {
            "The backup must contain a movies array."
        }
        movies.asJsonArray.forEachIndexed { index, entry ->
            require(entry.isJsonObject) {
                "Movie ${index + 1} must be an object."
            }
            validateMovie(entry.asJsonObject, index + 1)
        }

        return gson.fromJson(document, FavoritesBackup::class.java)
    }

    private fun validateMovie(movie: JsonObject, position: Int) {
        val id = movie.numberText("id")?.toIntOrNull()
        require(id != null && id > 0) { "Movie $position has an invalid ID." }

        val addedAt = movie.numberText("addedAt")?.toLongOrNull()
        require(addedAt != null && addedAt >= 0) {
            "Movie $position has an invalid addedAt timestamp."
        }

        val rating = movie.numberText("rating")?.toDoubleOrNull()
        require(rating != null && rating.isFinite()) {
            "Movie $position has an invalid rating."
        }

        for (field in listOf("title", "overview", "note")) {
            val value = movie.get(field)
            require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isString) {
                "Movie $position must have a text field named $field."
            }
        }

        val genres = movie.get("genres")
        require(
            genres != null && genres.isJsonArray &&
                    genres.asJsonArray.all { it.isJsonPrimitive && it.asJsonPrimitive.isString }
        ) {
            "Movie $position must have an array of genre names."
        }

        val year = movie.get("year")
        require(year == null || year.isJsonNull || movie.numberText("year")?.toIntOrNull() != null) {
            "Movie $position has an invalid year."
        }

        val posterUrl = movie.get("posterUrl")
        require(
            posterUrl == null || posterUrl.isJsonNull ||
                    (posterUrl.isJsonPrimitive && posterUrl.asJsonPrimitive.isString)
        ) {
            "Movie $position has an invalid poster URL."
        }
    }

    private fun JsonObject.numberText(field: String): String? =
        get(field)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?.asString
}