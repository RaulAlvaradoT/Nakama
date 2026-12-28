package com.raulalvarado.nakama.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
fun CoverPlaceholder(
    title: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(Color(0xFF1A1D24), Color(0xFF0C0F14), Color(0xFF2A0C12))
            )
        ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "☼",
                color = NakamaGold.copy(alpha = 0.65f),
                fontSize = if (compact) 18.sp else 28.sp,
            )
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = if (compact) 13.sp else 20.sp),
                color = NakamaText.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
fun CoverImage(
    url: String?,
    title: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    compact: Boolean = false,
) {
    if (url.isNullOrBlank()) {
        CoverPlaceholder(title = title, modifier = modifier, compact = compact)
    } else {
        AsyncImage(
            model = url,
            contentDescription = title,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

@Composable
fun CoverBackdrop(
    url: String?,
    title: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = title,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        BoxWithConstraints(
            modifier = modifier.background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2A0C12),
                        Color(0xFF10141B),
                        Color(0xFF07080A),
                    ),
                    radius = 1200f,
                )
            ),
            contentAlignment = Alignment.Center,
        ) {
            val wordmarkSize = minOf(maxWidth.value * 0.16f, maxHeight.value * 0.28f)
                .coerceAtLeast(18f)
            Text(
                text = "ONE PACE",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = wordmarkSize.sp,
                    letterSpacing = (wordmarkSize * 0.14f).sp,
                ),
                color = Color.White.copy(alpha = 0.055f),
                maxLines = 1,
            )
        }
    }
}
