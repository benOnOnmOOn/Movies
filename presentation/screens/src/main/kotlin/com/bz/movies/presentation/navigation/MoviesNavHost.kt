package com.bz.movies.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.bz.movies.presentation.screens.details.MovieDetailsScreen
import com.bz.movies.presentation.screens.details.MovieDetailsViewModel
import com.bz.movies.presentation.screens.favorite.FavoriteScreen
import com.bz.movies.presentation.screens.more.MoreScreen
import com.bz.movies.presentation.screens.playingNow.PlayingNowScreen
import com.bz.movies.presentation.screens.popular.PopularMoviesScreen

@Composable
internal fun MoviesNavHost(navigationState: MoviesNavigationState, modifier: Modifier = Modifier) {
    NavDisplay(
        modifier = modifier,
        backStack = navigationState.entries,
        onBack = navigationState::goBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<PlayingNowRoute> {
                PlayingNowScreen()
            }
            entry<PopularRoute> {
                PopularMoviesScreen(
                    onMovieClick = { id -> navigationState.navigate(MovieDetailsRoute(id)) }
                )
            }
            entry<MovieDetailsRoute> { route ->
                MovieDetailsScreen(
                    movieDetailsViewModel =
                        hiltViewModel<MovieDetailsViewModel, MovieDetailsViewModel.Factory>(
                            creationCallback = { factory -> factory.create(route.id) }
                        )
                )
            }
            entry<FavoriteRoute> {
                FavoriteScreen()
            }
            entry<MoreRoute> {
                MoreScreen(hiltViewModel())
            }
        }
    )
}
