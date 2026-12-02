package com.spriteforge.studio.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
 * Dragging or tapping anywhere along the bar updates the active color immediately.
 */
@Composable
fun HueSlidingBar(
    colorArgb: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 20.dp
) {
    val hsv = remember(colorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(colorArgb, it) }
    }
    var hueState by remember(colorArgb) { mutableFloatStateOf(hsv[0]) }
    val sat = if (hsv[1] < 0.15f) 0.85f else hsv[1]
    val bright = if (hsv[2] < 0.15f) 0.92f else hsv[2]

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(barHeight / 2))
            .border(1.dp, Color(0xFF334155), RoundedCornerShape(barHeight / 2))
            .pointerInput(sat, bright) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val newHue = frac * 360f
                    hueState = newHue
                    onColorChange(AndroidColor.HSVToColor(255, floatArrayOf(newHue, sat, bright)))
                }
            }
            .pointerInput(sat, bright) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val newHue = frac * 360f
                    hueState = newHue
                    onColorChange(AndroidColor.HSVToColor(255, floatArrayOf(newHue, sat, bright)))
                }
            }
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
        val thumbX = ((hueState / 360f).coerceIn(0f, 1f)) * size.width
        val thumbRadius = (size.height * 0.44f).coerceAtLeast(6f)
        val thumbColor = Color(AndroidColor.HSVToColor(255, floatArrayOf(hueState, 1f, 1f)))
        drawCircle(
            color = Color(0xAA020617),
            radius = thumbRadius + 2f,
            center = Offset(thumbX.coerceIn(thumbRadius, size.width - thumbRadius), size.height / 2f)
        )
        drawCircle(
            color = thumbColor,
            radius = thumbRadius,
            center = Offset(thumbX.coerceIn(thumbRadius, size.width - thumbRadius), size.height / 2f)
        )
        drawCircle(
            color = Color.White,
            radius = thumbRadius,
            center = Offset(thumbX.coerceIn(thumbRadius, size.width - thumbRadius), size.height / 2f),
            style = Stroke(width = 2.2f)
        )
    }
}

/**
 * Direct-touch horizontal Tone (Shadow -> Vivid -> Highlight/Pastel) sliding bar
 * locked to the current hue, letting artists slide smoothly from dark shades to bright tints.
 */
@Composable
fun ToneSlidingBar(
    colorArgb: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 18.dp
) {
    val hsv = remember(colorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(colorArgb, it) }
    }
    val hue = hsv[0]
    val pureHueColor = remember(hue) {
        Color(AndroidColor.HSVToColor(255, floatArrayOf(hue, 0.95f, 1f)))
    }
    // Map [sat, val] onto normalized 0f..1f slider:
    // 0.0 -> black shadow (V=0.08, S=0.9)
    // 0.5 -> vivid hue (V=1.0, S=0.95)
    // 1.0 -> highlight/white (V=1.0, S=0.05)
    val initialFrac = remember(colorArgb) {
        if (hsv[2] < 0.96f) {
            ((hsv[2] - 0.08f) / 0.88f).coerceIn(0f, 1f) * 0.5f
        } else {
            0.5f + ((1f - hsv[1]) / 0.95f).coerceIn(0f, 1f) * 0.5f
        }
    }
    var fracState by remember(colorArgb) { mutableFloatStateOf(initialFrac) }

    fun applyFrac(frac: Float) {
        val f = frac.coerceIn(0f, 1f)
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
        onColorChange(AndroidColor.HSVToColor(255, floatArrayOf(hue, nextSat, nextVal)))
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(barHeight / 2))
            .border(1.dp, Color(0xFF334155), RoundedCornerShape(barHeight / 2))
            .pointerInput(hue) {
                detectTapGestures { offset ->
                    applyFrac(offset.x / size.width.toFloat().coerceAtLeast(1f))
                }
            }
            .pointerInput(hue) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    applyFrac(change.position.x / size.width.toFloat().coerceAtLeast(1f))
                }
            }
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
            .coerceIn(thumbRadius, size.width - thumbRadius)
        drawCircle(
            color = Color(0xAA020617),
            radius = thumbRadius + 2f,
            center = Offset(thumbX, size.height / 2f)
        )
        drawCircle(
            color = Color(colorArgb),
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
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
