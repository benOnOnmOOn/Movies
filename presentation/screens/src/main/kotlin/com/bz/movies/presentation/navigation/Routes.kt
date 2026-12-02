package com.bz.movies.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

internal sealed interface TopLevelRoute : NavKey

@Serializable
internal data object PlayingNowRoute : TopLevelRoute

@Serializable
internal data object PopularRoute : TopLevelRoute

@Serializable
internal data object FavoriteRoute : TopLevelRoute

@Serializable
internal data object MoreRoute : TopLevelRoute

@Serializable
internal data class MovieDetailsRoute(val id: Int) : NavKey
