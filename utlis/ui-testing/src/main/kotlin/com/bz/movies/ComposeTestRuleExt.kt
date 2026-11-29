package com.bz.movies

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule

public const val MAIN_ACTIVITY: String = "com.bz.movies.presentation.MainActivity"
public const val DATABASE_NAME: String = "MoviesDB"
public const val LIST_MOVIE_TITLE: String = "Cruella"
public const val DETAILS_MOVIE_TITLE: String = "Wonder Woman 1984"
public const val DETAILS_RELEASE_DATE: String = "2020-12-16"

private const val TIMEOUT_MS = 10_000L

public fun ComposeTestRule.waitUntilShown(matcher: SemanticsMatcher) {
    waitUntil(TIMEOUT_MS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}

public fun ComposeTestRule.waitUntilGone(matcher: SemanticsMatcher) {
    waitUntil(TIMEOUT_MS) { onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }
}
