package com.raulalvarado.nakama.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

data class CoverViewerTarget(
    val url: String,
    val fallbackUrl: String? = null,
    val title: String = "",
)

@Composable
fun FullscreenCover(
    target: CoverViewerTarget,
    isTv: Boolean,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val activity = context.findActivity()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val contentScale = if (isTv || isLandscape) ContentScale.Crop else ContentScale.Fit
    val focusRequester = remember { FocusRequester() }
    var currentUrl by remember(target.url) { mutableStateOf(target.url) }
    var showChrome by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val controller = activity?.let {
            WindowCompat.getInsetsController(it.window, it.window.decorView)
        }
        if (!isTv) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (!isTv) controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(Unit) {
        if (isTv) {
            delay(120)
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(Unit) {
        delay(2_600)
        showChrome = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
    ) {
        AsyncImage(
            model = currentUrl,
            contentDescription = target.title,
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize(),
            onError = {
                val fallback = target.fallbackUrl
                if (!fallback.isNullOrBlank() && currentUrl != fallback) {
                    currentUrl = fallback
                }
            },
        )

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.7f),
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            start = if (isTv) 36.dp else 20.dp,
                            end = if (isTv) 36.dp else 20.dp,
                            bottom = if (isTv) 28.dp else 20.dp,
                        ),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (isTv) 22.sp else 18.sp,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Toca o pulsa Atrás para cerrar",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = if (isTv) 11.sp else 9.sp,
                        ),
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            }
        }
    }
}
