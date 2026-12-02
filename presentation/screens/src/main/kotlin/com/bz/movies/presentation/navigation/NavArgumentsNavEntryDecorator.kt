package com.bz.movies.presentation.navigation

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.defaultViewModelCreationExtras
import androidx.lifecycle.defaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntryDecorator

private const val NAV_ARGUMENTS_KEY = "com.bz.movies.presentation.navigation.NAV_ARGUMENTS"

internal fun navArguments(arguments: Bundle): Map<String, Any> =
    mapOf(NAV_ARGUMENTS_KEY to arguments)

@Composable
internal fun <T : Any> rememberNavArgumentsNavEntryDecorator(): NavEntryDecorator<T> =
    remember { NavArgumentsNavEntryDecorator() }

internal class NavArgumentsNavEntryDecorator<T : Any> :
    NavEntryDecorator<T>(
        decorate = { entry ->
            val arguments = entry.metadata[NAV_ARGUMENTS_KEY] as? Bundle
            if (arguments == null) {
                entry.Content()
            } else {
                val parent = checkNotNull(LocalViewModelStoreOwner.current) {
                    "NavArgumentsNavEntryDecorator must run after the ViewModelStore decorator"
                }
                val owner = remember(parent, arguments) {
                    ArgumentsViewModelStoreOwner(parent, arguments)
                }
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    entry.Content()
                }
            }
        }
    )

private class ArgumentsViewModelStoreOwner(
    private val parent: ViewModelStoreOwner,
    private val arguments: Bundle
) : ViewModelStoreOwner by parent,
    HasDefaultViewModelProviderFactory {

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = parent.defaultViewModelProviderFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras(parent.defaultViewModelCreationExtras).apply {
            set(DEFAULT_ARGS_KEY, arguments)
        }
}
