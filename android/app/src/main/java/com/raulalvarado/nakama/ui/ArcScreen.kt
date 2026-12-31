package com.raulalvarado.nakama.ui

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.ArcDto
import com.raulalvarado.nakama.data.EpisodeDto
import com.raulalvarado.nakama.data.ProgressEntity
import com.raulalvarado.nakama.data.SagaDto
import com.raulalvarado.nakama.data.coverFor
import com.raulalvarado.nakama.data.episodeCountLabel
import com.raulalvarado.nakama.data.hasPlayableSource
import com.raulalvarado.nakama.data.statusLabel
import com.raulalvarado.nakama.data.toDurationLabel

private val TvIcon: ImageVector = ImageVector.Builder(
    name = "Tv",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.EvenOdd,
    ) {
        moveTo(21f, 3f)
        horizontalLineTo(3f)
        curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
        verticalLineTo(17f)
        curveTo(1f, 18.1f, 1.9f, 19f, 3f, 19f)
        horizontalLineTo(8f)
        verticalLineTo(21f)
        horizontalLineTo(16f)
        verticalLineTo(19f)
        horizontalLineTo(21f)
        curveTo(22.1f, 19f, 23f, 18.1f, 23f, 17f)
        verticalLineTo(5f)
        curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f)
        close()
        moveTo(21f, 17f)
        horizontalLineTo(3f)
        verticalLineTo(5f)
        horizontalLineTo(21f)
        verticalLineTo(17f)
        close()
    }
}.build()

@Composable
fun ArcScreen(
    saga: SagaDto,
    arc: ArcDto,
    progress: Map<String, ProgressEntity>,
    isTv: Boolean,
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
) {
    val context = LocalContext.current
    val horizontal = if (isTv) 48.dp else 16.dp
    val initialEpisode = arc.episodes
        .mapNotNull { episode -> progress[episode.episodeKey]?.let { episode to it } }
        .filter { (episode, item) -> episode.hasPlayableSource() && !item.watched && item.positionMs > 5_000 }
        .maxByOrNull { (_, item) -> item.updatedAt }
        ?.first
        ?: arc.episodes.firstOrNull { it.hasPlayableSource() }
        ?: arc.episodes.firstOrNull()
    var selectedKey by remember(arc.slug) { mutableStateOf(initialEpisode?.episodeKey) }
    val selectedEpisode = arc.episodes.firstOrNull { it.episodeKey == selectedKey } ?: initialEpisode
    val watchedCount = arc.episodes.count { progress[it.episodeKey]?.watched == true }

    fun playSelected() {
        val episode = selectedEpisode ?: return
        if (episode.hasPlayableSource()) {
            onPlay(episode.episodeKey)
        } else {
            Toast.makeText(context, "Este episodio aún no está disponible en español", Toast.LENGTH_SHORT).show()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
        val wide = isTv || maxWidth >= 840.dp
        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = horizontal,
                        end = horizontal,
                        bottom = if (isTv) 18.dp else 10.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 24.dp else 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                ) {
                    NakamaTopBar(
                        isTv = isTv,
                        onBack = onBack,
                        title = arc.title,
                        tighter = true,
                    )
                    EpisodeListPanel(
                        arc = arc,
                        progress = progress,
                        selectedKey = selectedEpisode?.episodeKey,
                        isTv = isTv,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        onSelect = { selectedKey = it },
                        onPlay = {
                            selectedKey = it.episodeKey
                            if (it.hasPlayableSource()) onPlay(it.episodeKey)
                            else Toast.makeText(context, "Este episodio aún no está disponible en español", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
                EpisodeDetailPanel(
                    saga = saga,
                    arc = arc,
                    episode = selectedEpisode,
                    progress = selectedEpisode?.let { progress[it.episodeKey] },
                    watchedCount = watchedCount,
                    isTv = isTv,
                    compact = false,
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .padding(top = if (isTv) 18.dp else 8.dp),
                    onPlay = { playSelected() },
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                NakamaTopBar(
                    isTv = isTv,
                    onBack = onBack,
                    title = arc.title,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontal,
                        end = horizontal,
                        bottom = if (isTv) 18.dp else 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isTv) 7.dp else 5.dp),
                ) {
                    item {
                        EpisodeDetailPanel(
                            saga = saga,
                            arc = arc,
                            episode = selectedEpisode,
                            progress = selectedEpisode?.let { progress[it.episodeKey] },
                            watchedCount = watchedCount,
                            isTv = isTv,
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                            onPlay = { playSelected() },
                        )
                    }
                    item {
                        EpisodeListHeader(
                            arc = arc,
                            progress = progress,
                            isTv = isTv,
                            modifier = Modifier.padding(top = if (isTv) 10.dp else 3.dp),
                        )
                    }
                    itemsIndexed(arc.episodes, key = { _, episode -> episode.episodeKey }) { _, episode ->
                        EpisodeRow(
                            episode = episode,
                            progress = progress[episode.episodeKey],
                            selected = episode.episodeKey == selectedEpisode?.episodeKey,
                            isTv = isTv,
                            onFocus = { selectedKey = episode.episodeKey },
                            onClick = {
                                selectedKey = episode.episodeKey
                                if (episode.hasPlayableSource()) {
                                    onPlay(episode.episodeKey)
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Este episodio aún no está disponible en español",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeListPanel(
    arc: ArcDto,
    progress: Map<String, ProgressEntity>,
    selectedKey: String?,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
    onPlay: (EpisodeDto) -> Unit,
) {
    Column(modifier) {
        EpisodeListHeader(arc = arc, progress = progress, isTv = isTv)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (isTv) 7.dp else 5.dp),
        ) {
            itemsIndexed(arc.episodes, key = { _, episode -> episode.episodeKey }) { _, episode ->
                EpisodeRow(
                    episode = episode,
                    progress = progress[episode.episodeKey],
                    selected = episode.episodeKey == selectedKey,
                    isTv = isTv,
                    onFocus = { onSelect(episode.episodeKey) },
                    onClick = {
                        onSelect(episode.episodeKey)
                        if (isTv) onPlay(episode)
                    },
                )
            }
        }
    }
}

@Composable
private fun EpisodeListHeader(
    arc: ArcDto,
    progress: Map<String, ProgressEntity>,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    val watched = arc.episodes.count { progress[it.episodeKey]?.watched == true }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "EPISODIOS",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = if (isTv) 18.sp else 15.sp),
            color = NakamaMuted,
            letterSpacing = 1.sp,
        )
        Text(
            text = "$watched vistos · ${arc.episodes.size} en total",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 8.sp),
            color = NakamaMuted,
        )
    }
}

@Composable
private fun EpisodeRow(
    episode: EpisodeDto,
    progress: ProgressEntity?,
    selected: Boolean,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, label = "episodeRowScale")
    val available = episode.hasPlayableSource()
    val watched = progress?.watched == true
    val current = !watched && (progress?.positionMs ?: 0) > 5_000
    val shape = RoundedCornerShape(if (isTv) 10.dp else 8.dp)
    val fraction = progress?.let {
        if (it.durationMs > 0) (it.positionMs.toFloat() / it.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    } ?: 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                when {
                    focused -> NakamaCyan.copy(alpha = 0.10f)
                    selected -> NakamaRed.copy(alpha = 0.09f)
                    else -> NakamaSurface.copy(alpha = 0.65f)
                }
            )
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = when {
                    focused -> NakamaCyan
                    selected -> NakamaRed2.copy(alpha = 0.8f)
                    else -> Color.White.copy(alpha = 0.07f)
                },
                shape = shape,
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .clickable(onClick = onClick)
            .padding(horizontal = if (isTv) 10.dp else 8.dp, vertical = if (isTv) 8.dp else 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(if (isTv) 44.dp else 36.dp)
                    .height(if (isTv) 32.dp else 27.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            watched -> Color(0xFF14532D)
                            current -> NakamaRed.copy(alpha = 0.32f)
                            else -> NakamaBg2
                        }
                    )
                    .border(
                        1.dp,
                        when {
                            watched -> Color(0xFF34D399).copy(alpha = 0.45f)
                            current -> NakamaRed2.copy(alpha = 0.55f)
                            else -> Color.White.copy(alpha = 0.07f)
                        },
                        RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "%02d".format(episode.number),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (isTv) 20.sp else 16.sp),
                    color = if (available) NakamaText else NakamaMuted.copy(alpha = 0.55f),
                )
            }

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = if (isTv) 14.sp else 11.sp),
                        color = if (available) NakamaText else NakamaMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (watched) {
                        Text("✓", color = Color(0xFF86EFAC), fontSize = if (isTv) 12.sp else 10.sp)
                    } else if (current) {
                        Text(
                            text = "AQUÍ",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 7.sp else 6.sp),
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(NakamaRed)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    } else if (!available) {
                        Text(
                            text = "PRONTO",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 7.sp else 6.sp),
                            color = NakamaGold,
                        )
                    }
                }
                Text(
                    text = buildString {
                        append(episode.durationSeconds.toDurationLabel())
                        append(" · ")
                        append(if (available) "Disponible" else "Próximamente")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 9.sp else 7.sp),
                    color = if (focused) NakamaCyan else NakamaMuted,
                    maxLines = 1,
                )
                if (current && fraction > 0f) {
                    Spacer(Modifier.height(4.dp))
                    RedProgress(progress = fraction, modifier = Modifier.fillMaxWidth(), height = 3)
                }
            }
            if (episode.animeEpisodes.isNotBlank()) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(if (isTv) 2.dp else 1.dp),
                    modifier = Modifier.widthIn(max = if (isTv) 170.dp else 110.dp),
                ) {
                    Icon(
                        imageVector = TvIcon,
                        contentDescription = "Episodios del anime incluidos",
                        tint = if (focused) NakamaCyan else NakamaCyan.copy(alpha = 0.85f),
                        modifier = Modifier.size(if (isTv) 12.dp else 10.dp),
                    )
                    Text(
                        text = episode.animeEpisodes,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 9.sp else 7.sp),
                        color = if (focused) NakamaCyan else NakamaMuted,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeDetailPanel(
    saga: SagaDto,
    arc: ArcDto,
    episode: EpisodeDto?,
    progress: ProgressEntity?,
    watchedCount: Int,
    isTv: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit,
) {
    val panelModifier = if (compact) modifier else modifier.verticalScroll(rememberScrollState())
    Column(
        modifier = panelModifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 155.dp else 235.dp)
                .clip(RoundedCornerShape(if (isTv) 18.dp else 12.dp))
                .background(NakamaSurface),
        ) {
            CoverBackdrop(
                url = arc.coverFor(large = true, saga = saga),
                title = arc.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, NakamaBg.copy(alpha = 0.55f), NakamaBg)
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(if (isTv) 20.dp else 12.dp)
                    .fillMaxWidth(0.92f),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = saga.title.uppercase(),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 7.sp),
                        color = NakamaCyan,
                        letterSpacing = 1.4.sp,
                    )
                    Text("·", color = NakamaMuted)
                    Text(
                        text = arc.statusLabel(),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 7.sp),
                        color = if (arc.status == "available") NakamaMuted else NakamaGold,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = arc.title,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = if (isTv) 42.sp else 26.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${arc.episodes.size.episodeCountLabel()} · $watchedCount vistos",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 8.sp),
                    color = NakamaMuted,
                )
            }

            if (episode != null) {
                if (episode.hasPlayableSource()) {
                    NakamaPrimaryButton(
                        text = when {
                            progress?.watched == true -> "Volver a ver"
                            (progress?.positionMs ?: 0) > 5_000 -> "Reanudar"
                            else -> "Reproducir"
                        },
                        onClick = onPlay,
                        isTv = isTv,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (isTv) 16.dp else 10.dp),
                        leading = painterResource(android.R.drawable.ic_media_play),
                    )
                } else {
                    Text(
                        text = "PRÓXIMAMENTE",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 7.sp),
                        color = NakamaGold,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (isTv) 16.dp else 10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(NakamaGold.copy(alpha = 0.14f))
                            .border(1.dp, NakamaGold.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(if (isTv) 12.dp else 8.dp))

        if (episode == null) {
            Text(
                text = "Este arco todavía no tiene episodios.",
                style = MaterialTheme.typography.bodyMedium,
                color = NakamaMuted,
            )
            return@Column
        }

        Text(
            text = "EPISODIO %02d".format(episode.number),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 8.sp),
            color = NakamaCyan,
            letterSpacing = 2.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = episode.title,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = if (isTv) 34.sp else 24.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = episode.durationSeconds.toDurationLabel(),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
                color = NakamaMuted,
            )
            Text("·", color = NakamaMuted)
            Text(
                text = when {
                    progress?.watched == true -> "Visto"
                    (progress?.positionMs ?: 0) > 5_000 -> "En curso"
                    else -> if (episode.hasPlayableSource()) "Disponible" else "Próximamente"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
                color = when {
                    progress?.watched == true -> Color(0xFF86EFAC)
                    !episode.hasPlayableSource() -> NakamaGold
                    else -> NakamaMuted
                },
            )
        }

        if (episode.animeEpisodes.isNotBlank()) {
            Spacer(Modifier.height(if (isTv) 6.dp else 4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 6.dp else 4.dp),
            ) {
                Icon(
                    imageVector = TvIcon,
                    contentDescription = "Episodios del anime incluidos",
                    tint = NakamaCyan,
                    modifier = Modifier.size(if (isTv) 14.dp else 11.dp),
                )
                Text(
                    text = episode.animeEpisodes,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
                    color = NakamaText.copy(alpha = 0.82f),
                )
            }
        }

        if (progress != null && !progress.watched && progress.positionMs > 5_000 && progress.durationMs > 0) {
            Spacer(Modifier.height(8.dp))
            val fraction = (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
            RedProgress(progress = fraction, modifier = Modifier.fillMaxWidth(0.75f), height = 4)
        }

        Spacer(Modifier.height(if (isTv) 10.dp else 7.dp))
        Text(
            text = "SINOPSIS",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 9.sp else 7.sp),
            color = NakamaMuted,
            letterSpacing = 1.5.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = episode.description.ifBlank { "Sin descripción para este episodio." },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (isTv) 13.sp else 11.sp),
            color = NakamaText.copy(alpha = 0.76f),
            maxLines = if (compact) 5 else 9,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
