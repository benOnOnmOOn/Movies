package com.bz.movies.presentation.navigation

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.rememberHiltViewModelFactory
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.defaultViewModelCreationExtras
import androidx.lifecycle.defaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
internal inline fun <reified VM : ViewModel> hiltViewModelWithArgs(args: Bundle): VM {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    return viewModel(
        viewModelStoreOwner = owner,
        factory = rememberHiltViewModelFactory(owner.defaultViewModelProviderFactory),
        extras = MutableCreationExtras(owner.defaultViewModelCreationExtras).apply {
            set(DEFAULT_ARGS_KEY, args)
        }
    )
}
