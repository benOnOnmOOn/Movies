package com.bz.movies.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack

private val START_ROUTE: TopLevelRoute = PlayingNowRoute

@Stable
internal class MoviesNavigationState(
    currentTabIndex: MutableIntState,
    private val backStacks: Map<TopLevelRoute, NavBackStack<NavKey>>
) {
    private var tabIndex by currentTabIndex

    val currentTab: TopLevelRoute
        get() = TOP_LEVEL_DESTINATIONS[tabIndex].route

    val entries: List<NavKey>
        get() = listOf(START_ROUTE, currentTab).distinct().flatMap { backStacks.getValue(it) }

    fun selectTab(route: TopLevelRoute) {
        tabIndex = TOP_LEVEL_DESTINATIONS.indexOfFirst { it.route == route }
    }

    fun navigate(key: NavKey) {
        if (key is TopLevelRoute) {
            selectTab(key)
        } else {
            backStacks.getValue(currentTab).add(key)
        }
    }

    fun goBack() {
        val stack = backStacks.getValue(currentTab)
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        } else {
            selectTab(START_ROUTE)
        }
    }
}

@Composable
internal fun rememberMoviesNavigationState(): MoviesNavigationState {
    val currentTabIndex = rememberSaveable { mutableIntStateOf(0) }
    val playingNow = rememberNavBackStack(PlayingNowRoute)
    val popular = rememberNavBackStack(PopularRoute)
    val favorite = rememberNavBackStack(FavoriteRoute)
    val more = rememberNavBackStack(MoreRoute)
    return remember(currentTabIndex, playingNow, popular, favorite, more) {
        MoviesNavigationState(
            currentTabIndex = currentTabIndex,
            backStacks = mapOf(
                PlayingNowRoute to playingNow,
                PopularRoute to popular,
                FavoriteRoute to favorite,
                MoreRoute to more
            )
        )
    }
}
