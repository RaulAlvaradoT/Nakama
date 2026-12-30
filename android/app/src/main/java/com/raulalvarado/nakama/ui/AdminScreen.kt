package com.raulalvarado.nakama.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.AddEpisodeRequest
import com.raulalvarado.nakama.data.AdminLoginRequest
import com.raulalvarado.nakama.data.ApiClient
import com.raulalvarado.nakama.data.ArcDto
import com.raulalvarado.nakama.data.CatalogDto
import com.raulalvarado.nakama.data.EpisodeDto
import com.raulalvarado.nakama.data.SourceDto
import com.raulalvarado.nakama.data.SourceRequest
import com.raulalvarado.nakama.data.ValidateSourceRequest
import com.raulalvarado.nakama.data.coverFor
import com.raulalvarado.nakama.data.displayLabel
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun AdminScreen(
    catalog: CatalogDto?,
    isTv: Boolean,
    onBack: () -> Unit,
    onCatalogChanged: () -> Unit,
) {
    var token by remember { mutableStateOf<String?>(null) }
    var configured by remember { mutableStateOf<Boolean?>(null) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var selectedArcSlug by remember { mutableStateOf<String?>(null) }
    var selectedEpisodeKey by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (isTv) return@LaunchedEffect
        runCatching { ApiClient.api.adminStatus() }
            .onSuccess { configured = it.configured }
            .onFailure { configured = false }
    }

    if (isTv) {
        AdminMessage(
            title = "Editor disponible en el móvil",
            text = "Abre Ajustes en el móvil para cambiar enlaces o añadir episodios. En el Fire TV solo se reproduce.",
            onBack = onBack,
        )
        return
    }

    if (catalog == null) {
        LoadingScreen("Cargando catálogo…")
        return
    }

    if (token == null) {
        AdminLogin(
            configured = configured,
            externalError = loginError,
            onBack = onBack,
            onLogin = { pin, isSetup ->
                loginError = null
                scope.launch {
                    runCatching {
                        if (isSetup) ApiClient.api.adminSetup(AdminLoginRequest(pin))
                        else ApiClient.api.adminLogin(AdminLoginRequest(pin))
                    }.onSuccess { response ->
                        if (response.token != null) token = response.token
                        else loginError = "El servidor no devolvió un token"
                    }.onFailure { error ->
                        configured = true
                        loginError = when (error) {
                            is HttpException -> when (error.code()) {
                                401 -> "PIN incorrecto"
                                409 -> "El PIN no está configurado todavía"
                                else -> "Error del servidor (${error.code()})"
                            }
                            else -> "No se pudo conectar con el servidor"
                        }
                    }
                }
            }
        )
        return
    }

    val arcs = catalog.sagas.flatMap { it.arcs }
    val selectedArc = arcs.firstOrNull { it.slug == selectedArcSlug }
    val selectedEpisode = selectedArc?.episodes?.firstOrNull { it.episodeKey == selectedEpisodeKey }

    when {
        selectedEpisode != null -> SourceEditor(
            token = token!!,
            arc = selectedArc!!,
            episode = selectedEpisode,
            onBack = { selectedEpisodeKey = null },
            onChanged = {
                onCatalogChanged()
            },
        )
        selectedArc != null -> EpisodeList(
            arc = selectedArc,
            token = token!!,
            onBack = { selectedArcSlug = null },
            onSelect = { selectedEpisodeKey = it.episodeKey },
            onAdded = { onCatalogChanged() },
        )
        else -> ArcList(
            arcs = arcs,
            token = token!!,
            onBack = onBack,
            onSelect = { selectedArcSlug = it.slug },
        )
    }
}

@Composable
private fun AdminLogin(
    configured: Boolean?,
    externalError: String?,
    onBack: () -> Unit,
    onLogin: (String, Boolean) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val error = localError ?: externalError
    val isSetup = configured == false

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
        NakamaTopBar(
            isTv = false,
            onBack = onBack,
            title = "Editor",
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("NAKAMA · ADMIN", style = MaterialTheme.typography.titleLarge, color = NakamaCyan, letterSpacing = 2.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (isSetup) "Crea un PIN para el editor" else "Introduce el PIN del editor",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = if (isSetup) "Se guarda cifrado en el servidor. Solo lo necesitas en el móvil." else "El PIN protege los enlaces y el catálogo.",
                style = MaterialTheme.typography.bodySmall,
                color = NakamaMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    pin = value.filter { it.isDigit() }.take(8)
                    localError = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("PIN de 4 a 8 dígitos") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(10.dp),
                colors = adminFieldColors(),
            )
            if (error != null) {
                Text(error ?: "", color = Color(0xFFFF9AA4), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(14.dp))
            NakamaPrimaryButton(
                text = if (isSetup) "Crear PIN" else "Entrar",
                onClick = {
                    if (pin.length < 4) localError = "El PIN debe tener al menos 4 dígitos"
                    else onLogin(pin, isSetup)
                },
                isTv = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "El backend ya tiene un PIN configurado. Si no lo recuerdas, cámbialo desde Railway.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = NakamaMuted.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun ArcList(
    arcs: List<ArcDto>,
    token: String,
    onBack: () -> Unit,
    onSelect: (ArcDto) -> Unit,
) {
    var publishing by remember { mutableStateOf(false) }
    var publishMessage by remember { mutableStateOf<String?>(null) }
    var publishError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(NakamaBg)) {
        NakamaTopBar(isTv = false, onBack = onBack, title = "Elegir arco")
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            item {
                Column(Modifier.padding(bottom = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NakamaSecondaryButton(
                            text = if (publishing) "Publicando…" else "Publicar catálogo en R2",
                            onClick = {
                                if (publishing) return@NakamaSecondaryButton
                                publishing = true
                                publishMessage = null
                                publishError = false
                                scope.launch {
                                    runCatching {
                                        ApiClient.api.publishCatalog("Bearer $token")
                                    }.onSuccess { response ->
                                        publishing = false
                                        publishError = false
                                        publishMessage = "Catálogo publicado · versión ${response.version.ifBlank { "—" }}"
                                    }.onFailure { error ->
                                        publishing = false
                                        publishError = true
                                        publishMessage = when (error) {
                                            is HttpException -> when (error.code()) {
                                                503 -> "R2 no está configurado en el servidor"
                                                502 -> "No se pudo publicar en R2"
                                                else -> "Error del servidor (${error.code()})"
                                            }
                                            else -> "No se pudo conectar con el servidor"
                                        }
                                    }
                                }
                            },
                            isTv = false,
                        )
                    }
                    if (publishMessage != null) {
                        Text(
                            text = publishMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (publishError) Color(0xFFFF8A94) else NakamaCyan,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            items(arcs, key = { it.slug }) { arc ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(NakamaSurface)
                        .clickable { onSelect(arc) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(78.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(NakamaBg2),
                    ) {
                        CoverImage(arc.coverFor(), arc.title, Modifier.fillMaxSize())
                    }
                    Column(Modifier.weight(1f)) {
                        Text(arc.title, style = MaterialTheme.typography.titleMedium)
                        Text("${arc.episodes.size} episodios · ${arc.sourceCount} fuentes", style = MaterialTheme.typography.bodySmall, color = NakamaMuted)
                    }
                    Text("›", color = NakamaMuted, fontSize = 22.sp)
                }
            }
        }
    }
}

@Composable
private fun EpisodeList(
    arc: ArcDto,
    token: String,
    onBack: () -> Unit,
    onSelect: (EpisodeDto) -> Unit,
    onAdded: () -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(NakamaBg)) {
        NakamaTopBar(isTv = false, onBack = onBack, title = arc.title)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            NakamaSecondaryButton("Añadir episodio", { showAdd = true }, isTv = false)
        }
        if (addError != null) {
            Text(
                addError ?: "",
                color = Color(0xFFFF9AA4),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            items(arc.episodes, key = { it.episodeKey }) { episode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NakamaSurface)
                        .clickable { onSelect(episode) }
                        .padding(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "%02d".format(episode.number),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (episode.available) NakamaText else NakamaMuted,
                        modifier = Modifier.width(46.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(episode.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${episode.sources.size} fuentes · ${if (episode.available) "Disponible" else "Sin fuente"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (episode.available) NakamaMuted else NakamaRed2,
                        )
                    }
                    Text("›", color = NakamaMuted, fontSize = 22.sp)
                }
            }
        }
        if (showAdd) {
            AddEpisodeDialog(
                arc = arc,
                token = token,
                onDismiss = { showAdd = false },
                onAdded = {
                    showAdd = false
                    addError = null
                    onAdded()
                },
                onError = { addError = it },
            )
        }
    }
}

@Composable
private fun AddEpisodeDialog(
    arc: ArcDto,
    token: String,
    onDismiss: () -> Unit,
    onAdded: () -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var number by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir episodio a ${arc.title}", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Número") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = adminFieldColors(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160) },
                    label = { Text("Título (opcional)") },
                    singleLine = true,
                    colors = adminFieldColors(),
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Duración en segundos (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = adminFieldColors(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && number.toIntOrNull() != null,
                onClick = {
                    val n = number.toIntOrNull() ?: return@TextButton
                    busy = true
                    scope.launch {
                        runCatching {
                            ApiClient.api.addEpisode(
                                "Bearer $token",
                                AddEpisodeRequest(
                                    arcSlug = arc.slug,
                                    number = n,
                                    title = title.ifBlank { null },
                                    durationSeconds = duration.toIntOrNull(),
                                ),
                            )
                        }.onSuccess { onAdded() }
                            .onFailure { onError("No se pudo crear el episodio: ${it.message}") }
                        busy = false
                    }
                },
            ) { Text(if (busy) "Creando…" else "Crear") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun SourceEditor(
    token: String,
    arc: ArcDto,
    episode: EpisodeDto,
    onBack: () -> Unit,
    onChanged: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val auth = "Bearer $token"
    var provider by remember { mutableStateOf("pixeldrain") }
    var fileId by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf("1080p") }
    var version by remember { mutableStateOf("sub") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(NakamaBg)) {
        NakamaTopBar(isTv = false, onBack = onBack, title = "Ep. ${episode.number} · ${episode.title}")
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Text("FUENTES ACTUALES", style = MaterialTheme.typography.titleLarge.copy(fontSize = 14.sp), color = NakamaMuted, letterSpacing = 1.sp)
            if (episode.sources.isEmpty()) {
                Text("Sin fuentes. Añade una abajo.", style = MaterialTheme.typography.bodySmall, color = NakamaRed2, modifier = Modifier.padding(vertical = 8.dp))
            }
            episode.sources.forEach { source ->
                SourceRow(source, auth, onDeleted = { onChanged() })
            }

            Spacer(Modifier.height(16.dp))
            Text("AÑADIR O REEMPLAZAR FUENTE", style = MaterialTheme.typography.titleLarge.copy(fontSize = 14.sp), color = NakamaMuted, letterSpacing = 1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                AdminChip("Pixeldrain", provider == "pixeldrain") { provider = "pixeldrain" }
                AdminChip("URL directa", provider == "url") { provider = "url" }
            }
            if (provider == "pixeldrain") {
                AdminField("ID de Pixeldrain", fileId, { fileId = it }, "Ej: jjAv2tAf")
            } else {
                AdminField("URL directa", url, { url = it }, "https://…")
            }
            Spacer(Modifier.height(8.dp))
            Text("CALIDAD", style = MaterialTheme.typography.bodySmall, color = NakamaMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 5.dp)) {
                listOf("1080p", "720p", "480p").forEach { q -> AdminChip(q, quality == q) { quality = q } }
            }
            Spacer(Modifier.height(8.dp))
            Text("VERSIÓN", style = MaterialTheme.typography.bodySmall, color = NakamaMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 5.dp)) {
                AdminChip("Sub ES", version == "sub") { version = "sub" }
                AdminChip("Dub ES", version == "dub") { version = "dub" }
            }
            if (message != null) {
                Text(
                    text = message ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (message!!.startsWith("OK")) Color(0xFF86EFAC) else Color(0xFFFF9AA4),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NakamaSecondaryButton(
                    text = "Probar",
                    onClick = {
                        scope.launch {
                            busy = true
                            val result = runCatching {
                                ApiClient.api.validateSource(
                                    auth,
                                    ValidateSourceRequest(provider, fileId.ifBlank { null }, url.ifBlank { null }),
                                )
                            }
                            busy = false
                            message = result.fold(
                                onSuccess = { if (it.ok) "OK · ${it.contentType} · ${it.contentLength ?: "?"} bytes" else "Error ${it.status}: ${it.error ?: "fuente no válida"}" },
                                onFailure = { "Error: ${it.message}" },
                            )
                        }
                    },
                    isTv = false,
                )
                NakamaPrimaryButton(
                    text = "Guardar",
                    onClick = {
                        scope.launch {
                            busy = true
                            val result = runCatching {
                                ApiClient.api.addSource(
                                    auth,
                                    episode.episodeKey,
                                    SourceRequest(
                                        provider = provider,
                                        fileId = fileId.ifBlank { null },
                                        url = url.ifBlank { null },
                                        quality = quality,
                                        version = version,
                                        versionLabel = if (version == "sub") "Sub ES" else "Dub ES",
                                    ),
                                )
                            }
                            busy = false
                            result.onSuccess {
                                message = "OK · fuente guardada"
                                fileId = ""
                                url = ""
                                onChanged()
                            }.onFailure {
                                message = "Error: ${it.message}"
                            }
                        }
                    },
                    isTv = false,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text("Los cambios se publican al instante en el móvil y el Fire TV.", style = MaterialTheme.typography.bodySmall, color = NakamaMuted)
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun SourceRow(source: SourceDto, auth: String, onDeleted: () -> Unit) {
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(NakamaSurface)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(source.displayLabel(), style = MaterialTheme.typography.titleMedium, fontSize = 12.sp)
            Text(source.url, style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp), color = NakamaMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = "Eliminar",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
            color = NakamaRed2,
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .clickable {
                    scope.launch {
                        runCatching { ApiClient.api.deleteSource(auth, source.id) }
                        onDeleted()
                    }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun AdminField(label: String, value: String, onChange: (String) -> Unit, placeholder: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        singleLine = true,
        label = { Text(label, fontSize = 11.sp) },
        placeholder = { Text(placeholder, fontSize = 11.sp, color = NakamaMuted) },
        shape = RoundedCornerShape(9.dp),
        colors = adminFieldColors(),
        textStyle = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun AdminChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
        color = if (selected) Color.White else NakamaMuted,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) NakamaRed else NakamaSurface)
            .border(1.dp, if (selected) NakamaRed else Color.White.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
private fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NakamaCyan,
    unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
    focusedContainerColor = NakamaSurface,
    unfocusedContainerColor = NakamaSurface,
    cursorColor = NakamaRed2,
    focusedTextColor = NakamaText,
    unfocusedTextColor = NakamaText,
)

@Composable
private fun AdminMessage(title: String, text: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(NakamaBg)) {
        NakamaTopBar(isTv = true, onBack = onBack, title = "Editor")
        Column(
            modifier = Modifier.fillMaxSize().padding(48.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = NakamaMuted)
        }
    }
}
