package com.raulalvarado.nakama.ui

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.ArcDto
import com.raulalvarado.nakama.data.CatalogCache
import com.raulalvarado.nakama.data.SagaDto
import com.raulalvarado.nakama.data.arcCountLabel
import com.raulalvarado.nakama.data.coverFor
import com.raulalvarado.nakama.data.episodeCountLabel
import com.raulalvarado.nakama.data.statusLabel

@Composable
fun SagaScreen(
    saga: SagaDto,
    isTv: Boolean,
    onBack: () -> Unit,
    onArc: (String) -> Unit,
    onShowCover: (CoverViewerTarget) -> Unit,
) {
    val horizontal = if (isTv) 48.dp else 16.dp
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = when {
        isTv -> 3
        isLandscape -> 2
        else -> 1
    }
    val firstArcFocus = remember { FocusRequester() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTv) 250.dp else 190.dp)
                    .background(NakamaSurface),
            ) {
                CoverBackdrop(
                    url = saga.coverFor(true),
                    title = saga.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, NakamaBg.copy(alpha = 0.65f), NakamaBg)
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = horizontal,
                            end = horizontal,
                            bottom = if (isTv) 18.dp else 12.dp,
                        )
                        .fillMaxWidth(0.9f),
                ) {
                    Text(
                        text = "${saga.arcCount.arcCountLabel()} · ${saga.episodeCount.episodeCountLabel()}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 12.sp else 9.sp),
                        color = NakamaCyan,
                        letterSpacing = 1.5.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = saga.title,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = if (isTv) 42.sp else 30.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (saga.description.isNotBlank()) {
                        Text(
                            text = saga.description,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (isTv) 12.sp else 10.sp),
                            color = NakamaText.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (isTv) 8.dp else 6.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = horizontal, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 16.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 14.dp else 10.dp),
            ) {
                itemsIndexed(saga.arcs, key = { _, arc -> arc.slug }) { index, arc ->
                    val largeCover = if (CatalogCache.showCovers) arc.coverFor(large = true, saga = saga) else null
                    val normalCover = if (CatalogCache.showCovers) arc.coverFor(large = false, saga = saga) else null
                    ArcGridCard(
                        arc = arc,
                        saga = saga,
                        isTv = isTv,
                        modifier = if (index == 0) Modifier.focusRequester(firstArcFocus) else Modifier,
                        onClick = { onArc(arc.slug) },
                        onLongClick = largeCover?.let { url ->
                            { onShowCover(CoverViewerTarget(url, normalCover, arc.title)) }
                        },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = horizontal, top = if (isTv) 12.dp else 8.dp)
                .size(if (isTv) 52.dp else 44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.38f)),
            contentAlignment = Alignment.Center,
        ) {
            TvIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                onClick = onBack,
                isTv = isTv,
                modifier = Modifier.focusProperties { down = firstArcFocus },
            )
        }
    }
}

@Composable
private fun ArcGridCard(
    arc: ArcDto,
    saga: SagaDto,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, label = "arcFocusScale")
    val shape = RoundedCornerShape(if (isTv) 12.dp else 9.dp)
    val cardCover = if (CatalogCache.showCovers) arc.coverFor(large = false, saga = saga) else null
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .coverCard(onClick = onClick, onLongClick = onLongClick),
    ) {
        if (cardCover != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .border(
                        width = if (focused) 3.dp else 1.dp,
                        color = if (focused) NakamaCyan else Color.White.copy(alpha = 0.1f),
                        shape = shape,
                    )
                    .background(NakamaSurface),
            ) {
                CoverBackdrop(
                    url = cardCover,
                    title = arc.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)))),
                )
                if (focused) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "ABRIR",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp),
                            color = Color(0xFF041014),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(NakamaCyan)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        if (onLongClick != null) {
                            Text(
                                text = "MANTÉN: PORTADA",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (arc.status != "available") {
                    Text(
                        text = arc.statusLabel().uppercase(),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 7.sp),
                        color = Color(0xFF1C0A0D),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (arc.status == "wip") NakamaGold else NakamaRed2)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            ArcCardLabels(arc = arc, isTv = isTv, focused = focused)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) NakamaCyan else Color.White.copy(alpha = 0.1f),
                        shape = shape,
                    )
                    .background(if (focused) NakamaCyan.copy(alpha = 0.1f) else NakamaSurface)
                    .padding(horizontal = if (isTv) 14.dp else 10.dp, vertical = if (isTv) 12.dp else 9.dp),
            ) {
                ArcCardLabels(arc = arc, isTv = isTv, focused = focused)
            }
        }
    }
}

@Composable
private fun ArcCardLabels(
    arc: ArcDto,
    isTv: Boolean,
    focused: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = arc.title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = if (isTv) 19.sp else 14.sp),
            color = if (focused) NakamaCyan else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${arc.episodes.size.episodeCountLabel()} · ${arc.statusLabel()}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 8.sp),
            color = if (focused) NakamaCyan else NakamaMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
