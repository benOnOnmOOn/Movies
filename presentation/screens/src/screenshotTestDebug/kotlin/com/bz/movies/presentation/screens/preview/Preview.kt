package com.bz.movies.presentation.screens.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.bz.movies.presentation.screens.R
import com.bz.movies.presentation.screens.common.MovieDetailState
import com.bz.movies.presentation.screens.common.MoviesListContent
import com.bz.movies.presentation.screens.common.MoviesState
import com.bz.movies.presentation.screens.details.MovieDetailsScreen
import com.bz.movies.presentation.screens.favorite.FavoriteScreen
import com.bz.movies.presentation.screens.more.MoreScreen
import com.bz.movies.presentation.screens.more.MoreState
import com.bz.movies.presentation.theme.MoviesTheme

@PreviewTest
@Preview(showBackground = true)
@Composable
private fun MovieDetailsScreenPreview(
    @PreviewParameter(MovieDetailStatePreviewProvider::class) state: MovieDetailState
) {
    MoviesTheme {
        MovieDetailsScreen(state = state)
    }
}

@PreviewTest
@Preview(showBackground = true)
@Composable
private fun FavoriteScreenPreview(
    @PreviewParameter(MoviesStatePreviewProvider::class) state: MoviesState
) {
    MoviesTheme {
        FavoriteScreen(state = state) {}
    }
}

@PreviewTest
@Preview(showBackground = true)
@Composable
private fun MoreScreenPreview(@PreviewParameter(MoreStatePreviewProvider::class) state: MoreState) {
    MoviesTheme {
        MoreScreen(state = state) {}
    }
}

@PreviewTest
@Preview(showBackground = true)
@Composable
private fun PlayingNowScreenPreview(
    @PreviewParameter(MoviesStatePreviewProvider::class) state: MoviesState
) {
    MoviesTheme {
        MoviesListContent(title = R.string.playing_now_screen_title, state = state)
    }
}

@PreviewTest
@Preview(showBackground = true)
@Composable
private fun PopularMoviesScreenPreview(
    @PreviewParameter(MoviesStatePreviewProvider::class) state: MoviesState
) {
    MoviesTheme {
        MoviesListContent(title = R.string.popular_now_screen_title, state = state)
    }
}

@PreviewTest
@Preview(showBackground = true)
@Composable
private fun MoreScreenEuroPreview() {
    MoviesTheme {
        MoreScreen(state = MoreStatePreviewProvider().values.elementAt(1)) {}
    }
}
