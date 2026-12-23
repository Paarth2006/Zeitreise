package com.paarth.zeitreise.ui.globe

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * Makes the system's back button or gesture call [close], which closes what is on top. While it's
 * `null` nothing is open, and going back leaves the app as usual.
 */
@Composable
internal fun BackCloses(close: (() -> Unit)?) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = close != null,
        onBackCompleted = { close?.invoke() },
    )
}
