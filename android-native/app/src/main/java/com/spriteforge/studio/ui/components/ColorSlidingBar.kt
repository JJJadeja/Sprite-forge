package com.spriteforge.studio.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Direct-touch horizontal rainbow Hue sliding bar.
 * Uses a single stable pointerInput(Unit) gesture loop so mid-drag color updates
 * never cancel the drag or snap the thumb back.
 */
@Composable
fun HueSlidingBar(
    colorArgb: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 20.dp
) {
    val currentColor by rememberUpdatedState(colorArgb)
    val currentOnChange by rememberUpdatedState(onColorChange)

    var hueState by remember {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(colorArgb, hsv)
        mutableFloatStateOf(hsv[0])
    }
    var lastEmittedArgb by remember { mutableIntStateOf(colorArgb) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(colorArgb) {
        if (!isDragging && colorArgb != lastEmittedArgb) {
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(colorArgb, hsv)
            // Keep prior hue when picking near-achromatic black/white/gray
            if (hsv[1] >= 0.08f && hsv[2] >= 0.08f) {
                hueState = hsv[0]
            }
            lastEmittedArgb = colorArgb
        }
    }

    val touchHeight = if (barHeight < 30.dp) 30.dp else barHeight

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    val startHsv = FloatArray(3)
                    AndroidColor.colorToHSV(currentColor, startHsv)
                    val dragSat = if (startHsv[1] < 0.15f) 0.85f else startHsv[1]
                    val dragVal = if (startHsv[2] < 0.15f) 0.92f else startHsv[2]

                    fun emitX(x: Float) {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (x / w).coerceIn(0f, 1f)
                        val nextHue = frac * 359.5f
                        hueState = nextHue
                        val out = AndroidColor.HSVToColor(255, floatArrayOf(nextHue, dragSat, dragVal))
                        lastEmittedArgb = out
                        currentOnChange(out)
                    }

                    emitX(down.position.x)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val active = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull { it.pressed }
                            if (active != null && active.pressed) {
                                active.consume()
                                emitX(active.position.x)
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        isDragging = false
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(barHeight / 2))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(barHeight / 2))
        ) {
            val corner = size.height / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Red,
                        Color.Yellow,
                        Color.Green,
                        Color.Cyan,
                        Color.Blue,
                        Color.Magenta,
                        Color.Red
                    )
                ),
                cornerRadius = CornerRadius(corner, corner)
            )
            val thumbRadius = (size.height * 0.44f).coerceAtLeast(6f)
            val thumbX = ((hueState / 360f).coerceIn(0f, 1f) * size.width)
                .coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            val thumbColor = Color(AndroidColor.HSVToColor(255, floatArrayOf(hueState, 1f, 1f)))
            drawCircle(
                color = Color(0xAA020617),
                radius = thumbRadius + 2f,
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = thumbColor,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 2.2f)
            )
        }
    }
}

/**
 * Direct-touch horizontal Tone (Shadow -> Vivid -> Highlight/White) sliding bar
 * locked to the current hue. Keeps dragHue locked during the entire drag so sliding
 * into dark shadows or pure white never collapses the hue back to red or cancels the gesture.
 */
@Composable
fun ToneSlidingBar(
    colorArgb: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 18.dp
) {
    val currentColor by rememberUpdatedState(colorArgb)
    val currentOnChange by rememberUpdatedState(onColorChange)

    val initialHsv = remember {
        FloatArray(3).also { AndroidColor.colorToHSV(colorArgb, it) }
    }
    var lockedHue by remember { mutableFloatStateOf(initialHsv[0]) }
    var fracState by remember {
        val f = if (initialHsv[2] < 0.96f) {
            ((initialHsv[2] - 0.08f) / 0.88f).coerceIn(0f, 1f) * 0.5f
        } else {
            0.5f + ((1f - initialHsv[1]) / 0.95f).coerceIn(0f, 1f) * 0.5f
        }
        mutableFloatStateOf(f)
    }
    var lastEmittedArgb by remember { mutableIntStateOf(colorArgb) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(colorArgb) {
        if (!isDragging && colorArgb != lastEmittedArgb) {
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(colorArgb, hsv)
            if (hsv[1] >= 0.08f && hsv[2] >= 0.08f) {
                lockedHue = hsv[0]
            }
            fracState = if (hsv[2] < 0.96f) {
                ((hsv[2] - 0.08f) / 0.88f).coerceIn(0f, 1f) * 0.5f
            } else {
                0.5f + ((1f - hsv[1]) / 0.95f).coerceIn(0f, 1f) * 0.5f
            }
            lastEmittedArgb = colorArgb
        }
    }

    val pureHueColor = remember(lockedHue) {
        Color(AndroidColor.HSVToColor(255, floatArrayOf(lockedHue, 0.95f, 1f)))
    }
    val thumbPreviewColor = remember(lockedHue, fracState) {
        val f = fracState.coerceIn(0f, 1f)
        val s: Float
        val v: Float
        if (f <= 0.5f) {
            v = 0.08f + (f / 0.5f) * 0.92f
            s = 0.95f
        } else {
            v = 1f
            s = (0.95f * (1f - (f - 0.5f) / 0.5f)).coerceIn(0.02f, 0.95f)
        }
        Color(AndroidColor.HSVToColor(255, floatArrayOf(lockedHue, s, v)))
    }

    val touchHeight = if (barHeight < 30.dp) 30.dp else barHeight

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    val startHsv = FloatArray(3)
                    AndroidColor.colorToHSV(currentColor, startHsv)
                    val dragHue = if (startHsv[1] >= 0.08f && startHsv[2] >= 0.08f) {
                        startHsv[0]
                    } else {
                        lockedHue
                    }
                    lockedHue = dragHue

                    fun emitX(x: Float) {
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val f = (x / w).coerceIn(0f, 1f)
                        fracState = f
                        val nextSat: Float
                        val nextVal: Float
                        if (f <= 0.5f) {
                            val t = f / 0.5f
                            nextVal = 0.08f + t * 0.92f
                            nextSat = 0.95f
                        } else {
                            val t = (f - 0.5f) / 0.5f
                            nextVal = 1f
                            nextSat = (0.95f * (1f - t)).coerceIn(0.02f, 0.95f)
                        }
                        val out = AndroidColor.HSVToColor(255, floatArrayOf(dragHue, nextSat, nextVal))
                        lastEmittedArgb = out
                        currentOnChange(out)
                    }

                    emitX(down.position.x)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val active = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull { it.pressed }
                            if (active != null && active.pressed) {
                                active.consume()
                                emitX(active.position.x)
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        isDragging = false
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(barHeight / 2))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(barHeight / 2))
        ) {
            val corner = size.height / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF141418), pureHueColor, Color.White)
                ),
                cornerRadius = CornerRadius(corner, corner)
            )
            val thumbRadius = (size.height * 0.44f).coerceAtLeast(5.5f)
            val thumbX = (fracState.coerceIn(0f, 1f) * size.width)
                .coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(
                color = Color(0xAA020617),
                radius = thumbRadius + 2f,
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = thumbPreviewColor,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, size.height / 2f),
                style = Stroke(width = 2f)
            )
        }
    }
}

/**
 * Combined compact Color Selection Sliding Bar showing:
 * - Smooth horizontal sliding palette swatches (LazyRow)
 * - Direct spectrum Hue & Tone sliding bar
 */
@Composable
fun StudioColorSlidingPanel(
    activeColorArgb: Int,
    palette: List<Int>,
    onSelectColor: (Int) -> Unit,
    modifier: Modifier = Modifier,
    reversePaletteLayout: Boolean = false,
    showHexLabel: Boolean = true
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(activeColorArgb))
                    .border(2.dp, Color.White, CircleShape)
            )
            if (showHexLabel) {
                Text(
                    text = String.format(Locale.US, "#%06X", activeColorArgb and 0x00FFFFFF),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE2E8F0),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1E293B))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            HueSlidingBar(
                colorArgb = activeColorArgb,
                onColorChange = onSelectColor,
                barHeight = 18.dp,
                modifier = Modifier.weight(1f)
            )
        }
        ToneSlidingBar(
            colorArgb = activeColorArgb,
            onColorChange = onSelectColor,
            barHeight = 15.dp
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            reverseLayout = reversePaletteLayout,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(palette) { colorInt ->
                val isSelected = (colorInt and 0x00FFFFFF) == (activeColorArgb and 0x00FFFFFF)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(colorInt))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else Color(0xFF334155),
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(colorInt) }
                )
            }
        }
    }
}
