package com.raulalvarado.nakama.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.delay

@Composable
fun RequestTvFocus(
    focusRequester: FocusRequester,
    isTv: Boolean,
    key: Any? = Unit,
) {
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(isTv, windowInfo.isWindowFocused, key) {
        if (!isTv || !windowInfo.isWindowFocused) return@LaunchedEffect
        delay(450)
        runCatching { focusRequester.requestFocus() }
    }
}
