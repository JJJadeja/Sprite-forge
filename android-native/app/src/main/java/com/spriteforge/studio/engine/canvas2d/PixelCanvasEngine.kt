package com.spriteforge.studio.engine.canvas2d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/**
 * Custom Android View pixel canvas with nearest-neighbor Bitmap rendering,
 * pinch-to-zoom/pan gestures, and a bitmask-backed Command Pattern Undo/Redo stack.
 */
class PixelCanvasEngine @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface EditCommand {
        fun execute(pixels: IntArray)
        fun undo(pixels: IntArray)
    }

    /**
     * Stores modified pixels as a dense 64-bit word bitmask plus only the changed ARGB states.
     */
    class BitmaskPixelCommand(
        private val bitmask: LongArray,
        private val oldColors: IntArray,
        private val newColors: IntArray
    ) : EditCommand {

        override fun execute(pixels: IntArray) {
            var cursor = 0
            for (wordIdx in bitmask.indices) {
                var word = bitmask[wordIdx]
                val baseIndex = wordIdx shl 6
                while (word != 0L) {
                    val bit = java.lang.Long.numberOfTrailingZeros(word)
                    val pxIndex = baseIndex + bit
                    if (pxIndex < pixels.size && cursor < newColors.size) {
                        pixels[pxIndex] = newColors[cursor]
                    }
                    cursor++
                    word = word and (word - 1L)
                }
            }
        }

        override fun undo(pixels: IntArray) {
            var cursor = 0
            for (wordIdx in bitmask.indices) {
                var word = bitmask[wordIdx]
                val baseIndex = wordIdx shl 6
                while (word != 0L) {
                    val bit = java.lang.Long.numberOfTrailingZeros(word)
                    val pxIndex = baseIndex + bit
                    if (pxIndex < pixels.size && cursor < oldColors.size) {
                        pixels[pxIndex] = oldColors[cursor]
                    }
                    cursor++
                    word = word and (word - 1L)
                }
            }
        }
    }

    private var gridWidth = 32
    private var gridHeight = 32
    private var pixelBuffer = IntArray(gridWidth * gridHeight)
    private var backingBitmap = Bitmap.createBitmap(gridWidth, gridHeight, Bitmap.Config.ARGB_8888)

    private var activeColor: Int = Color.parseColor("#FF004D")
    private var eraseMode: Boolean = false
    private var showPixelGrid: Boolean = true

    // Nearest-neighbor pixel paint (no bilinear filtering)
    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }

    private val borderPaint = Paint().apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val gridLinePaint = Paint().apply {
        color = Color.argb(42, 255, 255, 255)
        strokeWidth = 1f
    }

    // Viewport transform state
    private val renderMatrix = Matrix()
    private val inverseMatrix = Matrix()
    private var zoomScale = 1f
    private var panX = 0f
    private var panY = 0f
    private var initializedViewport = false

    // Active stroke bitmask builder
    private var activeStrokeMask = LongArray((gridWidth * gridHeight + 63) ushr 6)
    private var strokeInitialSnapshot: IntArray? = null
    private var lastGridX = -1
    private var lastGridY = -1
    private var isMultiTouchGesture = false

    // Command Pattern Undo/Redo Stacks
    private val undoStack = ArrayDeque<EditCommand>()
    private val redoStack = ArrayDeque<EditCommand>()
    private val maxHistory = 64

    var onHistoryChanged: ((canUndo: Boolean, canRedo: Boolean) -> Unit)? = null

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                val nextZoom = (zoomScale * factor).coerceIn(1f, 64f)
                val appliedFactor = nextZoom / zoomScale
                zoomScale = nextZoom

                val fx = detector.focusX
                val fy = detector.focusY
                panX = fx - (fx - panX) * appliedFactor
                panY = fy - (fy - panY) * appliedFactor
                invalidate()
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (e2.pointerCount >= 2 || isMultiTouchGesture) {
                    panX -= distanceX
                    panY -= distanceY
                    invalidate()
                    return true
                }
                return false
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                resetViewport()
                return true
            }
        }
    )

    fun setCanvasDimensions(width: Int, height: Int) {
        gridWidth = width.coerceAtLeast(1)
        gridHeight = height.coerceAtLeast(1)
        pixelBuffer = IntArray(gridWidth * gridHeight)
        backingBitmap.recycle()
        backingBitmap = Bitmap.createBitmap(gridWidth, gridHeight, Bitmap.Config.ARGB_8888)
        activeStrokeMask = LongArray((pixelBuffer.size + 63) ushr 6)
        undoStack.clear()
        redoStack.clear()
        initializedViewport = false
        notifyHistory()
        invalidate()
    }

    fun setBrushColor(argb: Int) {
        activeColor = argb
        eraseMode = false
    }

    fun setEraseMode(enabled: Boolean) {
        eraseMode = enabled
    }

    fun setGridVisible(visible: Boolean) {
        showPixelGrid = visible
        invalidate()
    }

    fun exportBitmap(): Bitmap = backingBitmap.copy(Bitmap.Config.ARGB_8888, false)

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo() {
        val cmd = undoStack.removeLastOrNull() ?: return
        cmd.undo(pixelBuffer)
        redoStack.addLast(cmd)
        syncBitmap()
        notifyHistory()
        invalidate()
    }

    fun redo() {
        val cmd = redoStack.removeLastOrNull() ?: return
        cmd.execute(pixelBuffer)
        undoStack.addLast(cmd)
        syncBitmap()
        notifyHistory()
        invalidate()
    }

    fun resetViewport() {
        if (width == 0 || height == 0) return
        val fitScale = min(width * 0.85f / gridWidth, height * 0.85f / gridHeight)
        zoomScale = fitScale.coerceAtLeast(1f)
        panX = (width - gridWidth * zoomScale) / 2f
        panY = (height - gridHeight * zoomScale) / 2f
        initializedViewport = true
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!initializedViewport && w > 0 && h > 0) {
            resetViewport()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#070B14"))

        renderMatrix.reset()
        renderMatrix.postScale(zoomScale, zoomScale)
        renderMatrix.postTranslate(panX, panY)

        // Draw crisp nearest-neighbor pixel bitmap
        canvas.save()
        canvas.concat(renderMatrix)
        canvas.drawBitmap(backingBitmap, 0f, 0f, pixelPaint)
        canvas.restore()

        // Optional pixel grid when zoomed far enough in
        if (showPixelGrid && zoomScale >= 10f) {
            val left = panX
            val top = panY
            val right = panX + gridWidth * zoomScale
            val bottom = panY + gridHeight * zoomScale
            for (x in 0..gridWidth) {
                val gx = left + x * zoomScale
                canvas.drawLine(gx, top, gx, bottom, gridLinePaint)
            }
            for (y in 0..gridHeight) {
                val gy = top + y * zoomScale
                canvas.drawLine(left, gy, right, gy, gridLinePaint)
            }
        }

        canvas.drawRect(
            panX,
            panY,
            panX + gridWidth * zoomScale,
            panY + gridHeight * zoomScale,
            borderPaint
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        var handled = scaleDetector.onTouchEvent(event)
        handled = gestureDetector.onTouchEvent(event) || handled

        if (event.pointerCount >= 2) {
            if (!isMultiTouchGesture) {
                isMultiTouchGesture = true
                commitActiveStroke()
            }
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isMultiTouchGesture = false
                activeStrokeMask.fill(0L)
                strokeInitialSnapshot = pixelBuffer.copyOf()
                val pt = mapTouchToGrid(event.x, event.y)
                if (pt != null) {
                    val gx = pt.x.toInt()
                    val gy = pt.y.toInt()
                    lastGridX = gx
                    lastGridY = gy
                    drawBresenhamSegment(gx, gy, gx, gy)
                } else {
                    lastGridX = -1
                    lastGridY = -1
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isMultiTouchGesture && !scaleDetector.isInProgress) {
                    val pt = mapTouchToGrid(event.x, event.y)
                    if (pt != null) {
                        val gx = pt.x.toInt()
                        val gy = pt.y.toInt()
                        val startX = if (lastGridX >= 0) lastGridX else gx
                        val startY = if (lastGridY >= 0) lastGridY else gy
                        drawBresenhamSegment(startX, startY, gx, gy)
                        lastGridX = gx
                        lastGridY = gy
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isMultiTouchGesture) {
                    commitActiveStroke()
                } else {
                    strokeInitialSnapshot = null
                    activeStrokeMask.fill(0L)
                }
                isMultiTouchGesture = false
                lastGridX = -1
                lastGridY = -1
                return true
            }
        }

        return handled || super.onTouchEvent(event)
    }

    private fun mapTouchToGrid(viewX: Float, viewY: Float): PointF? {
        renderMatrix.reset()
        renderMatrix.postScale(zoomScale, zoomScale)
        renderMatrix.postTranslate(panX, panY)
        if (!renderMatrix.invert(inverseMatrix)) return null

        val pts = floatArrayOf(viewX, viewY)
        inverseMatrix.mapPoints(pts)
        val gx = floor(pts[0]).toInt()
        val gy = floor(pts[1]).toInt()
        return if (gx in 0 until gridWidth && gy in 0 until gridHeight) {
            PointF(gx.toFloat(), gy.toFloat())
        } else {
            null
        }
    }

    private fun drawBresenhamSegment(x0: Int, y0: Int, x1: Int, y1: Int) {
        val targetColor = if (eraseMode) 0 else activeColor
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        var modified = false

        while (true) {
            if (cx in 0 until gridWidth && cy in 0 until gridHeight) {
                val idx = cy * gridWidth + cx
                if (pixelBuffer[idx] != targetColor) {
                    pixelBuffer[idx] = targetColor
                    activeStrokeMask[idx ushr 6] = activeStrokeMask[idx ushr 6] or (1L shl (idx and 63))
                    modified = true
                }
            }
            if (cx == x1 && cy == y1) break
            val e2 = 2 * err
            if (e2 >= dy) {
                err += dy
                cx += sx
            }
            if (e2 <= dx) {
                err += dx
                cy += sy
            }
        }

        if (modified) {
            syncBitmap()
            invalidate()
        }
    }

    private fun commitActiveStroke() {
        val before = strokeInitialSnapshot ?: return
        strokeInitialSnapshot = null

        var changedCount = 0
        for (word in activeStrokeMask) {
            changedCount += java.lang.Long.bitCount(word)
        }
        if (changedCount == 0) return

        val oldColors = IntArray(changedCount)
        val newColors = IntArray(changedCount)
        var cursor = 0
        for (wordIdx in activeStrokeMask.indices) {
            var word = activeStrokeMask[wordIdx]
            val baseIndex = wordIdx shl 6
            while (word != 0L) {
                val bit = java.lang.Long.numberOfTrailingZeros(word)
                val pxIndex = baseIndex + bit
                oldColors[cursor] = before[pxIndex]
                newColors[cursor] = pixelBuffer[pxIndex]
                cursor++
                word = word and (word - 1L)
            }
        }

        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(BitmaskPixelCommand(activeStrokeMask.copyOf(), oldColors, newColors))
        redoStack.clear()
        activeStrokeMask.fill(0L)
        notifyHistory()
    }

    private fun syncBitmap() {
        backingBitmap.setPixels(pixelBuffer, 0, gridWidth, 0, 0, gridWidth, gridHeight)
    }

    private fun notifyHistory() {
        onHistoryChanged?.invoke(canUndo(), canRedo())
    }
}
