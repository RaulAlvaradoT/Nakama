@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.raulalvarado.nakama.ui

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.CatalogDto
import com.raulalvarado.nakama.data.EpisodeRef
import com.raulalvarado.nakama.data.SagaDto
import com.raulalvarado.nakama.data.arcCountLabel
import com.raulalvarado.nakama.data.coverFor
import com.raulalvarado.nakama.data.episodeCountLabel
import com.raulalvarado.nakama.data.toDurationLabel
import kotlinx.coroutines.delay

private val NoHeroFocusScroll = object : BringIntoViewResponder {
    override fun calculateRectForParent(rect: Rect): Rect = rect
    override suspend fun bringChildIntoView(localRect: () -> Rect?) = Unit
}

private object MinimalBringIntoViewSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = offset + size
        return when {
            offset < 0f -> offset
            end > containerSize -> end - containerSize
            else -> 0f
        }
    }
}

@Composable
fun HomeScreen(
    state: UiState,
    isTv: Boolean,
    continueItem: EpisodeRef?,
    onSaga: (String) -> Unit,
    onArc: (String) -> Unit,
    onPlay: (String) -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onClearError: () -> Unit,
    onShowCover: (CoverViewerTarget) -> Unit,
) {
    val catalog = state.catalog
    if (catalog == null) {
        LoadingScreen()
        return
    }

    val horizontal = if (isTv) 48.dp else 16.dp
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = when {
        isTv -> 3
        isLandscape -> 2
        else -> 1
    }
    val heroFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var topFocusTick by remember { mutableIntStateOf(0) }
    var returningToTop by remember { mutableStateOf(false) }
    val focusTop: () -> Unit = {
        val alreadyAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (!returningToTop && !alreadyAtTop) {
            topFocusTick += 1
        }
    }

    LaunchedEffect(topFocusTick) {
        if (topFocusTick > 0) {
            returningToTop = true
            delay(50)
            listState.scrollToItem(0)
            delay(80)
            listState.scrollToItem(0)
            returningToTop = false
        }
    }

    RequestTvFocus(heroFocus, isTv, "home")

    CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoViewSpec) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NakamaBg),
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
            item {
                HomeHero(
                    catalog = catalog,
                    continueItem = continueItem,
                    progress = continueItem?.let { state.progress[it.episode.episodeKey] },
                    isTv = isTv,
                    horizontal = horizontal,
                    focusRequester = heroFocus,
                    onTopFocus = focusTop,
                    onPlay = onPlay,
                    onSaga = onSaga,
                    onArc = onArc,
                )
            }

            if (state.error != null) {
                item {
                    ErrorBanner(
                        message = state.error,
                        onDismiss = onClearError,
                        modifier = Modifier.padding(horizontal = horizontal),
                    )
                }
            }

            item {
                Spacer(Modifier.height(if (isTv) 14.dp else 10.dp))
            }

            items(
                items = catalog.sagas.chunked(columns),
                key = { row -> row.firstOrNull()?.slug ?: "saga-row" },
            ) { row ->
                Row(
                    modifier = Modifier.padding(
                        horizontal = horizontal,
                        vertical = if (isTv) 8.dp else 7.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 16.dp else 10.dp),
                ) {
                    row.forEach { saga ->
                        val largeCover = saga.coverFor(true)
                        val normalCover = saga.coverFor(false)
                        SagaCard(
                            saga = saga,
                            isTv = isTv,
                            modifier = Modifier.weight(1f),
                            onClick = { onSaga(saga.slug) },
                            onLongClick = largeCover?.let { url ->
                                { onShowCover(CoverViewerTarget(url, normalCover, saga.title)) }
                            },
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            NakamaBg.copy(alpha = 0.96f),
                            NakamaBg.copy(alpha = 0.62f),
                            Color.Transparent,
                        )
                    )
                ),
        ) {
            NakamaTopBar(
                isTv = isTv,
                profile = state.selectedProfile,
                onBack = null,
                title = null,
                onProfile = onProfile,
                onSettings = onSettings,
                showProfile = true,
                showSettings = true,
                updateAvailable = state.updateInfo != null,
                downFocus = heroFocus,
                onActionFocus = focusTop,
            )
        }
        }
    }
}

@Composable
private fun HomeHero(
    catalog: CatalogDto,
    continueItem: EpisodeRef?,
    progress: com.raulalvarado.nakama.data.ProgressEntity?,
    isTv: Boolean,
    horizontal: androidx.compose.ui.unit.Dp,
    focusRequester: FocusRequester,
    onTopFocus: () -> Unit,
    onPlay: (String) -> Unit,
    onSaga: (String) -> Unit,
    onArc: (String) -> Unit,
) {
    val saga = continueItem?.saga ?: catalog.sagas.firstOrNull()
    val arc = continueItem?.arc
    val episode = continueItem?.episode
    val title = arc?.title ?: saga?.title ?: "Nakama"
    val cover = arc?.coverFor(large = true, saga = saga) ?: saga?.coverFor(true)
    val fraction = progress?.let {
        if (it.durationMs > 0) (it.positionMs.toFloat() / it.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    } ?: 0f
    val kicker = if (continueItem != null) {
        "Continuar viendo · Episodio ${episode?.number}"
    } else {
        "Saga destacada"
    }
    val subtitle = if (continueItem != null) {
        buildString {
            append(episode?.title ?: "")
            if (!episode?.title.isNullOrBlank()) append(" · ")
            append("${episode?.durationSeconds?.toDurationLabel() ?: ""}")
        }
    } else {
        saga?.description ?: "Tu viaje por One Pace empieza aquí."
    }

    Box(
        modifier = Modifier
            .bringIntoViewResponder(NoHeroFocusScroll)
            .fillMaxWidth()
            .height(if (isTv) 370.dp else 286.dp)
            .background(NakamaSurface),
    ) {
        CoverBackdrop(
            url = cover,
            title = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(NakamaBg.copy(alpha = 0.96f), NakamaBg.copy(alpha = 0.55f), Color.Transparent),
                        startX = 0f,
                        endX = 1100f,
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, NakamaBg.copy(alpha = 0.8f), NakamaBg),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = horizontal,
                    end = horizontal,
                    bottom = if (isTv) 30.dp else 18.dp,
                )
                .fillMaxWidth(if (isTv) 0.62f else 0.92f),
        ) {
            Text(
                text = kicker.uppercase(),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
                color = NakamaCyan,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(if (isTv) 8.dp else 4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = if (isTv) 54.sp else 34.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (isTv) 5.dp else 3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (isTv) 14.sp else 11.sp),
                color = NakamaText.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (fraction > 0f) {
                Spacer(Modifier.height(if (isTv) 12.dp else 8.dp))
                RedProgress(progress = fraction, modifier = Modifier.fillMaxWidth(if (isTv) 0.55f else 0.75f), height = 4)
            }
            Spacer(Modifier.height(if (isTv) 16.dp else 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (continueItem != null) {
                    NakamaPrimaryButton(
                        text = "Reanudar",
                        onClick = { onPlay(continueItem.episode.episodeKey) },
                        isTv = isTv,
                        modifier = Modifier
                            .focusRequester(focusRequester)
                            .onFocusChanged { if (it.isFocused) onTopFocus() },
                        leading = painterResource(android.R.drawable.ic_media_play),
                    )
                    NakamaSecondaryButton(
                        text = "Ver arco",
                        onClick = { onArc(continueItem.arc.slug) },
                        isTv = isTv,
                        modifier = Modifier.onFocusChanged { if (it.isFocused) onTopFocus() },
                    )
                } else {
                    NakamaPrimaryButton(
                        text = "Ver saga",
                        onClick = { saga?.slug?.let(onSaga) },
                        isTv = isTv,
                        modifier = Modifier
                            .focusRequester(focusRequester)
                            .onFocusChanged { if (it.isFocused) onTopFocus() },
                    )
                }
            }
        }
    }
}

@Composable
private fun SagaCard(
    saga: SagaDto,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.035f else 1f, label = "sagaFocusScale")
    val shape = RoundedCornerShape(if (isTv) 12.dp else 10.dp)

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .coverCard(onClick = onClick, onLongClick = onLongClick),
    ) {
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
                url = saga.coverFor(),
                title = saga.title,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))),
            )
            if (focused) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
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
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (saga.slug == "marineford") "Marineford" else saga.title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = if (isTv) 20.sp else 15.sp),
                color = if (focused) NakamaCyan else NakamaText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${saga.arcCount.arcCountLabel()} · ${saga.episodeCount.episodeCountLabel()}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 8.sp),
                color = if (focused) NakamaCyan else NakamaMuted,
                maxLines = 1,
            )
        }
    }
}
