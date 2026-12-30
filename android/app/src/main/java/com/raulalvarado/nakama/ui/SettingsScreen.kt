package com.raulalvarado.nakama.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.BuildConfig
import java.util.Locale

@Composable
fun SettingsScreen(
    state: UiState,
    isTv: Boolean,
    onBack: () -> Unit,
    onSwitchProfile: () -> Unit,
    onRefresh: () -> Unit,
    onAdmin: () -> Unit,
    onSearch: () -> Unit,
    onClearProgress: () -> Unit,
    onSync: () -> Unit,
    onCheckServer: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOwnerAccess: () -> Unit,
    onLockOwner: () -> Unit,
) {
    val horizontal = if (isTv) 64.dp else 20.dp
    var confirmClear by remember { mutableStateOf(false) }
    val server = state.server
    val serverColor = when {
        server.checking -> NakamaGold
        server.online == true && server.coldStart -> NakamaGold
        server.online == true -> Color(0xFF3DDC97)
        server.online == false -> Color(0xFFFF6B6B)
        else -> NakamaMuted
    }
    val serverStatus = when {
        server.checking -> "Comprobando…"
        server.online == true -> buildString {
            append("Activo")
            server.latencyMs?.let { append(" · ${latencyLabel(it)}") }
        }
        server.online == false -> "Sin respuesta"
        else -> "Sin comprobar"
    }
    val serverDetail = when {
        server.checking -> "Preguntando a Railway…"
        server.online == true && server.coldStart -> "Posible arranque en frío."
        server.online == true -> "Conexión directa con la API."
        server.online == false -> server.message ?: "No se pudo contactar con la API."
        else -> "Pulsa Comprobar para hacer una prueba."
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
        NakamaTopBar(
            isTv = isTv,
            onBack = onBack,
            title = "Ajustes",
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontal, vertical = 8.dp),
        ) {
            SettingsSection("Perfil") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NakamaSurface)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val profile = state.selectedProfile
                    if (profile != null) {
                        ProfileAvatar(profile, if (isTv) 64 else 48)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Text(
                                text = "Tu progreso se guarda en este perfil",
                                style = MaterialTheme.typography.bodySmall,
                                color = NakamaMuted,
                            )
                        }
                    }
                    NakamaSecondaryButton("Cambiar", onSwitchProfile, isTv)
                }
            }

            SettingsSection("Modo dueño") {
                Text(
                    text = if (state.ownerMode) {
                        "Modo dueño activo: se muestran las portadas personales y tus perfiles sincronizados."
                    } else {
                        "Modo amigos: sin portadas personales y con perfiles guardados solo en este dispositivo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NakamaMuted,
                )
                Spacer(Modifier.height(10.dp))
                if (state.ownerMode) {
                    NakamaSecondaryButton(
                        text = "Volver a modo amigos",
                        onClick = onLockOwner,
                        isTv = isTv,
                    )
                } else {
                    NakamaPrimaryButton(
                        text = "Activar modo dueño",
                        onClick = onOwnerAccess,
                        isTv = isTv,
                    )
                }
            }

            SettingsSection("Progreso") {
                Text(
                    text = "Sincroniza los perfiles y el progreso con el servidor. También se hace solo una vez al día.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NakamaMuted,
                )
                Spacer(Modifier.height(10.dp))
                NakamaSecondaryButton(
                    text = if (state.syncing) "Sincronizando…" else "Sincronizar ahora",
                    onClick = onSync,
                    isTv = isTv,
                )
                if (state.syncMessage != null) {
                    Text(
                        text = state.syncMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.syncMessage.startsWith("No se pudo")) {
                            Color(0xFFFF9AA4)
                        } else {
                            NakamaCyan
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Borra el punto donde te quedaste y el historial de este perfil.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NakamaMuted,
                )
                Spacer(Modifier.height(10.dp))
                when {
                    state.progressClearing -> {
                        Text(
                            text = "Borrando progreso…",
                            style = MaterialTheme.typography.bodySmall,
                            color = NakamaCyan,
                        )
                    }

                    confirmClear -> {
                        Text(
                            text = "¿Seguro? Se borrará el progreso de ${state.selectedProfile?.displayName ?: "este perfil"}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFC2C8),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NakamaPrimaryButton(
                                text = "Sí, borrar",
                                onClick = {
                                    confirmClear = false
                                    onClearProgress()
                                },
                                isTv = isTv,
                            )
                            NakamaSecondaryButton(
                                text = "Cancelar",
                                onClick = { confirmClear = false },
                                isTv = isTv,
                            )
                        }
                    }

                    else -> {
                        NakamaSecondaryButton(
                            text = "Limpiar progreso",
                            onClick = { confirmClear = true },
                            isTv = isTv,
                        )
                    }
                }
            }

            SettingsSection("Catálogo") {
                SettingsInfoRow("Versión", state.catalog?.version ?: "—")
                SettingsInfoRow("Actualizado", state.catalog?.generatedAt ?: "—")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NakamaPrimaryButton(
                        text = if (state.catalogRefreshing) "Actualizando…" else "Actualizar catálogo",
                        onClick = onRefresh,
                        isTv = isTv,
                    )
                    NakamaSecondaryButton("Buscar", onSearch, isTv)
                }
                if (state.catalogRefreshMessage != null) {
                    Text(
                        text = state.catalogRefreshMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.catalogRefreshMessage.startsWith("No se pudo")) {
                            Color(0xFFFF9AA4)
                        } else {
                            NakamaCyan
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            SettingsSection("Actualizaciones") {
                SettingsInfoRow("Versión instalada", BuildConfig.VERSION_NAME)
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NakamaSecondaryButton(
                        text = if (state.updateChecking) "Buscando…" else "Buscar actualización",
                        onClick = onCheckUpdate,
                        isTv = isTv,
                    )
                    if (state.updateInfo != null && !state.updateDownloading && !state.updateChecking) {
                        NakamaPrimaryButton(
                            text = "Instalar ${state.updateInfo.versionName}",
                            onClick = onInstallUpdate,
                            isTv = isTv,
                        )
                    }
                }
                if (state.updateDownloading) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Descargando ${(state.updateProgress * 100).toInt().coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = NakamaCyan,
                    )
                    Spacer(Modifier.height(6.dp))
                    RedProgress(
                        progress = state.updateProgress,
                        modifier = Modifier.fillMaxWidth(),
                        height = 4,
                    )
                }
                if (state.updateInfo?.notes?.isNotBlank() == true) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.updateInfo.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = NakamaMuted,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.updateMessage != null) {
                    Text(
                        text = state.updateMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.updateError) Color(0xFFFF9AA4) else NakamaCyan,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            SettingsSection("Servidor") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NakamaSurface)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(serverColor)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Railway",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NakamaText,
                        )
                        Text(
                            text = serverStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = serverColor,
                        )
                        Text(
                            text = serverDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = NakamaMuted,
                            maxLines = 2,
                        )
                    }
                    NakamaSecondaryButton(
                        text = if (server.checking) "Comprobando…" else "Comprobar",
                        onClick = onCheckServer,
                        isTv = isTv,
                    )
                }
                Text(
                    text = "Se duerme entre 5 y 10 min después de la última actividad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NakamaMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            SettingsSection("Editor") {
                Text(
                    text = "Cambia enlaces, añade episodios y prueba fuentes de Pixeldrain. Solo desde el móvil, con PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NakamaMuted,
                )
                Spacer(Modifier.height(10.dp))
                NakamaSecondaryButton("Administrar enlaces", onAdmin, isTv)
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(vertical = 10.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 15.sp),
            color = NakamaMuted,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(7.dp))
        content()
    }
}

private fun latencyLabel(ms: Long): String =
    if (ms < 1_000) "$ms ms" else String.format(Locale.getDefault(), "%.1f s", ms / 1000.0)

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = NakamaMuted)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = NakamaText.copy(alpha = 0.8f),
            maxLines = 2,
        )
    }
}
