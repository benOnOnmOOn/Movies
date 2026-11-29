package com.bz.movies.presentation.screens.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.bz.dto.ExchangeRateDto
import com.bz.movies.presentation.screens.common.MovieDetailState
import com.bz.movies.presentation.screens.common.MovieItem
import com.bz.movies.presentation.screens.common.MoviesState
import com.bz.movies.presentation.screens.more.Language
import com.bz.movies.presentation.screens.more.MoreState

private val PREVIEW_MOVIES = listOf(
    MovieItem(
        id = 337404,
        posterUrl = "",
        title = "Cruella",
        releaseDate = "2021-05-26",
        rating = 87,
        language = "en"
    ),
    MovieItem(
        id = 464052,
        posterUrl = "",
        title = "Wonder Woman 1984",
        releaseDate = "2020-12-16",
        rating = 68,
        language = "en"
    ),
    MovieItem(
        id = 1726,
        posterUrl = "",
        title = "Iron Man",
        releaseDate = "2008-04-30",
        rating = 76,
        language = "en"
    ),
    MovieItem(
        id = 129,
        posterUrl = "",
        title = "Spirited Away",
        releaseDate = "2001-07-20",
        rating = 85,
        language = "ja"
    )
)

internal class MoviesStatePreviewProvider : PreviewParameterProvider<MoviesState> {
    override val values: Sequence<MoviesState> = sequenceOf(
        MoviesState(isLoading = true),
        MoviesState(isLoading = false, playingNowMovies = PREVIEW_MOVIES),
        MoviesState(isLoading = false, isRefreshing = true, playingNowMovies = PREVIEW_MOVIES),
        MoviesState(isLoading = false)
    )
}

internal class MovieDetailStatePreviewProvider : PreviewParameterProvider<MovieDetailState> {
    override val values: Sequence<MovieDetailState> = sequenceOf(
        MovieDetailState(isLoading = true),
        MovieDetailState(isLoading = false, movieDetails = PREVIEW_MOVIES[1]),
        MovieDetailState(isLoading = false, movieDetails = PREVIEW_MOVIES[3])
    )
}

internal class MoreStatePreviewProvider : PreviewParameterProvider<MoreState> {
    override val values: Sequence<MoreState> = sequenceOf(
        MoreState(),
        MoreState(
            language = Language.ENG,
            exchangeRate = ExchangeRateDto(code = "EUR", exchangeRate = 0.92f),
            selectedCurrency = "EUR"
        ),
        MoreState(
            language = Language.POL,
            exchangeRate = ExchangeRateDto(code = "PLN", exchangeRate = 3.98f),
            selectedCurrency = "PLN"
        )
    )
}
