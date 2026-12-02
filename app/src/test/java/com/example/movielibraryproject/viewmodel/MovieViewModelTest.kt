package com.example.movielibraryproject.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.movielibraryproject.data.local.FavoriteMovieDao
import com.example.movielibraryproject.data.local.FavoriteMovieEntity
import com.example.movielibraryproject.data.local.FavoritesRepository
import com.example.movielibraryproject.data.MovieRepository
import com.example.movielibraryproject.data.backup.BackupFileReadResult
import com.example.movielibraryproject.data.backup.BackupFileWriteResult
import com.example.movielibraryproject.data.preferences.FavoritesSortOrder
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.runBlocking
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MovieViewModelTest {

    private lateinit var viewModel: MovieViewModel
    private lateinit var favoritesDao: TestFavoriteMovieDao
    private val sortOrders = MutableStateFlow(FavoritesSortOrder.TITLE)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        favoritesDao = TestFavoriteMovieDao()
        viewModel = MovieViewModel(
            favoritesRepository = FavoritesRepository(favoritesDao),
            sortOrders = sortOrders,
            saveSortOrder = { sortOrders.value = it }
        )
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun initialStateShowsAllMoviesAndNoFavorites() {
        val state = viewModel.uiState.value

        assertEquals(MovieRepository.movies, state.movies)
        assertEquals(MovieRepository.genres, state.genres)
        assertEquals(state.movies, state.filteredMovies)
        assertTrue(state.favoriteMovies.isEmpty())
    }

    @Test
    fun searchIgnoresCaseAndSurroundingSpaces() {
        viewModel.onSearchQueryChange("  iNtEr  ")

        assertEquals(listOf(1), viewModel.uiState.value.filteredMovies.map { it.id })
        assertEquals("  iNtEr  ", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun blankSearchShowsAllMoviesAndUnknownTitleShowsNone() {
        viewModel.onSearchQueryChange("not a movie title")
        assertTrue(viewModel.uiState.value.filteredMovies.isEmpty())

        viewModel.onSearchQueryChange("   ")

        assertEquals(MovieRepository.movies, viewModel.uiState.value.filteredMovies)
    }

    @Test
    fun searchAndGenreApplyTogether() {
        viewModel.onGenreSelected("Science Fiction")
        assertEquals(listOf(1, 2), viewModel.uiState.value.filteredMovies.map { it.id })

        viewModel.onSearchQueryChange("martian")
        assertEquals(listOf(2), viewModel.uiState.value.filteredMovies.map { it.id })

        viewModel.onSearchQueryChange("home")
        assertTrue(viewModel.uiState.value.filteredMovies.isEmpty())
    }

    @Test
    fun selectingSameGenrePreservesSearch() {
        viewModel.onGenreSelected("Comedy")
        viewModel.onSearchQueryChange("home")

        viewModel.onGenreSelected("Comedy")

        assertEquals("home", viewModel.uiState.value.searchQuery)
        assertEquals(listOf(6), viewModel.uiState.value.filteredMovies.map { it.id })
    }

    @Test
    fun changingGenreClearsPreviousSearchAndNullRestoresAllGenres() {
        viewModel.onSearchQueryChange("interstellar")

        viewModel.onGenreSelected("Comedy")
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertEquals(listOf(5, 6), viewModel.uiState.value.filteredMovies.map { it.id })

        viewModel.onGenreSelected(null)
        assertEquals(MovieRepository.movies, viewModel.uiState.value.filteredMovies)
    }

    @Test
    fun favoritesSurviveFilteringAndCanBeRemoved() {
        viewModel.toggleFavorite(1)
        viewModel.toggleFavorite(6)
        viewModel.onGenreSelected("Drama")
        viewModel.onSearchQueryChange("truman")

        assertEquals(setOf(1, 6), viewModel.uiState.value.favoriteIds)
        assertEquals(setOf(1, 6), viewModel.uiState.value.favoriteMovies.map { it.id }.toSet())
        assertEquals(listOf(3), viewModel.uiState.value.filteredMovies.map { it.id })

        viewModel.toggleFavorite(1)
        assertEquals(setOf(6), viewModel.uiState.value.favoriteIds)
        viewModel.toggleFavorite(6)
        assertTrue(viewModel.uiState.value.favoriteMovies.isEmpty())
        assertEquals("truman", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun changingSortOrderReordersFavoriteMovies() {
        viewModel.toggleFavorite(6) // Home Alone
        viewModel.toggleFavorite(1) // Interstellar

        assertEquals(listOf(6, 1), viewModel.uiState.value.favoriteMovies.map { it.id })

        viewModel.setFavoriteSortOrder(FavoritesSortOrder.RECENTLY_ADDED)

        assertEquals(FavoritesSortOrder.RECENTLY_ADDED, sortOrders.value)
        assertEquals(FavoritesSortOrder.RECENTLY_ADDED, viewModel.uiState.value.favoriteSortOrder)
        assertEquals(listOf(1, 6), viewModel.uiState.value.favoriteMovies.map { it.id })
    }

    @Test
    fun unknownMovieIdDoesNotChangeFavorites() {
        viewModel.toggleFavorite(1)

        viewModel.toggleFavorite(-1)

        assertEquals(setOf(1), viewModel.uiState.value.favoriteIds)
    }

    @Test
    fun exportCreatesJsonAndReportsSuccessAfterWriting() = runBlocking {
        viewModel.toggleFavorite(1)
        viewModel.onBackupExportStarted()

        assertEquals(BackupOperationState.Exporting, viewModel.uiState.value.backupOperationState)
        assertTrue(viewModel.createFavoritesBackupJson().contains("\"id\":1"))

        viewModel.onBackupExportSucceeded()

        assertEquals(
            BackupOperationState.Success(BackupOperation.EXPORT),
            viewModel.uiState.value.backupOperationState
        )
    }

    @Test
    fun importRestoresRecordsBeforeReportingSuccess() {
        viewModel.onBackupImportStarted()

        viewModel.importFavoritesBackup(validBackupJson)

        assertEquals(setOf(42), viewModel.uiState.value.favoriteIds)
        assertEquals(
            BackupOperationState.Success(BackupOperation.IMPORT),
            viewModel.uiState.value.backupOperationState
        )
    }

    @Test
    fun backupFailuresAreExposedAndCancellationReturnsToIdle() {
        viewModel.onBackupExportResult(BackupFileWriteResult.Failure(IOException("write failed")))
        assertEquals(
            BackupOperationState.Error("write failed"),
            viewModel.uiState.value.backupOperationState
        )

        viewModel.onBackupImportResult(BackupFileReadResult.Failure(IOException("read failed")))
        assertEquals(
            BackupOperationState.Error("read failed"),
            viewModel.uiState.value.backupOperationState
        )

        viewModel.importFavoritesBackup("not valid JSON")
        assertTrue(viewModel.uiState.value.backupOperationState is BackupOperationState.Error)

        viewModel.onBackupExportResult(BackupFileWriteResult.Cancelled)
        assertEquals(BackupOperationState.Idle, viewModel.uiState.value.backupOperationState)

        viewModel.onBackupImportResult(BackupFileReadResult.Cancelled)
        assertEquals(BackupOperationState.Idle, viewModel.uiState.value.backupOperationState)
    }
}

private val validBackupJson = """
    {"version":1,"movies":[{"id":42,"title":"Test Movie","year":2024,"genres":["Drama"],"rating":7.5,"overview":"A test movie.","posterUrl":null,"note":"Saved note","addedAt":1000}]}
""".trimIndent()

private class TestFavoriteMovieDao : FavoriteMovieDao {
    private val records = MutableStateFlow<List<FavoriteMovieEntity>>(emptyList())

    override fun observeAll() = records

    override suspend fun getAll() = records.value

    override fun observeById(id: Int) =
        records.map { movies -> movies.firstOrNull { it.id == id } }

    override suspend fun insert(movie: FavoriteMovieEntity): Long {
        if (records.value.any { it.id == movie.id }) return -1L
        records.update { listOf(movie) + it }
        return movie.id.toLong()
    }

    override suspend fun insertAll(movies: List<FavoriteMovieEntity>): List<Long> =
        movies.map { insert(it) }

    override suspend fun updateNote(id: Int, note: String): Int {
        if (records.value.none { it.id == id }) return 0
        records.update { movies ->
            movies.map { if (it.id == id) it.copy(note = note) else it }
        }
        return 1
    }

    override suspend fun deleteById(id: Int): Int {
        if (records.value.none { it.id == id }) return 0
        records.update { movies -> movies.filterNot { it.id == id } }
        return 1
    }
}
