package com.spriteforge.studio.domain.history

data class PixelDelta(
    val index: Int,
    val oldColor: Int,
    val newColor: Int
)

interface CanvasCommand {
    fun apply(pixels: IntArray)
    fun revert(pixels: IntArray)
}

class PixelStrokeCommand(
    val frameIndex: Int,
    val layerIndex: Int,
    private val deltas: List<PixelDelta>
) : CanvasCommand {
    override fun apply(pixels: IntArray) {
        for (d in deltas) {
            if (d.index in pixels.indices) {
                pixels[d.index] = d.newColor
            }
        }
    }

    override fun revert(pixels: IntArray) {
        for (d in deltas) {
            if (d.index in pixels.indices) {
                pixels[d.index] = d.oldColor
            }
        }
    }
}

class CommandHistory(private val maxEntries: Int = 60) {
    private val undoStack = ArrayDeque<PixelStrokeCommand>()
    private val redoStack = ArrayDeque<PixelStrokeCommand>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(cmd: PixelStrokeCommand) {
        if (undoStack.size >= maxEntries) {
            undoStack.removeFirst()
        }
        undoStack.addLast(cmd)
        redoStack.clear()
    }

    fun popUndo(): PixelStrokeCommand? {
        val cmd = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(cmd)
        return cmd
    }

    fun popRedo(): PixelStrokeCommand? {
        val cmd = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(cmd)
        return cmd
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
