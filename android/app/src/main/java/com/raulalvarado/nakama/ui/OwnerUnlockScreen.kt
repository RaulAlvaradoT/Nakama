package com.raulalvarado.nakama.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun OwnerUnlockScreen(
    isTv: Boolean,
    unlocking: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    BackHandler { if (!unlocking) onBack() }

    var code by remember { mutableStateOf("") }
    val firstKey = remember { FocusRequester() }
    LaunchedEffect(isTv) {
        if (isTv) {
            delay(500)
            runCatching { firstKey.requestFocus() }
        }
    }
    val keys = listOf(
        "1", "2", "3",
        "4", "5", "6",
        "7", "8", "9",
        "Borrar", "0", "Entrar",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 460.dp)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Modo dueño",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = if (isTv) 34.sp else 28.sp,
                ),
            )
            Text(
                text = "Introduce el PIN del editor para ver las portadas personales y tus perfiles sincronizados.",
                style = MaterialTheme.typography.bodyMedium,
                color = NakamaMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (code.isEmpty()) "PIN de 4 a 8 dígitos" else "•".repeat(code.length),
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 6.sp),
                color = if (code.isEmpty()) NakamaMuted else NakamaCyan,
            )
            if (error != null) {
                Text(
                    text = error,
                    color = Color(0xFFFF9AA4),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                keys.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "Borrar" -> NakamaSecondaryButton(
                                    text = "Borrar",
                                    onClick = { if (!unlocking) code = code.dropLast(1) },
                                    isTv = isTv,
                                    modifier = Modifier.weight(1f),
                                )
                                "Entrar" -> NakamaPrimaryButton(
                                    text = if (unlocking) "Entrando…" else "Entrar",
                                    onClick = { if (!unlocking && code.isNotBlank()) onSubmit(code) },
                                    isTv = isTv,
                                    modifier = Modifier.weight(1f),
                                )
                                else -> NakamaSecondaryButton(
                                    text = key,
                                    onClick = { if (!unlocking && code.length < 8) code += key },
                                    isTv = isTv,
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (key == "1") Modifier.focusRequester(firstKey) else Modifier),
                                )
                            }
                        }
                    }
                }
            }
        }
        TvIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Volver",
            onClick = { if (!unlocking) onBack() },
            isTv = isTv,
            modifier = Modifier.padding(if (isTv) 24.dp else 12.dp),
        )
    }
}
