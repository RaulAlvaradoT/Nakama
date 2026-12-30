package com.raulalvarado.nakama.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.R
import com.raulalvarado.nakama.data.ProfileDto

@Composable
fun TvIconButton(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    TvIconButtonFrame(onClick = onClick, isTv = isTv, modifier = modifier) { tint, iconModifier ->
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = tint,
            modifier = iconModifier,
        )
    }
}

@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    TvIconButtonFrame(onClick = onClick, isTv = isTv, modifier = modifier) { tint, iconModifier ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = iconModifier,
        )
    }
}

@Composable
private fun TvIconButtonFrame(
    onClick: () -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable (tint: Color, modifier: Modifier) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(if (isTv) 46.dp else 40.dp)
            .clip(CircleShape)
            .background(if (focused) NakamaCyan.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) NakamaCyan else Color.Transparent,
                shape = CircleShape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(
            if (focused) NakamaCyan else NakamaText.copy(alpha = 0.9f),
            Modifier.size(if (isTv) 24.dp else 21.dp),
        )
    }
}

@Composable
fun NakamaTopBar(
    isTv: Boolean,
    profile: ProfileDto? = null,
    onBack: (() -> Unit)? = null,
    title: String? = null,
    onProfile: () -> Unit = {},
    onSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    showProfile: Boolean = false,
    showSettings: Boolean = false,
    updateAvailable: Boolean = false,
    downFocus: FocusRequester? = null,
    onActionFocus: (() -> Unit)? = null,
    tighter: Boolean = false,
) {
    val downModifier = if (downFocus != null) {
        Modifier.focusProperties { down = downFocus }
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = if (tighter) 0.dp else if (isTv) 48.dp else 16.dp,
                end = if (tighter) 8.dp else if (isTv) 48.dp else 16.dp,
                top = if (isTv) 18.dp else 8.dp,
                bottom = if (isTv) 14.dp else 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onBack != null) {
            TvIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                onClick = onBack,
                isTv = isTv,
            )
        }

        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(
                text = "NAKAMA",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (isTv) 30.sp else 26.sp),
                letterSpacing = 3.sp,
                modifier = Modifier.weight(1f),
            )
        }

        if (showProfile && profile != null) {
            Box(
                modifier = downModifier
                    .onFocusChanged { if (it.isFocused) onActionFocus?.invoke() }
                    .clip(CircleShape)
                    .clickable(onClick = onProfile),
            ) {
                ProfileAvatar(profile, if (isTv) 38 else 32)
            }
        }
        if (showSettings) {
            Box {
                TvIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Ajustes",
                    onClick = onSettings,
                    isTv = isTv,
                    modifier = downModifier.onFocusChanged { if (it.isFocused) onActionFocus?.invoke() },
                )
                if (updateAvailable) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 3.dp, end = 3.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(NakamaGold)
                    )
                }
            }
        }
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null, isTv: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isTv) 22.dp else 16.dp, bottom = if (isTv) 10.dp else 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (isTv) 28.sp else 23.sp),
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = NakamaMuted,
            )
        }
    }
}

@Composable
fun RedProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Int = 4,
) {
    val fraction = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Color.White.copy(alpha = 0.18f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(NakamaRed2),
        )
    }
}

@Composable
fun CatalogUnavailable(
    message: String?,
    onRetry: () -> Unit,
    isTv: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg)
            .padding(if (isTv) 64.dp else 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("☼", color = NakamaGold, fontSize = 38.sp)
            Text("No se pudo cargar el catálogo", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = message ?: "Revisa la conexión e inténtalo de nuevo.",
                style = MaterialTheme.typography.bodyMedium,
                color = NakamaMuted,
            )
            Spacer(Modifier.height(8.dp))
            NakamaPrimaryButton("Reintentar", onRetry, isTv)
        }
    }
}

@Composable
fun LoadingScreen(message: String = "Cargando el catálogo…") {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CircularProgressIndicator(color = NakamaRed, strokeWidth = 3.dp)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = NakamaMuted)
        }
    }
}

@Composable
fun NakamaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    leading: Painter? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Button(
        onClick = onClick,
        modifier = modifier
            .height(if (isTv) 46.dp else 40.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) NakamaCyan else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            ),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NakamaRed,
            contentColor = Color.White,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 0.dp),
    ) {
        if (leading != null) {
            Icon(leading, contentDescription = null, modifier = Modifier.size(if (isTv) 20.dp else 17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = if (isTv) 14.sp else 12.sp))
    }
}

@Composable
fun NakamaSecondaryButton(
    text: String,
    onClick: () -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .height(if (isTv) 46.dp else 40.dp)
            .onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) NakamaCyan else Color.White.copy(alpha = 0.24f),
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White.copy(alpha = 0.06f),
            contentColor = Color.White,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 0.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = if (isTv) 14.sp else 12.sp))
    }
}

@Composable
fun ErrorBanner(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF2A0C12))
            .border(1.dp, NakamaRed.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFFC2C8),
            modifier = Modifier.weight(1f),
        )
        TvIconButton(
            painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
            contentDescription = "Cerrar",
            onClick = onDismiss,
            isTv = false,
            modifier = Modifier.size(32.dp),
        )
    }
}
