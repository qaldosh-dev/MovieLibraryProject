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

        return gson.fromJson(document, FavoritesBackup::class.java)
    }

    private fun JsonObject.numberText(field: String): String? =
        get(field)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?.asString
}