package com.raulalvarado.nakama.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun Modifier.coverCard(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier {
    val scope = rememberCoroutineScope()
    var pressJob by remember { mutableStateOf<Job?>(null) }
    var longPressFired by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { pressJob?.cancel() }
    }

    return this
        .focusable()
        .onKeyEvent { event ->
            val isActivate = event.key == Key.DirectionCenter ||
                event.key == Key.Enter ||
                event.key == Key.Spacebar
            if (!isActivate) return@onKeyEvent false

            when (event.type) {
                KeyEventType.KeyDown -> {
                    if (longPressFired || pressJob?.isActive == true) return@onKeyEvent true
                    if (onLongClick != null) {
                        pressJob = scope.launch {
                            delay(400)
                            longPressFired = true
                            onLongClick()
                        }
                    }
                    true
                }

                KeyEventType.KeyUp -> {
                    pressJob?.cancel()
                    pressJob = null
                    if (longPressFired) {
                        longPressFired = false
                    } else if (
                        onLongClick != null &&
                        event.nativeKeyEvent.eventTime - event.nativeKeyEvent.downTime >= 400L
                    ) {
                        onLongClick()
                    } else {
                        onClick()
                    }
                    true
                }

                else -> false
            }
        }
        .pointerInput(onClick, onLongClick) {
            detectTapGestures(
                onTap = { onClick() },
                onLongPress = { onLongClick?.invoke() },
            )
        }
        .semantics {
            onClick(label = "Abrir") {
                onClick()
                true
            }
            if (onLongClick != null) {
                onLongClick(label = "Ver portada") {
                    onLongClick()
                    true
                }
            }
        }
}
