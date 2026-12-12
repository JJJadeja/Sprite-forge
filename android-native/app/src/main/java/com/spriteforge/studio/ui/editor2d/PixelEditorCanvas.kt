package com.spriteforge.studio.ui.editor2d

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spriteforge.studio.data.local.CanvasBackgroundStyle
import com.spriteforge.studio.data.local.StylusButtonAction
import com.spriteforge.studio.domain.model.FrameBox
import com.spriteforge.studio.domain.model.SpritePoint
import com.spriteforge.studio.engine.canvas2d.OnionSkinGhost
import com.spriteforge.studio.engine.canvas2d.PixelSelectionRect
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PixelEditorCanvas(
    compositeBitmap: Bitmap,
    onionPrevBitmap: Bitmap?,
    onionNextBitmap: Bitmap?,
    onionBackwardGhosts: List<OnionSkinGhost> = emptyList(),
    onionForwardGhosts: List<OnionSkinGhost> = emptyList(),
    previewIndices: List<Int> = emptyList(),
    previewColorArgb: Int = 0,
    selectionRect: PixelSelectionRect? = null,
    floatingSelectionBitmap: Bitmap? = null,
    cursorHudLabel: String? = null,
    canvasWidth: Int,
    canvasHeight: Int,
    revisionTick: Int,
    resetZoomToken: Int = 0,
    showGrid: Boolean,
    gridOpacity: Float = 0.16f,
    backgroundStyle: CanvasBackgroundStyle = CanvasBackgroundStyle.CHECKER_DARK,
    hapticsEnabled: Boolean = true,
    twoFingerUndoEnabled: Boolean = true,
    showCoordsHud: Boolean = true,
    tileModeEnabled: Boolean = false,
    showCenterGuides: Boolean = false,
    showBoundsOverlay: Boolean = true,
    activeFramePivot: Pair<Int, Int>? = null,
    activeFrameBoxes: List<FrameBox> = emptyList(),
    activeFrameSockets: List<SpritePoint> = emptyList(),
    leftHandedLayout: Boolean = false,
    referenceBitmap: Bitmap? = null,
    referenceOpacity: Float = 0.35f,
    referenceVisible: Boolean = true,
    referenceScale: Float = 1.0f,
    referenceOffsetX: Float = 0f,
    referenceOffsetY: Float = 0f,
    valueCheckGrayscale: Boolean = false,
    brushSize: Int = 1,
    stylusHoverCursor: Boolean = true,
    stylusPalmRejection: Boolean = true,
    stylusOnlyDraw: Boolean = false,
    stylusButtonAction: StylusButtonAction = StylusButtonAction.ERASE,
    onToggleStylusOnlyDraw: () -> Unit = {},
    onStrokeStart: (px: Int, py: Int, isStylus: Boolean, isEraserNib: Boolean, isBarrelPressed: Boolean, pressure: Float) -> Unit,
    onStrokeMove: (px: Int, py: Int, isStylus: Boolean, isEraserNib: Boolean, isBarrelPressed: Boolean, pressure: Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onTwoFingerUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var hoverPixel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hoverIsEraser by remember { mutableStateOf(false) }
    var hoverBarrelPressed by remember { mutableStateOf(false) }
    var hasDetectedStylus by remember { mutableStateOf(false) }
    var lastStylusActivityMs by remember { mutableLongStateOf(0L) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(resetZoomToken) {
        if (resetZoomToken > 0) {
            scale = 1f
            panOffset = Offset.Zero
        }
    }

    val checkerImage = remember(canvasWidth, canvasHeight, backgroundStyle) {
        val w = canvasWidth.coerceAtLeast(1)
        val h = canvasHeight.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        val (dark, light) = when (backgroundStyle) {
            CanvasBackgroundStyle.CHECKER_DARK -> 0xFF161E2E.toInt() to 0xFF1F2A40.toInt()
            CanvasBackgroundStyle.CHECKER_SLATE -> 0xFF263244.toInt() to 0xFF334155.toInt()
            CanvasBackgroundStyle.SOLID_DARK -> 0xFF0B1120.toInt() to 0xFF0B1120.toInt()
            CanvasBackgroundStyle.SOLID_LIGHT -> 0xFFE2E8F0.toInt() to 0xFFE2E8F0.toInt()
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                pixels[y * w + x] = if ((x + y) % 2 == 0) dark else light
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        bmp.asImageBitmap()
    }

    val activeImage = remember(compositeBitmap, revisionTick) {
        compositeBitmap.asImageBitmap()
    }
    val floatingImage = remember(floatingSelectionBitmap, revisionTick) {
        floatingSelectionBitmap?.asImageBitmap()
    }
    val backwardGhostImages = remember(onionBackwardGhosts, revisionTick) {
        onionBackwardGhosts.map { it.bitmap.asImageBitmap() to it.alpha }
    }
    val forwardGhostImages = remember(onionForwardGhosts, revisionTick) {
        onionForwardGhosts.map { it.bitmap.asImageBitmap() to it.alpha }
    }
    val prevOnionImage = remember(onionPrevBitmap, revisionTick) {
        onionPrevBitmap?.asImageBitmap()
    }
    val nextOnionImage = remember(onionNextBitmap, revisionTick) {
        onionNextBitmap?.asImageBitmap()
    }
    val referenceImage = remember(referenceBitmap) {
        referenceBitmap?.asImageBitmap()
    }
    val grayscaleFilter = remember(valueCheckGrayscale) {
        if (valueCheckGrayscale) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        } else {
            null
        }
    }

    fun screenToPixel(pos: Offset): Pair<Int, Int>? {
        if (viewSize.width == 0 || viewSize.height == 0) return null
        val baseFit = min(
            viewSize.width * 0.88f / canvasWidth,
            viewSize.height * 0.88f / canvasHeight
        )
        val totalScale = baseFit * scale
        val originX = (viewSize.width - canvasWidth * totalScale) / 2f + panOffset.x
        val originY = (viewSize.height - canvasHeight * totalScale) / 2f + panOffset.y
        val px = floor((pos.x - originX) / totalScale).toInt()
        val py = floor((pos.y - originY) / totalScale).toInt()
        val inBounds = if (tileModeEnabled) {
            px in -canvasWidth until (canvasWidth * 2) && py in -canvasHeight until (canvasHeight * 2)
        } else {
            px in 0 until canvasWidth && py in 0 until canvasHeight
        }
        return if (inBounds) px to py else null
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070B14))
                .pointerInput(canvasWidth, canvasHeight, tileModeEnabled, stylusHoverCursor) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val stylusChange = event.changes.firstOrNull {
                                it.type == PointerType.Stylus || it.type == PointerType.Eraser
                            }
                            if (stylusChange != null) {
                                hasDetectedStylus = true
                                lastStylusActivityMs = System.currentTimeMillis()
                                when (event.type) {
                                    PointerEventType.Enter, PointerEventType.Move -> {
                                        hoverPixel = if (stylusHoverCursor) screenToPixel(stylusChange.position) else null
                                        hoverIsEraser = stylusChange.type == PointerType.Eraser
                                        hoverBarrelPressed = event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed
                                    }
                                    PointerEventType.Exit -> {
                                        hoverPixel = null
                                        hoverIsEraser = false
                                        hoverBarrelPressed = false
                                    }
                                    else -> Unit
                                }
                            } else if (event.type == PointerEventType.Exit) {
                                hoverPixel = null
                            }
                        }
                    }
                }
                .pointerInput(
                    canvasWidth,
                    canvasHeight,
                    tileModeEnabled,
                    stylusPalmRejection,
                    stylusOnlyDraw,
                    stylusButtonAction,
                    twoFingerUndoEnabled
                ) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val isStylus = firstDown.type == PointerType.Stylus || firstDown.type == PointerType.Eraser
                        val isEraserNib = firstDown.type == PointerType.Eraser
                        if (isStylus) {
                            hasDetectedStylus = true
                            lastStylusActivityMs = System.currentTimeMillis()
                        }

                        val nowMs = System.currentTimeMillis()
                        val palmRejected = !isStylus && stylusPalmRejection &&
                            (hoverPixel != null || (nowMs - lastStylusActivityMs) in 0L..450L)
                        val fingerPanOnly = !isStylus && stylusOnlyDraw

                        var isMultiTouch = false
                        var twoFingerStartTime = 0L
                        var maxPointers = 1
                        var totalPanDistance = 0f
                        var strokeActive = false
                        var barrelPanActive = isStylus &&
                            stylusButtonAction == StylusButtonAction.PAN &&
                            (currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed)
                        var lastPanPos = firstDown.position

                        if (!palmRejected && !fingerPanOnly && !barrelPanActive) {
                            val firstPixel = screenToPixel(firstDown.position)
                            if (firstPixel != null) {
                                strokeActive = true
                                val downBarrel = currentEvent.buttons.isSecondaryPressed || currentEvent.buttons.isTertiaryPressed
                                onStrokeStart(
                                    firstPixel.first,
                                    firstPixel.second,
                                    isStylus,
                                    isEraserNib,
                                    downBarrel,
                                    firstDown.pressure
                                )
                            }
                        }

                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount > maxPointers) maxPointers = pressedCount

                            val eventHasStylus = event.changes.any {
                                it.type == PointerType.Stylus || it.type == PointerType.Eraser
                            }
                            if (eventHasStylus) {
                                hasDetectedStylus = true
                                lastStylusActivityMs = System.currentTimeMillis()
                            }

                            if (pressedCount >= 2) {
                                if (!isMultiTouch) {
                                    isMultiTouch = true
                                    twoFingerStartTime = System.currentTimeMillis()
                                    if (strokeActive) {
                                        strokeActive = false
                                        onStrokeEnd()
                                    }
                                }
                                if (!palmRejected || pressedCount == 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid()

                                    val nextScale = (scale * zoomChange).coerceIn(0.5f, 32f)
                                    val scaleRatio = nextScale / scale
                                    val center = Offset(viewSize.width / 2f, viewSize.height / 2f)
                                    val rel = centroid - center - panOffset

                                    panOffset += panChange + rel * (1f - scaleRatio)
                                    scale = nextScale
                                    totalPanDistance += panChange.getDistance()
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } else if (!isMultiTouch && pressedCount == 1) {
                                val change = event.changes.first()
                                val chIsStylus = change.type == PointerType.Stylus || change.type == PointerType.Eraser
                                val chEraser = change.type == PointerType.Eraser
                                val barrelPressed = event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed
                                hoverBarrelPressed = chIsStylus && barrelPressed

                                if (fingerPanOnly) {
                                    val delta = change.position - lastPanPos
                                    lastPanPos = change.position
                                    panOffset += delta
                                    change.consume()
                                } else if (palmRejected) {
                                    change.consume()
                                } else if (barrelPanActive || (chIsStylus && stylusButtonAction == StylusButtonAction.PAN && barrelPressed)) {
                                    if (!barrelPanActive) {
                                        barrelPanActive = true
                                        if (strokeActive) {
                                            strokeActive = false
                                            onStrokeEnd()
                                        }
                                        lastPanPos = change.position
                                    } else {
                                        val delta = change.position - lastPanPos
                                        lastPanPos = change.position
                                        panOffset += delta
                                    }
                                    change.consume()
                                } else {
                                    val px = screenToPixel(change.position)
                                    if (px != null) {
                                        if (chIsStylus && stylusHoverCursor) {
                                            hoverPixel = px
                                            hoverIsEraser = chEraser
                                        }
                                        if (!strokeActive) {
                                            strokeActive = true
                                            onStrokeStart(px.first, px.second, chIsStylus, chEraser, barrelPressed, change.pressure)
                                        } else {
                                            onStrokeMove(px.first, px.second, chIsStylus, chEraser, barrelPressed, change.pressure)
                                        }
                                    }
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (strokeActive) onStrokeEnd()
                        hoverBarrelPressed = false

                        val tapDuration = System.currentTimeMillis() - twoFingerStartTime
                        if (twoFingerUndoEnabled && isMultiTouch && maxPointers == 2 && tapDuration < 240L && totalPanDistance < 24f) {
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onTwoFingerUndo()
                        }
                    }
                }
        ) {
            viewSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val baseFit = min(
                size.width * 0.88f / canvasWidth,
                size.height * 0.88f / canvasHeight
            )
            val totalScale = baseFit * scale
            val drawW = (canvasWidth * totalScale).roundToInt().coerceAtLeast(1)
            val drawH = (canvasHeight * totalScale).roundToInt().coerceAtLeast(1)
            val ox = ((size.width - drawW) / 2f + panOffset.x).roundToInt()
            val oy = ((size.height - drawH) / 2f + panOffset.y).roundToInt()

            drawImage(
                image = checkerImage,
                dstOffset = IntOffset(ox, oy),
                dstSize = IntSize(drawW, drawH),
                filterQuality = FilterQuality.None
            )

            if (tileModeEnabled) {
                for (tdy in -1..1) {
                    for (tdx in -1..1) {
                        if (tdx == 0 && tdy == 0) continue
                        val tileOx = ox + tdx * drawW
                        val tileOy = oy + tdy * drawH
                        drawImage(
                            image = checkerImage,
                            dstOffset = IntOffset(tileOx, tileOy),
                            dstSize = IntSize(drawW, drawH),
                            alpha = 0.45f,
                            filterQuality = FilterQuality.None
                        )
                        drawImage(
                            image = activeImage,
                            dstOffset = IntOffset(tileOx, tileOy),
                            dstSize = IntSize(drawW, drawH),
                            alpha = 0.78f,
                            filterQuality = FilterQuality.None
                        )
                    }
                }
            }

            if (referenceVisible && referenceImage != null) {
                val safeScale = referenceScale.coerceIn(0.25f, 2.5f)
                val refW = (drawW * safeScale).roundToInt().coerceAtLeast(1)
                val refH = (drawH * safeScale).roundToInt().coerceAtLeast(1)
                val refOx = ox + ((drawW - refW) / 2f + referenceOffsetX * totalScale).roundToInt()
                val refOy = oy + ((drawH - refH) / 2f + referenceOffsetY * totalScale).roundToInt()
                drawImage(
                    image = referenceImage,
                    dstOffset = IntOffset(refOx, refOy),
                    dstSize = IntSize(refW, refH),
                    alpha = referenceOpacity.coerceIn(0.05f, 0.95f),
                    filterQuality = FilterQuality.Low
                )
            }

            if (backwardGhostImages.isNotEmpty()) {
                backwardGhostImages.forEach { (img, ghostAlpha) ->
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(ox, oy),
                        dstSize = IntSize(drawW, drawH),
                        alpha = ghostAlpha,
                        filterQuality = FilterQuality.None
                    )
                }
            } else {
                prevOnionImage?.let {
                    drawImage(
                        image = it,
                        dstOffset = IntOffset(ox, oy),
                        dstSize = IntSize(drawW, drawH),
                        alpha = 0.28f,
                        filterQuality = FilterQuality.None
                    )
                }
            }

            if (forwardGhostImages.isNotEmpty()) {
                forwardGhostImages.forEach { (img, ghostAlpha) ->
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(ox, oy),
                        dstSize = IntSize(drawW, drawH),
                        alpha = ghostAlpha,
                        filterQuality = FilterQuality.None
                    )
                }
            } else {
                nextOnionImage?.let {
                    drawImage(
                        image = it,
                        dstOffset = IntOffset(ox, oy),
                        dstSize = IntSize(drawW, drawH),
                        alpha = 0.18f,
                        filterQuality = FilterQuality.None
                    )
                }
            }

            drawImage(
                image = activeImage,
                dstOffset = IntOffset(ox, oy),
                dstSize = IntSize(drawW, drawH),
                filterQuality = FilterQuality.None,
                colorFilter = grayscaleFilter
            )

            if (previewIndices.isNotEmpty()) {
                val previewFill = Color(previewColorArgb).copy(alpha = 0.78f)
                for (idx in previewIndices) {
                    val px = idx % canvasWidth
                    val py = idx / canvasWidth
                    drawRect(
                        color = previewFill,
                        topLeft = Offset(ox + px * totalScale, oy + py * totalScale),
                        size = Size(totalScale + 0.5f, totalScale + 0.5f)
                    )
                }
            }

            if (showGrid && totalScale >= 8f) {
                val gridBase = if (backgroundStyle == CanvasBackgroundStyle.SOLID_LIGHT) Color.Black else Color.White
                val gridColor = gridBase.copy(alpha = gridOpacity.coerceIn(0.04f, 0.50f))
                for (x in 0..canvasWidth) {
                    val gx = ox + x * totalScale
                    drawLine(gridColor, Offset(gx, oy.toFloat()), Offset(gx, oy + drawH.toFloat()), 1f)
                }
                for (y in 0..canvasHeight) {
                    val gy = oy + y * totalScale
                    drawLine(gridColor, Offset(ox.toFloat(), gy), Offset(ox + drawW.toFloat(), gy), 1f)
                }
            }

            if (tileModeEnabled) {
                drawRect(
                    color = Color(0xFFF59E0B).copy(alpha = 0.85f),
                    topLeft = Offset(ox.toFloat(), oy.toFloat()),
                    size = Size(drawW.toFloat(), drawH.toFloat()),
                    style = Stroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            } else {
                drawRect(
                    color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                    topLeft = Offset(ox.toFloat(), oy.toFloat()),
                    size = Size(drawW.toFloat(), drawH.toFloat()),
                    style = Stroke(width = 2f)
                )
            }

            if (showCenterGuides) {
                val guideColor = Color(0xFFF59E0B).copy(alpha = 0.65f)
                val midX = ox + (canvasWidth / 2f) * totalScale
                val midY = oy + (canvasHeight / 2f) * totalScale
                drawLine(
                    color = guideColor,
                    start = Offset(midX, oy.toFloat()),
                    end = Offset(midX, oy + drawH.toFloat()),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
                drawLine(
                    color = guideColor,
                    start = Offset(ox.toFloat(), midY),
                    end = Offset(ox + drawW.toFloat(), midY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            }

            if (showBoundsOverlay) {
                activeFrameBoxes.forEach { box ->
                    val bx = ox + box.x * totalScale
                    val by = oy + box.y * totalScale
                    val bw = box.w * totalScale
                    val bh = box.h * totalScale
                    val boxColor = Color(box.kind.colorHex.toInt())
                    drawRect(
                        color = boxColor.copy(alpha = 0.20f),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh)
                    )
                    drawRect(
                        color = boxColor,
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        style = Stroke(width = 2.5f)
                    )
                }

                activeFrameSockets.forEach { sock ->
                    val cx = ox + (sock.x + 0.5f) * totalScale
                    val cy = oy + (sock.y + 0.5f) * totalScale
                    val r = (totalScale * 0.36f).coerceIn(5f, 11f)
                    drawCircle(color = Color(0xFF38BDF8), radius = r, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = r * 0.45f, center = Offset(cx, cy))
                }

                activeFramePivot?.let { (px, py) ->
                    val cx = ox + px * totalScale
                    val cy = oy + py * totalScale
                    val arm = (totalScale * 0.7f).coerceIn(8f, 16f)
                    drawLine(Color(0xFFF43F5E), Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = 2.5f)
                    drawLine(Color(0xFFF43F5E), Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = 2.5f)
                    drawCircle(color = Color(0xFFF43F5E), radius = 4.5f, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 2.2f, center = Offset(cx, cy))
                }
            }

            selectionRect?.let { sel ->
                val sx = ox + sel.x * totalScale
                val sy = oy + sel.y * totalScale
                val sw = sel.width * totalScale
                val sh = sel.height * totalScale

                floatingImage?.let { floatImg ->
                    drawImage(
                        image = floatImg,
                        dstOffset = IntOffset(sx.roundToInt(), sy.roundToInt()),
                        dstSize = IntSize(sw.roundToInt().coerceAtLeast(1), sh.roundToInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.None
                    )
                }

                drawRect(
                    color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                    topLeft = Offset(sx, sy),
                    size = Size(sw, sh)
                )
                drawRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(sx, sy),
                    size = Size(sw, sh),
                    style = Stroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )

                val handleRadius = 8f
                val corners = listOf(
                    Offset(sx, sy),
                    Offset(sx + sw, sy),
                    Offset(sx, sy + sh),
                    Offset(sx + sw, sy + sh)
                )
                for (c in corners) {
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(c.x - handleRadius, c.y - handleRadius),
                        size = Size(handleRadius * 2f, handleRadius * 2f)
                    )
                    drawRect(
                        color = Color(0xFF0284C7),
                        topLeft = Offset(c.x - handleRadius, c.y - handleRadius),
                        size = Size(handleRadius * 2f, handleRadius * 2f),
                        style = Stroke(width = 2.5f)
                    )
                }
            }
            if (stylusHoverCursor) {
                hoverPixel?.let { (hx, hy) ->
                    val halfSpan = (brushSize.coerceIn(1, 6) - 1) / 2
                    val rx = ox + (hx - halfSpan) * totalScale
                    val ry = oy + (hy - halfSpan) * totalScale
                    val rSize = brushSize.coerceIn(1, 6) * totalScale
                    val reticleColor = when {
                        hoverIsEraser -> Color(0xFFF87171)
                        hoverBarrelPressed && stylusButtonAction == StylusButtonAction.ERASE -> Color(0xFFF87171)
                        hoverBarrelPressed && stylusButtonAction == StylusButtonAction.EYEDROPPER -> Color(0xFFFACC15)
                        hoverBarrelPressed && stylusButtonAction == StylusButtonAction.PAN -> Color(0xFF94A3B8)
                        else -> Color(0xFF38BDF8)
                    }
                    drawRect(
                        color = reticleColor.copy(alpha = 0.22f),
                        topLeft = Offset(rx, ry),
                        size = Size(rSize, rSize)
                    )
                    drawRect(
                        color = reticleColor,
                        topLeft = Offset(rx, ry),
                        size = Size(rSize, rSize),
                        style = Stroke(width = 2.4f)
                    )
                }
            }
        }

        val activeHudText = when {
            showCoordsHud && !cursorHudLabel.isNullOrBlank() -> cursorHudLabel
            showCoordsHud && stylusHoverCursor && hoverPixel != null -> {
                val hx = hoverPixel!!.first
                val hy = hoverPixel!!.second
                val modeTag = when {
                    hoverIsEraser -> "Pen Erase"
                    hoverBarrelPressed -> "Pen ${stylusButtonAction.label}"
                    else -> "Pen"
                }
                "$modeTag X:$hx Y:$hy"
            }
            else -> null
        }

        if (activeHudText != null) {
            Text(
                text = activeHudText,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = if (hoverIsEraser || (hoverBarrelPressed && stylusButtonAction == StylusButtonAction.ERASE)) {
                    Color(0xFFFCA5A5)
                } else {
                    Color(0xFF38BDF8)
                },
                modifier = Modifier
                    .align(if (leftHandedLayout) Alignment.TopEnd else Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC0F172A))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        } else if (valueCheckGrayscale) {
            Text(
                text = "VALUES (B&W)",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE2E8F0),
                modifier = Modifier
                    .align(if (leftHandedLayout) Alignment.TopEnd else Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC0F172A))
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        } else if (tileModeEnabled) {
            Text(
                text = "3×3 TILE WRAP",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF59E0B),
                modifier = Modifier
                    .align(if (leftHandedLayout) Alignment.TopEnd else Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC0F172A))
                    .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        if (stylusOnlyDraw || hasDetectedStylus) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(if (leftHandedLayout) Alignment.BottomStart else Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (stylusOnlyDraw) Color(0xCC0369A1) else Color(0xCC0F172A))
                    .border(
                        1.dp,
                        if (stylusOnlyDraw) Color(0xFF38BDF8) else Color(0xFF334155),
                        RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onToggleStylusOnlyDraw)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (stylusOnlyDraw) Icons.Default.Lock else Icons.Default.Edit,
                    contentDescription = "S Pen Only Mode",
                    tint = if (stylusOnlyDraw) Color.White else Color(0xFF38BDF8),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (stylusOnlyDraw) "Pen Lock" else "S Pen",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }

        val isTransformed = abs(scale - 1f) > 0.06f || panOffset.getDistance() > 14f
        if (isTransformed) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(if (leftHandedLayout) Alignment.TopStart else Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC0F172A))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                    .clickable {
                        scale = 1f
                        panOffset = Offset.Zero
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CenterFocusStrong,
                    contentDescription = "Reset Canvas View",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${(scale * 100f).roundToInt()}% · Fit",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }
}
