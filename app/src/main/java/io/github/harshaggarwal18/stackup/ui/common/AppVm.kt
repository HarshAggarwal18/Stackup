package io.github.harshaggarwal18.stackup.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.StackUpApp

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as StackUpApp).container

/** A screen's ViewModel built from the app container; survives rotation, dies with the screen. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val c = appContainer()
    return viewModel(key = key) { create(c) }
}
