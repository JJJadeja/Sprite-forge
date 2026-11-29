package com.spriteforge.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val COMPASS_LABELS = listOf("S", "SE", "E", "NE", "N", "NW", "W", "SW")

@Composable
fun DirectionalDpadPreviewPanel(
    activeFrameBitmap: ImageBitmap?,
    directionsCount: Int,
    selectedDirectionIndex: Int,
    frameBadgeText: String,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSelectDirection: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDirs = directionsCount.coerceAtLeast(1)
    val clampedDir = selectedDirectionIndex.coerceIn(0, safeDirs - 1)
    val approxOctant = ((clampedDir * 8f) / safeDirs.toFloat()).roundToInt() and 7

    fun pickFromOffset(pos: Offset, width: Float, height: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val dx = pos.x - cx
        val dy = pos.y - cy
        if (dx * dx + dy * dy < 36f) return
        // Angle 0 at South (+Y downward), increasing counter-clockwise toward East (+X)
        val rawRad = atan2(dx, dy)
        val norm = ((rawRad / (2.0 * PI)) + 1.0) % 1.0
        val mappedDir = (norm * safeDirs).roundToInt() % safeDirs
        onSelectDirection(mappedDir)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .size(132.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF090F1D))
                    .pointerInput(safeDirs) {
                        detectTapGestures { offset ->
                            pickFromOffset(offset, size.width.toFloat(), size.height.toFloat())
                        }
                    }
                    .pointerInput(safeDirs) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            pickFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (size.minDimension / 2f) - 8f
                drawCircle(
                    color = Color(0xFF1E293B),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFF0F172A),
                    radius = radius * 0.34f,
                    center = center
                )

                val pipCount = safeDirs.coerceAtLeast(4)
                for (d in 0 until pipCount) {
                    val angleRad = (d.toFloat() / pipCount.toFloat()) * (2f * PI.toFloat())
                    // 0 -> bottom (South: sin=0, cos=1)
                    val px = center.x + sin(angleRad) * (radius * 0.72f)
                    val py = center.y + cos(angleRad) * (radius * 0.72f)
                    val isSelected = if (safeDirs == 1) d == 0 else (d % safeDirs) == clampedDir
                    drawCircle(
                        color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155),
                        radius = if (isSelected) 9.dp.toPx() else 5.dp.toPx(),
                        center = Offset(px, py)
                    )
                    if (isSelected) {
                        drawLine(
                            color = Color(0x8838BDF8),
                            start = center,
                            end = Offset(px, py),
                            strokeWidth = 2.5.dp.toPx()
                        )
                    }
                }
            }
            Text(
                text = "Compass: ${COMPASS_LABELS[approxOctant]} · Dir ${clampedDir + 1}/$safeDirs",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF38BDF8)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .size(164.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF090E1A))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(14.dp))
        ) {
            if (activeFrameBitmap != null) {
                Image(
                    bitmap = activeFrameBitmap,
                    contentDescription = "Directional Walk Preview",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                )
            } else {
                Text("No frame", fontSize = 11.sp, color = Color(0xFF64748B))
            }

            Text(
                text = frameBadgeText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFFCBD5E1),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xBB020617))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )

            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC020617))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause Direction",
                    tint = Color(0xFF38BDF8)
                )
            }
        }
    }
}
