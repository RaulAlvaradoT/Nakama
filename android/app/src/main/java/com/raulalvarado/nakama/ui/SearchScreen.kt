package com.raulalvarado.nakama.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.ArcDto
import com.raulalvarado.nakama.data.CatalogDto
import com.raulalvarado.nakama.data.EpisodeRef
import com.raulalvarado.nakama.data.ProgressEntity
import com.raulalvarado.nakama.data.SagaDto
import com.raulalvarado.nakama.data.arcCountLabel
import com.raulalvarado.nakama.data.coverFor
import com.raulalvarado.nakama.data.episodeCountLabel
import com.raulalvarado.nakama.data.hasPlayableSource
import com.raulalvarado.nakama.data.toDurationLabel

private data class SearchResults(
    val sagas: List<SagaDto> = emptyList(),
    val arcs: List<Pair<SagaDto, ArcDto>> = emptyList(),
    val episodes: List<EpisodeRef> = emptyList(),
)

private enum class SearchFilter(val label: String) {
    All("Todo"),
    Pending("Pendientes"),
    Watched("Vistos"),
    Available("Disponibles"),
}

@Composable
fun SearchScreen(
    catalog: CatalogDto,
    progress: Map<String, ProgressEntity>,
    isTv: Boolean,
    onBack: () -> Unit,
    onSaga: (String) -> Unit,
    onArc: (String) -> Unit,
    onPlay: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.All) }
    val normalized = query.trim().lowercase()
    val results = remember(normalized, catalog.version, filter, progress) {
        if (normalized.isBlank()) {
            SearchResults()
        } else {
            val sagas = catalog.sagas.filter { it.title.lowercase().contains(normalized) }
            val arcs = catalog.sagas.flatMap { saga -> saga.arcs.map { saga to it } }
                .filter { (_, arc) -> arc.title.lowercase().contains(normalized) }
            val episodes = catalog.sagas.flatMap { saga ->
                saga.arcs.flatMap { arc ->
                    arc.episodes.filter { episode ->
                        episode.title.lowercase().contains(normalized) ||
                            arc.title.lowercase().contains(normalized) ||
                            episode.number.toString() == normalized
                    }.map { EpisodeRef(saga, arc, it) }
                }
            }
            val filteredEpisodes = when (filter) {
                SearchFilter.All -> episodes
                SearchFilter.Pending -> episodes.filter { progress[it.episode.episodeKey]?.watched != true }
                SearchFilter.Watched -> episodes.filter { progress[it.episode.episodeKey]?.watched == true }
                SearchFilter.Available -> episodes.filter { it.episode.hasPlayableSource() }
            }
            SearchResults(
                sagas = if (filter == SearchFilter.All) sagas.take(8) else emptyList(),
                arcs = if (filter == SearchFilter.All) arcs.take(12) else emptyList(),
                episodes = filteredEpisodes.take(18),
            )
        }
    }
    val horizontal = if (isTv) 48.dp else 16.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
        contentPadding = PaddingValues(bottom = 36.dp),
    ) {
        item {
            NakamaTopBar(
                isTv = isTv,
                onBack = onBack,
                title = "Buscar",
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .padding(horizontal = horizontal, vertical = 8.dp)
                    .fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Saga, arco o episodio…", color = NakamaMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NakamaMuted) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NakamaCyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                    focusedContainerColor = NakamaSurface,
                    unfocusedContainerColor = NakamaSurface,
                    cursorColor = NakamaRed2,
                    focusedTextColor = NakamaText,
                    unfocusedTextColor = NakamaText,
                ),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = horizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SearchFilter.entries.forEach { item ->
                    SearchFilterChip(item.label, filter == item) { filter = item }
                }
            }
        }

        if (normalized.isBlank()) {
            item {
                Text(
                    text = "Busca por saga, arco, episodio o número. También puedes filtrar por lo que te falta.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NakamaMuted,
                    modifier = Modifier.padding(horizontal = horizontal, vertical = 20.dp),
                )
            }
            return@LazyColumn
        }

        if (results.sagas.isEmpty() && results.arcs.isEmpty() && results.episodes.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontal, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("☼", color = NakamaGold, fontSize = 34.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Sin resultados", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Prueba con otro arco, episodio o número.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NakamaMuted,
                    )
                }
            }
            return@LazyColumn
        }

        if (results.sagas.isNotEmpty()) {
            item { SearchHeader("Sagas") }
            items(results.sagas, key = { "s-${it.slug}" }) { saga ->
                SearchRow(
                    title = saga.title,
                    subtitle = "${saga.arcCount.arcCountLabel()} · ${saga.episodeCount.episodeCountLabel()}",
                    coverUrl = saga.coverFor(),
                    isTv = isTv,
                    modifier = Modifier.padding(horizontal = horizontal),
                    onClick = { onSaga(saga.slug) },
                )
            }
        }
        if (results.arcs.isNotEmpty()) {
            item { SearchHeader("Arcos") }
            items(results.arcs, key = { "a-${it.second.slug}" }) { (saga, arc) ->
                SearchRow(
                    title = arc.title,
                    subtitle = "${saga.title} · ${arc.episodes.size.episodeCountLabel()}",
                    coverUrl = arc.coverFor(saga = saga),
                    isTv = isTv,
                    modifier = Modifier.padding(horizontal = horizontal),
                    onClick = { onArc(arc.slug) },
                )
            }
        }
        if (results.episodes.isNotEmpty()) {
            item { SearchHeader("Episodios") }
            items(results.episodes, key = { "e-${it.episode.episodeKey}" }) { ref ->
                SearchRow(
                    title = "Episodio ${ref.episode.number} · ${ref.episode.title}",
                    subtitle = buildString {
                        append(ref.arc.title)
                        append(" · ")
                        append(ref.episode.durationSeconds.toDurationLabel())
                        if (!ref.episode.hasPlayableSource()) append(" · No disponible")
                    },
                    coverUrl = ref.arc.coverFor(saga = ref.saga),
                    isTv = isTv,
                    modifier = Modifier.padding(horizontal = horizontal),
                    onClick = {
                        if (ref.episode.hasPlayableSource()) onPlay(ref.episode.episodeKey)
                        else Toast.makeText(context, "No disponible en español", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }
}

@Composable
private fun SearchFilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
        color = if (selected) Color.White else NakamaMuted,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) NakamaRed else NakamaSurface)
            .border(
                1.dp,
                if (selected) NakamaRed else Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun SearchHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
        color = NakamaMuted,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun SearchRow(
    title: String,
    subtitle: String,
    coverUrl: String?,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) NakamaCyan else Color.White.copy(alpha = 0.07f),
                shape = RoundedCornerShape(9.dp),
            )
            .background(if (focused) NakamaCyan.copy(alpha = 0.08f) else NakamaSurface.copy(alpha = 0.7f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(if (isTv) 108.dp else 78.dp)
                .height(if (isTv) 61.dp else 44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(NakamaBg2),
        ) {
            CoverImage(url = coverUrl, title = title, modifier = Modifier.fillMaxSize(), compact = true)
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = if (isTv) 15.sp else 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 8.sp),
                color = if (focused) NakamaCyan else NakamaMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
