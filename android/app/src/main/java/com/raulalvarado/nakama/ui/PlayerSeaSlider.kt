package com.raulalvarado.nakama.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.raulalvarado.nakama.R
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeaSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    isTv: Boolean,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = modifier
            .height(if (isTv) 78.dp else 66.dp)
            .focusProperties { canFocus = false },
        colors = SliderDefaults.colors(
            thumbColor = Color.Transparent,
            activeTrackColor = Color.Transparent,
            inactiveTrackColor = Color.Transparent,
        ),
        thumb = {
            Image(
                painter = painterResource(R.drawable.slider_ship),
                contentDescription = null,
                modifier = Modifier
                    .size(
                        width = if (isTv) 40.dp else 32.dp,
                        height = if (isTv) 33.dp else 27.dp,
                    )
                    .offset(y = if (isTv) (-12).dp else (-10).dp),
                contentScale = ContentScale.Fit,
            )
        },
        track = { state -> SeaTrack(state = state) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeaTrack(state: SliderState) {
    val transition = rememberInfiniteTransition(label = "sea")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_500, easing = LinearEasing),
        ),
        label = "seaPhase",
    )
    val start = state.valueRange.start
    val end = state.valueRange.endInclusive
    val fraction = if (end > start) ((state.value - start) / (end - start)).coerceIn(0f, 1f) else 0f

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp),
    ) {
        val barHeight = 12.dp.toPx()
        val top = (size.height - barHeight) / 2f
        val radius = CornerRadius(barHeight / 2f)
        drawRoundRect(
            color = Color(0xFF0A2637),
            topLeft = Offset(0f, top),
            size = Size(size.width, barHeight),
            cornerRadius = radius,
        )

        val fillWidth = size.width * fraction
        clipRect(0f, top, fillWidth, top + barHeight) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFF08324D),
                        Color(0xFF0E7490),
                        Color(0xFF67E8F9),
                    )
                ),
                topLeft = Offset(0f, top),
                size = Size(size.width, barHeight),
                cornerRadius = radius,
            )
            for (wave in 0..2) {
                val path = Path()
                val waveY = top + barHeight * (0.28f + wave * 0.22f)
                val amplitude = 1.7.dp.toPx()
                var x = 0f
                val step = 4.dp.toPx()
                while (x <= size.width) {
                    val angle = (x / size.width) * 4f * PI.toFloat() + phase + wave
                    val y = waveY + sin(angle) * amplitude
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += step
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.22f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            drawLine(
                color = Color.White.copy(alpha = 0.34f),
                start = Offset(0f, top + 1.dp.toPx()),
                end = Offset(fillWidth, top + 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}
