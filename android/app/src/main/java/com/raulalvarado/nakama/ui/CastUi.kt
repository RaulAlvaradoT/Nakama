package com.raulalvarado.nakama.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.CastDeviceInfo
import com.raulalvarado.nakama.data.CastRoute
import com.raulalvarado.nakama.data.GoogleCastManager
import com.raulalvarado.nakama.data.GoogleCastUiState
import com.raulalvarado.nakama.data.LocalCastClient
import com.raulalvarado.nakama.data.LocalCastPlaybackState
import com.raulalvarado.nakama.data.toClockLabel
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun CastPickerDialog(
    googleCastManager: GoogleCastManager?,
    onDismiss: () -> Unit,
    onSelectLocal: (CastDeviceInfo) -> Unit,
    onSelectGoogle: (CastRoute) -> Unit,
) {
    BackHandler { onDismiss() }

    var localDevices by remember { mutableStateOf<List<CastDeviceInfo>>(emptyList()) }
    var searchingLocal by remember { mutableStateOf(true) }
    val emptyState = remember { MutableStateFlow(GoogleCastUiState()) }
    val googleState by (googleCastManager?.state ?: emptyState).collectAsState()

    LaunchedEffect(Unit) {
        googleCastManager?.startDiscovery()
        localDevices = LocalCastClient.discover(2_000)
        searchingLocal = false
    }

    DisposableEffect(Unit) {
        onDispose { googleCastManager?.stopDiscovery() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                onDismiss()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(NakamaSurface)
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                ) { }
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Text("Transmitir a", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(14.dp))

            Text(
                text = "FIRE TV / ANDROID TV CON NAKAMA",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = NakamaCyan,
                letterSpacing = 1.5.sp,
            )
            Spacer(Modifier.height(8.dp))
            when {
                searchingLocal -> Text("Buscando dispositivos en la red…", style = MaterialTheme.typography.bodyMedium, color = NakamaMuted)
                localDevices.isEmpty() -> Text(
                    "No se encontraron dispositivos Nakama en esta WiFi. Abre Nakama en el Fire TV y comprueba que estén en la misma red.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NakamaMuted,
                )
                else -> localDevices.forEach { device ->
                    CastOptionRow(
                        title = device.name,
                        subtitle = device.host,
                        onClick = { onSelectLocal(device) },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "CHROMECAST / GOOGLE TV",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = NakamaCyan,
                letterSpacing = 1.5.sp,
            )
            Spacer(Modifier.height(8.dp))
            if (googleState.error != null) {
                Text(googleState.error ?: "", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF9AA4))
            } else if (googleState.routes.isEmpty()) {
                Text("Buscando dispositivos Google Cast…", style = MaterialTheme.typography.bodyMedium, color = NakamaMuted)
            } else {
                googleState.routes.forEach { route ->
                    CastOptionRow(
                        title = route.name,
                        subtitle = "Google Cast",
                        onClick = { onSelectGoogle(route) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            NakamaSecondaryButton(
                text = "Cerrar",
                onClick = onDismiss,
                isTv = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CastOptionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NakamaMuted, maxLines = 1)
    }
}

@Composable
fun LocalCastRemoteOverlay(
    device: CastDeviceInfo,
    state: LocalCastPlaybackState?,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
) {
    val active = state?.active == true
    val position = state?.positionMs ?: 0L
    val duration = state?.durationMs ?: 0L
    val progress = if (duration > 0) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "TRANSMITIENDO A ${device.name.uppercase()}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = NakamaCyan,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = state?.title ?: "Conectando…",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (!state?.arcTitle.isNullOrBlank()) {
                Text(
                    text = state?.arcTitle ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = NakamaMuted,
                )
            }
            Spacer(Modifier.height(18.dp))
            if (active) {
                RedProgress(progress = progress, modifier = Modifier.fillMaxWidth(0.7f), height = 5)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${position.toClockLabel()} / ${duration.toClockLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NakamaSecondaryButton("-10 s", { onSeekBy(-10_000L) }, isTv = false)
                    NakamaPrimaryButton(
                        text = if (state?.isPlaying == true) "Pausa" else "Reanudar",
                        onClick = onPlayPause,
                        isTv = false,
                    )
                    NakamaSecondaryButton("+10 s", { onSeekBy(10_000L) }, isTv = false)
                    NakamaSecondaryButton("Siguiente", onNext, isTv = false)
                }
                Spacer(Modifier.height(10.dp))
                NakamaSecondaryButton("Detener transmisión", onStop, isTv = false)
            } else {
                Text("Conectando con el dispositivo…", style = MaterialTheme.typography.bodyMedium, color = NakamaMuted)
                Spacer(Modifier.height(14.dp))
                NakamaSecondaryButton("Detener", onStop, isTv = false)
            }
        }
    }
}

@Composable
fun GoogleCastRemoteOverlay(
    deviceName: String,
    connecting: Boolean,
    title: String?,
    onStop: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (connecting) "CONECTANDO CON ${deviceName.uppercase()}" else "TRANSMITIENDO A ${deviceName.uppercase()}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = NakamaCyan,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (connecting) "Iniciando Google Cast…" else (title ?: "Reproduciendo en Chromecast"),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Puedes pausar, avanzar o cambiar el volumen desde la notificación de Google Cast o desde Google Home.",
                style = MaterialTheme.typography.bodySmall,
                color = NakamaMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            NakamaSecondaryButton(
                text = if (connecting) "Cancelar" else "Detener transmisión",
                onClick = onStop,
                isTv = false,
            )
        }
    }
}
