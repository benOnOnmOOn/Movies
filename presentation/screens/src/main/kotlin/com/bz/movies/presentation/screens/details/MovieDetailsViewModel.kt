package com.bz.movies.presentation.screens.details

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.bz.movies.presentation.screens.common.MovieDetailState
import com.bz.movies.presentation.screens.common.MovieEffect
import com.bz.movies.presentation.screens.common.MovieItem
import com.bz.movies.presentation.screens.utils.createCustomAppWatcher
import com.bz.network.repository.EmptyBodyException
import com.bz.network.repository.HttpException
import com.bz.network.repository.MovieRepository
import com.bz.network.repository.NoInternetException
import dagger.Lazy
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.random.Random
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@SuppressLint("MainScopeUsage")
@HiltViewModel(assistedFactory = MovieDetailsViewModel.Factory::class)
internal class MovieDetailsViewModel @AssistedInject constructor(
    @Assisted private val movieId: Int,
    private val movieRepository: Lazy<MovieRepository>
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(movieId: Int): MovieDetailsViewModel
    }

    private val _state = MutableStateFlow(MovieDetailState())
    val state: StateFlow<MovieDetailState> = _state.asStateFlow()

    private val _effect: Channel<MovieEffect> = Channel()
    val effect = _effect.receiveAsFlow()

    init {
        createCustomAppWatcher()
        MainScope().launch(Dispatchers.IO) {
            delay(1.hours)
            _effect.send(MovieEffect.UnknownError)
        }
        fetchMovieDetails()
    }

    @Suppress("MagicNumber")
    private fun fetchMovieDetails() = viewModelScope.launch(Dispatchers.IO) {
        val result = movieRepository.get().getMovieDetail(movieId)
        result.onSuccess { data ->
            _state.update {
                MovieDetailState(
                    isLoading = false,
                    movieDetails = MovieItem(
                        id = movieId,
                        language = data.language,
                        posterUrl = data.posterUrl,
                        title = data.title,
                        rating = Random.nextInt(40, 90),
                        releaseDate = data.publicationDate
                    )
                )
            }
        }
        result.onFailure {
            val error =
                when (it) {
                    is NoInternetException, is HttpException, is EmptyBodyException ->
                        MovieEffect.NetworkConnectionError

                    else -> MovieEffect.UnknownError
                }
            _effect.send(error)
            Logger.e("Loading error", it)
            _state.update { MovieDetailState(isLoading = false) }
        }
    }
}
