package com.raulalvarado.nakama.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.R
import com.raulalvarado.nakama.data.ProfileDto

@Composable
fun ProfileScreen(
    profiles: List<ProfileDto>,
    lastProfileSlug: String?,
    isTv: Boolean,
    onSelect: (ProfileDto) -> Unit,
    onEditProfile: (ProfileDto) -> Unit,
    onCreateProfile: () -> Unit,
    onOwnerAccess: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    RequestTvFocus(focusRequester, isTv, profiles.firstOrNull()?.slug ?: "add-profile")
    val horizontal = if (isTv) 64.dp else 20.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        NakamaRed.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    radius = 1100f,
                )
            )
            .background(NakamaBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = horizontal),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            Spacer(Modifier.height(if (isTv) 22.dp else 30.dp))
            Image(
                painter = painterResource(R.drawable.logo_nakama),
                contentDescription = "Nakama",
                modifier = Modifier
                    .size(if (isTv) 86.dp else 68.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(if (isTv) 20.dp else 16.dp))
            Text(
                text = "¿Quién está viendo?",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = if (isTv) 50.sp else 36.sp),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (isTv) 22.dp else 16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isTv) 4 else 2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = if (isTv) 28.dp else 20.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 22.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(
                    if (isTv) 22.dp else 14.dp,
                    Alignment.CenterVertically,
                ),
            ) {
                itemsIndexed(profiles, key = { _, profile -> profile.slug }) { index, profile ->
                    val active = profile.slug == lastProfileSlug
                    var modifier: Modifier = Modifier
                    if (isTv && index == 0) modifier = modifier.focusRequester(focusRequester)
                    ProfileCard(
                        profile = profile,
                        active = active,
                        isTv = isTv,
                        onClick = { onSelect(profile) },
                        onEditProfile = { onEditProfile(profile) },
                        modifier = modifier,
                    )
                }
                item(key = "add-profile") {
                    AddProfileCard(
                        isTv = isTv,
                        onClick = onCreateProfile,
                        modifier = if (isTv && profiles.isEmpty()) {
                            Modifier.focusRequester(focusRequester)
                        } else {
                            Modifier
                        },
                    )
                }
            }
        }

        NakamaSecondaryButton(
            text = "Modo dueño",
            onClick = onOwnerAccess,
            isTv = isTv,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = if (isTv) 18.dp else 10.dp),
        )
    }
}

@Composable
private fun ProfileCard(
    profile: ProfileDto,
    active: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var editFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "profileScale")
    val avatarSize = if (isTv) 118 else 84
    val shape = RoundedCornerShape(if (isTv) 18.dp else 14.dp)
    val ringColor = when {
        focused -> NakamaCyan
        active -> NakamaRed2
        else -> Color.White.copy(alpha = 0.14f)
    }
    val background = when {
        focused -> NakamaCyan.copy(alpha = 0.10f)
        active -> NakamaRed.copy(alpha = 0.08f)
        else -> NakamaSurface.copy(alpha = 0.35f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .border(if (focused || active) 2.dp else 1.dp, ringColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = if (isTv) 16.dp else 12.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ProfileAvatar(profile, avatarSize)
            if (active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(if (isTv) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(NakamaRed)
                        .border(2.dp, NakamaBg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = Color.White, fontSize = if (isTv) 14.sp else 11.sp)
                }
            }
        }
        Spacer(Modifier.height(if (isTv) 12.dp else 8.dp))
        Text(
            text = profile.displayName,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (isTv) 28.sp else 21.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (active) "Última sesión" else if (isTv) "Seleccionar" else "Toca para entrar",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
            color = when {
                active -> NakamaRed2
                focused -> NakamaCyan
                else -> NakamaMuted
            },
            maxLines = 1,
        )
        Text(
            text = "Editar perfil",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
            color = if (editFocused) Color.White else NakamaCyan,
            modifier = Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (editFocused) NakamaCyan.copy(alpha = 0.16f) else Color.Transparent)
                .border(
                    width = if (editFocused) 1.dp else 0.dp,
                    color = if (editFocused) NakamaCyan else Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                )
                .onFocusChanged { editFocused = it.isFocused }
                .clickable(onClick = onEditProfile)
                .padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun AddProfileCard(
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "addProfileScale")
    val shape = RoundedCornerShape(if (isTv) 18.dp else 14.dp)
    val avatarSize = if (isTv) 118.dp else 84.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (focused) NakamaCyan.copy(alpha = 0.10f) else NakamaSurface.copy(alpha = 0.25f))
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) NakamaCyan else Color.White.copy(alpha = 0.16f),
                shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = if (isTv) 16.dp else 12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(NakamaBg2)
                .border(
                    if (focused) 2.dp else 1.dp,
                    if (focused) NakamaCyan else Color.White.copy(alpha = 0.22f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = if (isTv) 52.sp else 38.sp),
                color = if (focused) NakamaCyan else NakamaText.copy(alpha = 0.82f),
            )
        }
        Spacer(Modifier.height(if (isTv) 12.dp else 8.dp))
        Text(
            text = "Añadir perfil",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (isTv) 26.sp else 19.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Crea uno nuevo",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 11.sp else 9.sp),
            color = if (focused) NakamaCyan else NakamaMuted,
        )
    }
}
