package com.raulalvarado.nakama.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.data.ProfileDto
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorScreen(
    profile: ProfileDto?,
    isTv: Boolean,
    saving: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isNew = profile == null
    var name by remember(profile?.slug) { mutableStateOf(profile?.displayName ?: "") }
    var avatarKey by remember(profile?.slug) { mutableStateOf(profile?.avatarKey ?: "initial") }
    var localError by remember(profile?.slug) { mutableStateOf<String?>(null) }
    var confirmDelete by remember(profile?.slug) { mutableStateOf(false) }
    var editingName by remember(profile?.slug) { mutableStateOf(isNew) }
    val initialFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val horizontal = if (isTv) 64.dp else 20.dp
    val previewColor = profile?.color ?: "#E11D2E"
    val preview = ProfileDto(
        slug = profile?.slug ?: "preview",
        displayName = name.ifBlank { "?" },
        avatarKey = avatarKey,
        color = previewColor,
    )
    val shownError = localError ?: error

    RequestTvFocus(
        if (isNew) nameFocus else initialFocus,
        isTv,
        profile?.slug ?: "new-profile",
    )
    LaunchedEffect(isTv, editingName) {
        if (isTv && editingName) {
            delay(150)
            runCatching { nameFocus.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
        NakamaTopBar(
            isTv = isTv,
            onBack = onBack,
            title = if (isNew) "Nuevo perfil" else "Editar perfil",
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = horizontal, vertical = if (isTv) 10.dp else 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 22.dp else 14.dp),
            ) {
                ProfileAvatar(preview, if (isTv) 104 else 68)
                Column(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            if (it.length <= 28) {
                                name = it
                                localError = null
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties { canFocus = !isTv || editingName }
                            .focusRequester(nameFocus)
                            .onFocusChanged {
                                if (isTv && !it.isFocused) editingName = false
                            },
                        label = { Text("Nombre del perfil") },
                        placeholder = { Text("Escribe un nombre", color = NakamaMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { editingName = false },
                            onNext = { editingName = false },
                        ),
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
                    Text(
                        text = "Puedes cambiarlo cuando quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NakamaMuted,
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                    )
                    if (isTv && !editingName) {
                        Spacer(Modifier.height(8.dp))
                        NakamaSecondaryButton(
                            text = "Cambiar nombre",
                            onClick = { editingName = true },
                            isTv = true,
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (isTv) 26.dp else 20.dp))
            Text(
                text = "FOTO DE PERFIL",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 15.sp),
                color = NakamaMuted,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Elige una imagen de la galería de Nakama.",
                style = MaterialTheme.typography.bodyMedium,
                color = NakamaMuted,
            )
            Spacer(Modifier.height(if (isTv) 14.dp else 10.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = if (isTv) 8 else 4,
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 14.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 16.dp else 12.dp),
            ) {
                ProfileAvatarKeys.forEachIndexed { index, key ->
                    AvatarOption(
                        key = key,
                        name = name,
                        color = previewColor,
                        selected = key == avatarKey,
                        isTv = isTv,
                        modifier = if (!isNew && index == 0) Modifier.focusRequester(initialFocus) else Modifier,
                        onClick = {
                            avatarKey = key
                            localError = null
                        },
                    )
                }
            }

            if (shownError != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = shownError,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF9AA4),
                )
            }

            Spacer(Modifier.height(if (isTv) 30.dp else 24.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NakamaPrimaryButton(
                    text = when {
                        saving -> "Guardando…"
                        isNew -> "Crear perfil"
                        else -> "Guardar cambios"
                    },
                    onClick = {
                        if (saving) return@NakamaPrimaryButton
                        if (name.trim().isBlank()) {
                            localError = "Escribe un nombre para el perfil"
                        } else {
                            onSave(name, avatarKey)
                        }
                    },
                    isTv = isTv,
                )
            }

            if (onDelete != null) {
                Spacer(Modifier.height(if (isTv) 34.dp else 28.dp))
                Text(
                    text = "ELIMINAR PERFIL",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 15.sp),
                    color = NakamaRed2.copy(alpha = 0.85f),
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(6.dp))
                if (!confirmDelete) {
                    Text(
                        text = "Se borrarán también su progreso y su historial.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NakamaMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    NakamaSecondaryButton(
                        text = "Eliminar este perfil",
                        onClick = { confirmDelete = true },
                        isTv = isTv,
                    )
                } else {
                    Text(
                        text = "¿Eliminar a ${profile?.displayName} para siempre?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFC2C8),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NakamaPrimaryButton(
                            text = "Sí, eliminar",
                            onClick = { if (!saving) onDelete() },
                            isTv = isTv,
                        )
                        NakamaSecondaryButton(
                            text = "Cancelar",
                            onClick = { confirmDelete = false },
                            isTv = isTv,
                        )
                    }
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun AvatarOption(
    key: String,
    name: String,
    color: String,
    selected: Boolean,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val avatarSize = if (isTv) 88.dp else 62.dp
    val optionWidth = if (isTv) 104.dp else 76.dp
    val shape = RoundedCornerShape(if (isTv) 14.dp else 11.dp)
    val borderColor = when {
        focused -> NakamaCyan
        selected -> NakamaRed2
        else -> Color.White.copy(alpha = 0.12f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(optionWidth)
            .clip(shape)
            .background(if (focused) NakamaCyan.copy(alpha = 0.10f) else Color.Transparent)
            .border(if (focused || selected) 2.dp else 1.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val image = avatarRes(key)
            if (image != null) {
                Image(
                    painter = painterResource(image),
                    contentDescription = avatarLabel(key),
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .border(
                            if (selected) 3.dp else 1.dp,
                            if (selected) NakamaRed2 else Color.White.copy(alpha = 0.22f),
                            CircleShape,
                        ),
                    contentScale = ContentScale.Crop,
                )
            } else {
                InitialAvatar(
                    name = name,
                    color = parseProfileColor(color),
                    size = avatarSize,
                    modifier = Modifier.border(
                        if (selected) 3.dp else 1.dp,
                        if (selected) NakamaRed2 else Color.White.copy(alpha = 0.22f),
                        CircleShape,
                    ),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(if (isTv) 24.dp else 19.dp)
                        .clip(CircleShape)
                        .background(NakamaRed)
                        .border(2.dp, NakamaBg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = Color.White, fontSize = if (isTv) 12.sp else 9.sp)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = avatarLabel(key),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 8.sp),
            color = if (focused || selected) Color.White else NakamaMuted,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
