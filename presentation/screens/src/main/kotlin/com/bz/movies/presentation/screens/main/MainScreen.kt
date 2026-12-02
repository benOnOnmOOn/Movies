package com.bz.movies.presentation.screens.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bz.movies.presentation.navigation.BottomNavigationBar
import com.bz.movies.presentation.navigation.MoviesNavHost
import com.bz.movies.presentation.navigation.rememberMoviesNavigationState
import com.bz.movies.presentation.theme.MoviesTheme

@Composable
public fun MainMoviesScreen(modifier: Modifier = Modifier) {
    val navigationState = rememberMoviesNavigationState()

    MoviesTheme {
        Scaffold(
            bottomBar = {
                BottomNavigationBar(navigationState = navigationState)
            }
        ) {
            Surface(
                modifier = Modifier.fillMaxSize().padding(it),
                color = MaterialTheme.colorScheme.background
            ) {
                MoviesNavHost(
                    navigationState = navigationState,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
