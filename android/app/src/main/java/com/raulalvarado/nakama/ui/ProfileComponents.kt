package com.raulalvarado.nakama.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raulalvarado.nakama.R
import com.raulalvarado.nakama.data.ProfileDto

val ProfileAvatarKeys: List<String> = listOf(
    "initial",
    "luffy", "zoro", "nami", "usopp", "sanji", "chopper", "robin", "franky", "brook", "jimbe",
    "ace", "law", "shanks", "yamato", "buggy", "doflamingo", "corazon", "roger", "merry", "sunny",
)

fun avatarLabel(key: String): String = when (key) {
    "initial" -> "Inicial"
    "jimbe" -> "Jimbe"
    "doflamingo" -> "Doflamingo"
    "usopp" -> "Usopp"
    "corazon" -> "Corazón"
    else -> key.replaceFirstChar { it.uppercase() }
}

fun avatarRes(key: String): Int? = when (key) {
    "ace" -> R.drawable.avatar_ace
    "brook" -> R.drawable.avatar_brook
    "buggy" -> R.drawable.avatar_buggy
    "chopper" -> R.drawable.avatar_chopper
    "corazon" -> R.drawable.avatar_corazon
    "doflamingo" -> R.drawable.avatar_doflamingo
    "franky" -> R.drawable.avatar_franky
    "jimbe" -> R.drawable.avatar_jimbe
    "law" -> R.drawable.avatar_law
    "luffy" -> R.drawable.avatar_luffy
    "merry" -> R.drawable.avatar_merry
    "nami" -> R.drawable.avatar_nami
    "robin" -> R.drawable.avatar_robin
    "roger" -> R.drawable.avatar_roger
    "sanji" -> R.drawable.avatar_sanji
    "shanks" -> R.drawable.avatar_shanks
    "sunny" -> R.drawable.avatar_sunny
    "usopp" -> R.drawable.avatar_usopp
    "yamato" -> R.drawable.avatar_yamato
    "zoro" -> R.drawable.avatar_zoro
    else -> null
}

fun parseProfileColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(NakamaRed)

@Composable
fun InitialAvatar(
    name: String,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.42f)),
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "?",
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = (size.value * 0.46f).sp,
                lineHeight = (size.value * 0.5f).sp,
            ),
            color = Color.White,
        )
    }
}

@Composable
fun ProfileAvatar(profile: ProfileDto, size: Int = 32, modifier: Modifier = Modifier) {
    val image = avatarRes(profile.avatarKey)
    if (image != null) {
        Image(
            painter = painterResource(image),
            contentDescription = profile.displayName,
            modifier = modifier
                .size(size.dp)
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        InitialAvatar(
            name = profile.displayName,
            color = parseProfileColor(profile.color),
            size = size.dp,
            modifier = modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        )
    }
}
