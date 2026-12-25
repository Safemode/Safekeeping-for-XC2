package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Lets a screen claim the back press while [active], to clear a search before leaving the screen.
 * Released as soon as there is nothing to clear, so back goes back to leaving as usual.
 */
@Composable
fun SearchDismissEffect(
    active: Boolean,
    onDismiss: () -> Unit,
    onDismissChange: ((() -> Unit)?) -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Stays registered across recompositions, so it has to look up the latest callback.
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    DisposableEffect(active) {
        onDismissChange(
            if (active) {
                {
                    currentOnDismiss()
                    focusManager.clearFocus()
                    keyboard?.hide()
                }
            } else {
                null
            }
        )
        onDispose { onDismissChange(null) }
    }
}
