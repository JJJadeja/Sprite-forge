package com.spriteforge.studio.ui.tilemap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun TilemapPlaySandbox(
    gridSize: Int,
    groundCells: List<TilePlacement?>,
    propCells: List<TilePlacement?>,
    collisionCells: List<Boolean>,
    showGround: Boolean,
    showProps: Boolean,
    showCollision: Boolean,
    imagePalette: Map<String, ImageBitmap>,
    heroName: String,
    heroFrames: List<ImageBitmap>,
    heroDirections: Int,
    heroFrameDelayMs: Int,
    onToggleCollisionOverlay: () -> Unit,
    onExitPlayTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Spawn on the first open tile
    val initialSpawn = remember(gridSize, collisionCells) {
        var sx = gridSize / 2f + 0.5f
        var sy = gridSize / 2f + 0.5f
        outer@ for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                if (collisionCells.getOrNull(y * gridSize + x) != true) {
                    sx = x + 0.5f
                    sy = y + 0.5f
                    break@outer
                }
            }
        }
        sx to sy
    }

    var playerX by remember(gridSize) { mutableFloatStateOf(initialSpawn.first) }
    var playerY by remember(gridSize) { mutableFloatStateOf(initialSpawn.second) }
    var inputVecX by remember { mutableFloatStateOf(0f) }
    var inputVecY by remember { mutableFloatStateOf(0f) }
    var isDashing by remember { mutableStateOf(false) }
    var facingLeft by remember { mutableStateOf(false) }
    var facingDirIdx by remember { mutableIntStateOf(0) }
    var animClockMs by remember { mutableFloatStateOf(0f) }
    var isCollidingWall by remember { mutableStateOf(false) }

    fun collidesAt(nx: Float, ny: Float): Boolean {
        val half = 0.28f
        if (nx - half < 0f || nx + half > gridSize.toFloat()) return true
        if (ny - half < 0f || ny + half > gridSize.toFloat()) return true
        val minGx = floor((nx - half).toDouble()).toInt().coerceIn(0, gridSize - 1)
        val maxGx = floor((nx + half).toDouble()).toInt().coerceIn(0, gridSize - 1)
        val minGy = floor((ny - half).toDouble()).toInt().coerceIn(0, gridSize - 1)
        val maxGy = floor((ny + half).toDouble()).toInt().coerceIn(0, gridSize - 1)
        for (gy in minGy..maxGy) {
            for (gx in minGx..maxGx) {
                if (collisionCells.getOrNull(gy * gridSize + gx) == true) return true
            }
        }
        return false
    }

    LaunchedEffect(gridSize, collisionCells, heroDirections, heroFrameDelayMs) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) {
                    lastNs = nowNs
                    return@withFrameNanos
                }
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = nowNs

                val mag = hypot(inputVecX, inputVecY)
                if (mag > 0.08f) {
                    val nx = inputVecX / mag
                    val ny = inputVecY / mag
                    val speed = if (isDashing) 5.6f else 3.2f
                    val stepX = nx * speed * dt
                    val stepY = ny * speed * dt
                    var touchedWall = false

                    val candX = playerX + stepX
                    if (!collidesAt(candX, playerY)) {
                        playerX = candX
                    } else {
                        touchedWall = true
                    }

                    val candY = playerY + stepY
                    if (!collidesAt(playerX, candY)) {
                        playerY = candY
                    } else {
                        touchedWall = true
                    }
                    isCollidingWall = touchedWall

                    if (nx < -0.15f) facingLeft = true
                    else if (nx > 0.15f) facingLeft = false

                    if (heroDirections > 1) {
                        val rawRad = atan2(nx.toDouble(), ny.toDouble())
                        val norm = ((rawRad / (2.0 * PI)) + 1.0) % 1.0
                        facingDirIdx = (norm * heroDirections).roundToInt() % heroDirections
                    } else {
                        facingDirIdx = 0
                    }
                    animClockMs += dt * 1000f * (if (isDashing) 1.55f else 1f)
                } else {
                    isCollidingWall = false
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Test · $heroName (${gridSize}×${gridSize})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF38BDF8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (showCollision) Color(0xFF0369A1) else Color(0xFF0F172A))
                        .border(
                            1.dp,
                            if (showCollision) Color(0xFF38BDF8) else Color(0xFF334155),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable(onClick = onToggleCollisionOverlay)
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Hitboxes",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onExitPlayTest)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Back to Paint",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF070C18))
                .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .padding(6.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = gridSize.coerceAtLeast(1)
                val cellW = size.width / n
                val cellH = size.height / n

                val checkLight = Color(0xFF141E33)
                val checkDark = Color(0xFF0E1628)
                for (y in 0 until n) {
                    for (x in 0 until n) {
                        drawRect(
                            color = if (((x + y) and 1) == 0) checkLight else checkDark,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
                        )
                    }
                }

                if (showGround) {
                    drawTileLayer(groundCells, n, cellW, cellH, imagePalette)
                }
                if (showProps) {
                    drawTileLayer(propCells, n, cellW, cellH, imagePalette)
                }

                if (showCollision) {
                    val solidFill = Color(0x55EF4444)
                    val solidStroke = Color(0xAAFCA5A5)
                    for (y in 0 until n) {
                        for (x in 0 until n) {
                            if (collisionCells.getOrNull(y * n + x) == true) {
                                val left = x * cellW
                                val top = y * cellH
                                drawRect(
                                    color = solidFill,
                                    topLeft = Offset(left + 1f, top + 1f),
                                    size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f))
                                )
                                drawRect(
                                    color = solidStroke,
                                    topLeft = Offset(left + 1f, top + 1f),
                                    size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f)),
                                    style = Stroke(width = 1.2f)
                                )
                            }
                        }
                    }
                }

                // Compute active hero frame
                val totalFrames = heroFrames.size.coerceAtLeast(1)
                val framesPerDir = (totalFrames / heroDirections.coerceAtLeast(1)).coerceAtLeast(1)
                val animStep = ((animClockMs / heroFrameDelayMs.coerceAtLeast(50)).toInt()) % framesPerDir
                val chosenIdx = (facingDirIdx * framesPerDir + animStep).coerceIn(0, heroFrames.lastIndex)
                val heroBmp = heroFrames.getOrNull(chosenIdx)

                val pxCenter = playerX * cellW
                val pyCenter = playerY * cellH
                val moving = hypot(inputVecX, inputVecY) > 0.08f
                val bobOffset = if (moving) kotlin.math.sin(animClockMs / 65f) * (cellH * 0.06f) else 0f

                // Ground shadow
                drawOval(
                    color = Color(0x77000000),
                    topLeft = Offset(pxCenter - cellW * 0.30f, pyCenter + cellH * 0.24f),
                    size = Size(cellW * 0.60f, cellH * 0.22f)
                )

                if (heroBmp != null) {
                    val drawSize = (minOf(cellW, cellH) * 1.15f).roundToInt().coerceAtLeast(8)
                    val dstLeft = (pxCenter - drawSize / 2f).roundToInt()
                    val dstTop = (pyCenter - drawSize * 0.62f + bobOffset).roundToInt()
                    val flipHoriz = heroDirections <= 1 && facingLeft
                    if (flipHoriz) {
                        withTransform({
                            scale(
                                scaleX = -1f,
                                scaleY = 1f,
                                pivot = Offset(pxCenter, dstTop + drawSize / 2f)
                            )
                        }) {
                            drawImage(
                                image = heroBmp,
                                dstOffset = IntOffset(dstLeft, dstTop),
                                dstSize = IntSize(drawSize, drawSize),
                                filterQuality = FilterQuality.None
                            )
                        }
                    } else {
                        drawImage(
                            image = heroBmp,
                            dstOffset = IntOffset(dstLeft, dstTop),
                            dstSize = IntSize(drawSize, drawSize),
                            filterQuality = FilterQuality.None
                        )
                    }
                }
            }

            val gx = floor(playerX.toDouble()).toInt().coerceIn(0, gridSize - 1)
            val gy = floor(playerY.toDouble()).toInt().coerceIn(0, gridSize - 1)
            Text(
                text = "Tile ($gx,$gy) · ${if (isCollidingWall) "WALL" else if (isDashing) "DASH" else "WALK"}",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (isCollidingWall) Color(0xFFFCA5A5) else Color(0xFF34D399),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC020617))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Virtual Touch Joystick + Dash Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Touch Stick
            Canvas(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF070C18))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                inputVecX = 0f
                                inputVecY = 0f
                            },
                            onDragCancel = {
                                inputVecX = 0f
                                inputVecY = 0f
                            }
                        ) { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val maxR = (min(size.width, size.height) / 2f) - 16f
                            val dx = change.position.x - cx
                            val dy = change.position.y - cy
                            val d = hypot(dx, dy).coerceAtLeast(1f)
                            val clamped = (d / maxR).coerceIn(0f, 1f)
                            inputVecX = (dx / d) * clamped
                            inputVecY = (dy / d) * clamped
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (size.minDimension / 2f) - 6f
                drawCircle(
                    color = Color(0xFF334155),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                val knobX = center.x + inputVecX * (radius * 0.62f)
                val knobY = center.y + inputVecY * (radius * 0.62f)
                drawCircle(
                    color = Color(0xFF38BDF8),
                    radius = 20.dp.toPx(),
                    center = Offset(knobX, knobY)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 110.dp, height = 54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDashing) Color(0xFFF59E0B) else Color(0xFF1E293B))
                        .border(
                            1.5.dp,
                            if (isDashing) Color(0xFFFDE68A) else Color(0xFF334155),
                            RoundedCornerShape(14.dp)
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isDashing = true
                                    tryAwaitRelease()
                                    isDashing = false
                                }
                            )
                        }
                ) {
                    Text(
                        text = if (isDashing) "DASHING" else "HOLD DASH",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (isDashing) Color(0xFF0F172A) else Color.White
                    )
                }

                Text(
                    text = "Reset Spawn",
                    fontSize = 11.sp,
                    color = Color(0xFF38BDF8),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            playerX = initialSpawn.first
                            playerY = initialSpawn.second
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
