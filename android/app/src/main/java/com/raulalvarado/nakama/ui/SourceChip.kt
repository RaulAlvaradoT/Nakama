package com.raulalvarado.nakama.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SourceChip(
    text: String,
    selected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) NakamaRed.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.45f))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) NakamaCyan else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(7.dp),
            )
            .focusProperties { canFocus = false }
            .clickable(onClick = onClick)
            .padding(horizontal = if (isTv) 9.dp else 7.dp, vertical = if (isTv) 5.dp else 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 10.sp else 8.sp),
            color = Color.White,
            maxLines = 1,
        )
    }
}
