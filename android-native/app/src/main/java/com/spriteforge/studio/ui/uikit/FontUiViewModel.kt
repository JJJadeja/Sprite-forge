package com.spriteforge.studio.ui.uikit

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spriteforge.studio.data.local.StudioBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class FontUiSubMode(val label: String) {
    FONT("Pixel Font"),
    NINE_SLICE("9-Slice UI")
}

enum class NineSlicePreset(val label: String) {
    RPG_BLUE("RPG Blue"),
    PARCHMENT("Parchment"),
    CYBER_HUD("Cyber HUD"),
    STONE_BOX("Stone"),
    HEALTH_BAR("Health Bar"),
    INVENTORY_SLOT("Inv Slot"),
    DIALOG_DARK("Dialog Box")
}

val BUILTIN_FONT_CHARS: List<Char> = (
    ('A'..'Z').toList() +
        ('0'..'9').toList() +
        listOf('!', '?', '.', ',', ':', '+', '-', '/', '(', ')')
    )

data class FontUiState(
    val subMode: FontUiSubMode = FontUiSubMode.FONT,
    // Pixel Font state (each glyph is 8x8 IntArray of 0 or 1)
    val glyphs: Map<Char, IntArray> = emptyMap(),
    val selectedChar: Char = 'A',
    val fontEraseMode: Boolean = false,
    val fontOutlineEnabled: Boolean = true,
    val fontDropShadowEnabled: Boolean = false,
    val hasCopiedGlyph: Boolean = false,
    val fontColorArgb: Int = 0xFFF8FAFC.toInt(),
    val previewText: String = "ABC HP 99!",
    val canUndoGlyph: Boolean = false,
    val fontRevision: Int = 0,
    // 9-Slice UI state (24x24 ARGB IntArray)
    val panelSize: Int = 24,
    val panelPixels: IntArray = IntArray(24 * 24),
    val panelActiveColor: Int = 0xFF38BDF8.toInt(),
    val panelEraseMode: Boolean = false,
    val panelMirror4Way: Boolean = true,
    val insetMargin: Int = 6,
    val previewBoxW: Int = 96,
    val previewBoxH: Int = 44,
    val panelRevision: Int = 0,
    val message: String? = null
)

class FontUiViewModel(app: Application) : AndroidViewModel(app) {
    private val _uiState = MutableStateFlow(FontUiState())
    val uiState: StateFlow<FontUiState> = _uiState.asStateFlow()
    private val glyphUndoStacks = mutableMapOf<Char, ArrayDeque<IntArray>>()
    private var copiedGlyphBuffer: IntArray? = null

    val uiPaletteColors = listOf(
        0xFFFFFFFF.toInt(),
        0xFFE2E8F0.toInt(),
        0xFF38BDF8.toInt(),
        0xFF1D4ED8.toInt(),
        0xFF0F172A.toInt(),
        0xFFFACC15.toInt(),
        0xFFEA580C.toInt(),
        0xFF451A03.toInt(),
        0xFFFDE68A.toInt(),
        0xFF34D399.toInt(),
        0xFF475569.toInt(),
        0xFF020617.toInt()
    )

    init {
        val starterGlyphs = BUILTIN_FONT_CHARS.associateWith { ch -> buildStarterGlyph(ch) }
        val starterPanel = buildNineSlicePresetPixels(NineSlicePreset.RPG_BLUE, 24)
        _uiState.update {
            it.copy(
                glyphs = starterGlyphs,
                panelPixels = starterPanel,
                fontRevision = 1,
                panelRevision = 1
            )
        }
        syncHudBridge()
    }

    private fun syncHudBridge() {
        val st = _uiState.value
        StudioBridge.publishHudTheme(
            panelSize = st.panelSize,
            panelPixels = st.panelPixels,
            insetMargin = st.insetMargin,
            glyphs = st.glyphs,
            fontColorArgb = st.fontColorArgb
        )
    }

    fun selectSubMode(mode: FontUiSubMode) {
        _uiState.update { it.copy(subMode = mode) }
    }

    private fun pushGlyphUndo(ch: Char, pixels: IntArray) {
        val stack = glyphUndoStacks.getOrPut(ch) { ArrayDeque() }
        if (stack.lastOrNull()?.contentEquals(pixels) == true) return
        stack.addLast(pixels.copyOf())
        if (stack.size > 24) stack.removeFirst()
    }

    // --- Pixel Font Methods ---
    fun selectChar(ch: Char) {
        _uiState.update {
            it.copy(
                selectedChar = ch,
                canUndoGlyph = !glyphUndoStacks[ch].isNullOrEmpty()
            )
        }
    }

    fun setFontEraseMode(erase: Boolean) {
        _uiState.update { it.copy(fontEraseMode = erase) }
    }

    fun toggleFontOutline() {
        _uiState.update { it.copy(fontOutlineEnabled = !it.fontOutlineEnabled, fontRevision = it.fontRevision + 1) }
    }

    fun toggleFontDropShadow() {
        _uiState.update { it.copy(fontDropShadowEnabled = !it.fontDropShadowEnabled, fontRevision = it.fontRevision + 1) }
    }

    fun setFontColor(argb: Int) {
        _uiState.update { it.copy(fontColorArgb = argb, fontRevision = it.fontRevision + 1) }
        syncHudBridge()
    }

    fun updatePreviewText(text: String) {
        _uiState.update { it.copy(previewText = text.take(40)) }
    }

    fun snapshotSelectedGlyphForUndo() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        pushGlyphUndo(ch, cur)
        _uiState.update { it.copy(canUndoGlyph = !glyphUndoStacks[ch].isNullOrEmpty()) }
    }

    fun setGlyphPixel(x: Int, y: Int, on: Boolean = !_uiState.value.fontEraseMode, pushUndo: Boolean = true) {
        if (x !in 0 until 8 || y !in 0 until 8) return
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        val idx = y * 8 + x
        val nextVal = if (on) 1 else 0
        if (cur[idx] == nextVal) return
        if (pushUndo) {
            pushGlyphUndo(ch, cur)
        }
        val copy = cur.copyOf()
        copy[idx] = nextVal
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to copy),
                canUndoGlyph = !glyphUndoStacks[ch].isNullOrEmpty(),
                fontRevision = it.fontRevision + 1
            )
        }
        syncHudBridge()
    }

    fun shiftSelectedGlyph(dx: Int, dy: Int) {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        pushGlyphUndo(ch, cur)
        val shifted = IntArray(64)
        for (y in 0 until 8) {
            val ny = ((y + dy) % 8 + 8) % 8
            for (x in 0 until 8) {
                val nx = ((x + dx) % 8 + 8) % 8
                shifted[ny * 8 + nx] = cur[y * 8 + x]
            }
        }
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to shifted),
                canUndoGlyph = true,
                fontRevision = it.fontRevision + 1
            )
        }
        syncHudBridge()
    }

    fun undoSelectedGlyph() {
        val ch = _uiState.value.selectedChar
        val stack = glyphUndoStacks[ch] ?: return
        if (stack.isEmpty()) return
        val restored = stack.removeLast()
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to restored),
                canUndoGlyph = stack.isNotEmpty(),
                fontRevision = it.fontRevision + 1
            )
        }
        syncHudBridge()
    }

    fun resetSelectedGlyphToDefault() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        val starter = buildStarterGlyph(ch)
        if (!cur.contentEquals(starter)) {
            pushGlyphUndo(ch, cur)
        }
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to starter),
                canUndoGlyph = !glyphUndoStacks[ch].isNullOrEmpty(),
                fontRevision = it.fontRevision + 1,
                message = "Reset '$ch' to starter glyph"
            )
        }
        syncHudBridge()
    }

    fun copySelectedGlyph() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        copiedGlyphBuffer = cur.copyOf()
        _uiState.update { it.copy(hasCopiedGlyph = true, message = "Copied glyph '$ch'") }
    }

    fun pasteToSelectedGlyph() {
        val src = copiedGlyphBuffer ?: return
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        pushGlyphUndo(ch, cur)
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to src.copyOf()),
                canUndoGlyph = true,
                fontRevision = it.fontRevision + 1,
                message = "Pasted glyph onto '$ch'"
            )
        }
        syncHudBridge()
    }

    fun flipSelectedGlyphHorizontal() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        pushGlyphUndo(ch, cur)
        val flipped = IntArray(64)
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                flipped[y * 8 + (7 - x)] = cur[y * 8 + x]
            }
        }
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to flipped),
                canUndoGlyph = true,
                fontRevision = it.fontRevision + 1
            )
        }
        syncHudBridge()
    }

    fun applyGlyphStyleBold() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        pushGlyphUndo(ch, cur)
        val bold = cur.copyOf()
        for (y in 0 until 8) {
            for (x in 0 until 7) {
                if (cur[y * 8 + x] != 0) {
                    bold[y * 8 + (x + 1)] = 1
                }
            }
        }
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to bold),
                canUndoGlyph = true,
                fontRevision = it.fontRevision + 1,
                message = "Applied Bolden to '$ch'"
            )
        }
        syncHudBridge()
    }

    fun applyGlyphStyleItalic() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        pushGlyphUndo(ch, cur)
        val italic = IntArray(64)
        for (y in 0 until 8) {
            val shift = if (y <= 3) 1 else 0
            for (x in 0 until 8) {
                if (cur[y * 8 + x] != 0) {
                    val nx = (x + shift).coerceIn(0, 7)
                    italic[y * 8 + nx] = 1
                }
            }
        }
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to italic),
                canUndoGlyph = true,
                fontRevision = it.fontRevision + 1,
                message = "Applied Italic slant to '$ch'"
            )
        }
        syncHudBridge()
    }

    fun clearSelectedGlyph() {
        val ch = _uiState.value.selectedChar
        val cur = _uiState.value.glyphs[ch] ?: IntArray(64)
        if (cur.any { it != 0 }) {
            pushGlyphUndo(ch, cur)
        }
        _uiState.update {
            it.copy(
                glyphs = it.glyphs + (ch to IntArray(64)),
                canUndoGlyph = !glyphUndoStacks[ch].isNullOrEmpty(),
                fontRevision = it.fontRevision + 1
            )
        }
        syncHudBridge()
    }

    fun clearAllGlyphs() {
        val st = _uiState.value
        val activeCh = st.selectedChar
        BUILTIN_FONT_CHARS.forEach { ch ->
            val cur = st.glyphs[ch]
            if (cur != null && cur.any { it != 0 }) {
                pushGlyphUndo(ch, cur)
            }
        }
        val cleared = BUILTIN_FONT_CHARS.associateWith { IntArray(64) }
        _uiState.update {
            it.copy(
                glyphs = cleared,
                canUndoGlyph = !glyphUndoStacks[activeCh].isNullOrEmpty(),
                fontRevision = it.fontRevision + 1,
                message = "Cleared all ${BUILTIN_FONT_CHARS.size} font glyphs"
            )
        }
        syncHudBridge()
    }

    fun clearPanelPixels() {
        _uiState.update {
            it.copy(
                panelPixels = IntArray(it.panelSize * it.panelSize),
                panelRevision = it.panelRevision + 1,
                message = "Cleared ${it.panelSize}×${it.panelSize} 9-slice panel"
            )
        }
        syncHudBridge()
    }

    fun clearAllGlyphs() {
        val st = _uiState.value
        val activeCh = st.selectedChar
        BUILTIN_FONT_CHARS.forEach { ch ->
            val cur = st.glyphs[ch]
            if (cur != null && cur.any { it != 0 }) {
                pushGlyphUndo(ch, cur)
            }
        }
        val cleared = BUILTIN_FONT_CHARS.associateWith { IntArray(64) }
        _uiState.update {
            it.copy(
                glyphs = cleared,
                canUndoGlyph = !glyphUndoStacks[activeCh].isNullOrEmpty(),
                fontRevision = it.fontRevision + 1,
                message = "Cleared all ${BUILTIN_FONT_CHARS.size} font glyphs"
            )
        }
        syncHudBridge()
    }

    fun clearPanelPixels() {
        _uiState.update {
            it.copy(
                panelPixels = IntArray(it.panelSize * it.panelSize),
                panelRevision = it.panelRevision + 1,
                message = "Cleared ${it.panelSize}×${it.panelSize} 9-slice panel"
            )
        }
        syncHudBridge()
    }

    fun renderSelectedGlyphBitmap(): Bitmap {
        val st = _uiState.value
        val glyph = st.glyphs[st.selectedChar] ?: IntArray(64)
        val size = 10
        val buf = IntArray(size * size)
        val fg = st.fontColorArgb
        if (st.fontDropShadowEnabled) {
            val shadowCol = 0xAA020617.toInt()
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    if (glyph[y * 8 + x] != 0) {
                        val sx = (x + 2).coerceAtMost(size - 1)
                        val sy = (y + 2).coerceAtMost(size - 1)
                        buf[sy * size + sx] = shadowCol
                    }
                }
            }
        }
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                if (glyph[y * 8 + x] != 0) {
                    buf[(y + 1) * size + (x + 1)] = fg
                }
            }
        }
        if (st.fontOutlineEnabled) {
            val out = buf.copyOf()
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (buf[y * size + x] != 0) continue
                    val touches = (x > 0 && buf[y * size + x - 1] != 0) ||
                        (x < size - 1 && buf[y * size + x + 1] != 0) ||
                        (y > 0 && buf[(y - 1) * size + x] != 0) ||
                        (y < size - 1 && buf[(y + 1) * size + x] != 0)
                    if (touches) out[y * size + x] = 0xFF020617.toInt()
                }
            }
            return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888)
        }
        return Bitmap.createBitmap(buf, size, size, Bitmap.Config.ARGB_8888)
    }

    fun renderPreviewTextBitmap(): Bitmap {
        val st = _uiState.value
        val text = st.previewText.uppercase().ifBlank { "HELLO!" }
        val glyphAdv = 8
        val cellW = 8
        val cellH = 8
        val pad = 2
        val w = (text.length * glyphAdv + pad * 2).coerceAtLeast(16)
        val h = cellH + pad * 2
        val buf = IntArray(w * h)
        val fg = st.fontColorArgb
        val outlineCol = 0xFF020617.toInt()

        if (st.fontDropShadowEnabled) {
            val shadowCol = 0xAA020617.toInt()
            text.forEachIndexed { charIdx, rawCh ->
                val glyph = st.glyphs[rawCh] ?: return@forEachIndexed
                val baseX = pad + charIdx * glyphAdv
                val baseY = pad
                for (y in 0 until cellH) {
                    for (x in 0 until cellW) {
                        if (glyph[y * 8 + x] != 0) {
                            val sx = (baseX + x + 1).coerceAtMost(w - 1)
                            val sy = (baseY + y + 1).coerceAtMost(h - 1)
                            buf[sy * w + sx] = shadowCol
                        }
                    }
                }
            }
        }

        text.forEachIndexed { charIdx, rawCh ->
            val glyph = st.glyphs[rawCh] ?: return@forEachIndexed
            val baseX = pad + charIdx * glyphAdv
            val baseY = pad
            for (y in 0 until cellH) {
                for (x in 0 until cellW) {
                    if (glyph[y * 8 + x] != 0) {
                        buf[(baseY + y) * w + (baseX + x)] = fg
                    }
                }
            }
        }

        if (st.fontOutlineEnabled) {
            val outlined = buf.copyOf()
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (buf[y * w + x] != 0) continue
                    val touches = (x > 0 && buf[y * w + x - 1] != 0) ||
                        (x < w - 1 && buf[y * w + x + 1] != 0) ||
                        (y > 0 && buf[(y - 1) * w + x] != 0) ||
                        (y < h - 1 && buf[(y + 1) * w + x] != 0)
                    if (touches) outlined[y * w + x] = outlineCol
                }
            }
            return Bitmap.createBitmap(outlined, w, h, Bitmap.Config.ARGB_8888)
        }
        return Bitmap.createBitmap(buf, w, h, Bitmap.Config.ARGB_8888)
    }

    fun exportFontBundleZip(destUri: Uri) {
        val st = _uiState.value
        viewModelScope.launch {
            runCatching {
                val cols = 12
                val rows = (BUILTIN_FONT_CHARS.size + cols - 1) / cols
                val cellSize = 10 // 8x8 glyph + 1px outline margin around
                val atlasW = cols * cellSize
                val atlasH = rows * cellSize
                val atlasPixels = IntArray(atlasW * atlasH)

                val fntSb = StringBuilder()
                fntSb.append("info face=\"ShilpyPixPixel\" size=8 bold=0 italic=0 charset=\"\" unicode=1 stretchH=100 smooth=0 aa=0 padding=1,1,1,1 spacing=0,0\n")
                fntSb.append("common lineHeight=$cellSize base=8 scaleW=$atlasW scaleH=$atlasH pages=1 packed=0\n")
                fntSb.append("page id=0 file=\"font_atlas.png\"\n")
                fntSb.append("chars count=${BUILTIN_FONT_CHARS.size + 1}\n")
                fntSb.append("char id=32 x=0 y=0 width=0 height=0 xoffset=0 yoffset=0 xadvance=5 page=0 chnl=15\n")

                withContext(Dispatchers.Default) {
                    BUILTIN_FONT_CHARS.forEachIndexed { idx, ch ->
                        val col = idx % cols
                        val row = idx / cols
                        val ox = col * cellSize + 1
                        val oy = row * cellSize + 1
                        val glyph = st.glyphs[ch] ?: IntArray(64)
                        val rawCell = IntArray(cellSize * cellSize)
                        if (st.fontDropShadowEnabled) {
                            val shadowCol = 0xAA020617.toInt()
                            for (gy in 0 until 8) {
                                for (gx in 0 until 8) {
                                    if (glyph[gy * 8 + gx] != 0) {
                                        val sx = (gx + 2).coerceAtMost(cellSize - 1)
                                        val sy = (gy + 2).coerceAtMost(cellSize - 1)
                                        rawCell[sy * cellSize + sx] = shadowCol
                                    }
                                }
                            }
                        }
                        for (gy in 0 until 8) {
                            for (gx in 0 until 8) {
                                if (glyph[gy * 8 + gx] != 0) {
                                    rawCell[(gy + 1) * cellSize + (gx + 1)] = st.fontColorArgb
                                }
                            }
                        }
                        if (st.fontOutlineEnabled) {
                            val withOutline = rawCell.copyOf()
                            for (y in 0 until cellSize) {
                                for (x in 0 until cellSize) {
                                    if (rawCell[y * cellSize + x] != 0) continue
                                    val touches = (x > 0 && rawCell[y * cellSize + x - 1] != 0) ||
                                        (x < cellSize - 1 && rawCell[y * cellSize + x + 1] != 0) ||
                                        (y > 0 && rawCell[(y - 1) * cellSize + x] != 0) ||
                                        (y < cellSize - 1 && rawCell[(y + 1) * cellSize + x] != 0)
                                    if (touches) withOutline[y * cellSize + x] = 0xFF020617.toInt()
                                }
                            }
                            for (y in 0 until cellSize) {
                                for (x in 0 until cellSize) {
                                    atlasPixels[(row * cellSize + y) * atlasW + (col * cellSize + x)] =
                                        withOutline[y * cellSize + x]
                                }
                            }
                        } else {
                            for (y in 0 until cellSize) {
                                for (x in 0 until cellSize) {
                                    atlasPixels[(row * cellSize + y) * atlasW + (col * cellSize + x)] =
                                        rawCell[y * cellSize + x]
                                }
                            }
                        }
                        fntSb.append("char id=${ch.code} x=${col * cellSize} y=${row * cellSize} width=$cellSize height=$cellSize xoffset=0 yoffset=0 xadvance=8 page=0 chnl=15\n")
                    }
                }

                val bmp = Bitmap.createBitmap(atlasPixels, atlasW, atlasH, Bitmap.Config.ARGB_8888)
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                        zip.putNextEntry(ZipEntry("font_atlas.png"))
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                        zip.closeEntry()

                        zip.putNextEntry(ZipEntry("font_atlas.fnt"))
                        zip.write(fntSb.toString().toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                }
                bmp.recycle()
            }.onSuccess {
                _uiState.update { it.copy(message = "Exported Pixel Font PNG + BMFont (.fnt) ZIP") }
            }.onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "Font export failed") }
            }
        }
    }

    // --- 9-Slice UI Methods ---
    fun selectPanelColor(argb: Int) {
        _uiState.update { it.copy(panelActiveColor = argb, panelEraseMode = false) }
    }

    fun setPanelEraseMode(erase: Boolean) {
        _uiState.update { it.copy(panelEraseMode = erase) }
    }

    fun togglePanelMirror() {
        _uiState.update { it.copy(panelMirror4Way = !it.panelMirror4Way) }
    }

    fun setInsetMargin(margin: Int) {
        _uiState.update { it.copy(insetMargin = margin.coerceIn(2, 10)) }
        syncHudBridge()
    }

    fun setPreviewDimensions(w: Int, h: Int) {
        _uiState.update { it.copy(previewBoxW = w.coerceIn(36, 144), previewBoxH = h.coerceIn(28, 96)) }
    }

    fun applyNineSlicePreset(preset: NineSlicePreset) {
        val next = buildNineSlicePresetPixels(preset, _uiState.value.panelSize)
        _uiState.update {
            it.copy(
                panelPixels = next,
                panelRevision = it.panelRevision + 1,
                message = "Loaded '${preset.label}' 9-slice panel"
            )
        }
        syncHudBridge()
    }

    fun paintPanelPixel(x: Int, y: Int, forceErase: Boolean = false) {
        val st = _uiState.value
        val n = st.panelSize
        if (x !in 0 until n || y !in 0 until n) return
        val color = if (forceErase || st.panelEraseMode) 0 else st.panelActiveColor
        val copy = st.panelPixels.copyOf()
        var changed = false

        fun plot(px: Int, py: Int) {
            val idx = py * n + px
            if (copy[idx] != color) {
                copy[idx] = color
                changed = true
            }
        }
        plot(x, y)
        if (st.panelMirror4Way) {
            plot(n - 1 - x, y)
            plot(x, n - 1 - y)
            plot(n - 1 - x, n - 1 - y)
        }
        if (changed) {
            _uiState.update { it.copy(panelPixels = copy, panelRevision = it.panelRevision + 1) }
            syncHudBridge()
        }
    }

    fun renderNineSliceStretchedPreview(): Bitmap {
        val st = _uiState.value
        val srcN = st.panelSize
        val src = st.panelPixels
        val inset = st.insetMargin.coerceIn(1, (srcN / 2) - 1)
        val dstW = st.previewBoxW.coerceAtLeast(inset * 2 + 2)
        val dstH = st.previewBoxH.coerceAtLeast(inset * 2 + 2)
        val out = IntArray(dstW * dstH)

        val srcMidSpan = (srcN - inset * 2).coerceAtLeast(1)
        val dstMidW = (dstW - inset * 2).coerceAtLeast(1)
        val dstMidH = (dstH - inset * 2).coerceAtLeast(1)

        fun mapCoord(pos: Int, dstTotal: Int, dstMid: Int): Int {
            return when {
                pos < inset -> pos
                pos >= dstTotal - inset -> srcN - (dstTotal - pos)
                else -> inset + (((pos - inset) * srcMidSpan) / dstMid).coerceIn(0, srcMidSpan - 1)
            }.coerceIn(0, srcN - 1)
        }

        for (y in 0 until dstH) {
            val sy = mapCoord(y, dstH, dstMidH)
            for (x in 0 until dstW) {
                val sx = mapCoord(x, dstW, dstMidW)
                out[y * dstW + x] = src[sy * srcN + sx]
            }
        }
        return Bitmap.createBitmap(out, dstW, dstH, Bitmap.Config.ARGB_8888)
    }

    fun exportNineSliceZip(destUri: Uri) {
        val st = _uiState.value
        viewModelScope.launch {
            runCatching {
                val n = st.panelSize
                val bmp = Bitmap.createBitmap(st.panelPixels, n, n, Bitmap.Config.ARGB_8888)
                val metaJson = JSONObject().apply {
                    put("app", "ShilpyPix Native Studio")
                    put("width", n)
                    put("height", n)
                    put("patchMarginLeft", st.insetMargin)
                    put("patchMarginTop", st.insetMargin)
                    put("patchMarginRight", st.insetMargin)
                    put("patchMarginBottom", st.insetMargin)
                }.toString(2)

                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?: error("Could not open SAF output stream")
                    ZipOutputStream(BufferedOutputStream(stream)).use { zip ->
                        zip.putNextEntry(ZipEntry("panel_9slice.png"))
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                        zip.closeEntry()

                        zip.putNextEntry(ZipEntry("panel_9slice.json"))
                        zip.write(metaJson.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                }
                bmp.recycle()
            }.onSuccess {
                _uiState.update { it.copy(message = "Exported 9-Slice Panel PNG + JSON margins ZIP") }
            }.onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "9-slice export failed") }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun buildNineSlicePresetPixels(preset: NineSlicePreset, size: Int): IntArray {
        val out = IntArray(size * size)
        if (preset == NineSlicePreset.HEALTH_BAR) {
            val outer = 0xFF020617.toInt()
            val frame = 0xFF94A3B8.toInt()
            val innerDark = 0xFF7F1D1D.toInt()
            val barMain = 0xFFEF4444.toInt()
            val barHi = 0xFFFCA5A5.toInt()
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val edgeDist = minOf(x, y, size - 1 - x, size - 1 - y)
                    val isCorner = (x == 0 || x == size - 1) && (y == 0 || y == size - 1)
                    if (isCorner) continue
                    out[y * size + x] = when {
                        edgeDist == 0 -> outer
                        edgeDist == 1 -> frame
                        edgeDist == 2 -> innerDark
                        y in 3..5 -> barHi
                        y >= size - 4 -> innerDark
                        else -> barMain
                    }
                }
            }
            return out
        }
        if (preset == NineSlicePreset.INVENTORY_SLOT) {
            val outer = 0xFF0F172A.toInt()
            val bevelHi = 0xFF94A3B8.toInt()
            val bevelLo = 0xFF334155.toInt()
            val rivet = 0xFFF59E0B.toInt()
            val slotBg = 0xFF1E293B.toInt()
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val edgeDist = minOf(x, y, size - 1 - x, size - 1 - y)
                    val isCorner = (x == 0 || x == size - 1) && (y == 0 || y == size - 1)
                    if (isCorner) continue
                    val isRivet = (x == 2 || x == size - 3) && (y == 2 || y == size - 3)
                    out[y * size + x] = when {
                        isRivet -> rivet
                        edgeDist == 0 -> outer
                        edgeDist == 1 -> if (x + y < size) bevelLo else bevelHi
                        edgeDist == 2 -> bevelLo
                        else -> slotBg
                    }
                }
            }
            return out
        }
        if (preset == NineSlicePreset.DIALOG_DARK) {
            val outer = 0xFF020617.toInt()
            val rim = 0xFFE2E8F0.toInt()
            val cyan = 0xFF38BDF8.toInt()
            val bg = 0xFF0B1120.toInt()
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val edgeDist = minOf(x, y, size - 1 - x, size - 1 - y)
                    val isCorner = (x == 0 || x == size - 1) && (y == 0 || y == size - 1)
                    if (isCorner) continue
                    val cornerOrnament = (x in 2..3 || x in (size - 4)..(size - 3)) &&
                        (y in 2..3 || y in (size - 4)..(size - 3))
                    out[y * size + x] = when {
                        edgeDist == 0 -> outer
                        edgeDist == 1 -> rim
                        cornerOrnament -> cyan
                        edgeDist == 2 -> Color.argb(255, 14, 116, 144)
                        else -> bg
                    }
                }
            }
            return out
        }
        val (outer, highlight, inner, fill) = when (preset) {
            NineSlicePreset.RPG_BLUE -> listOf(0xFF0F172A.toInt(), 0xFFE2E8F0.toInt(), 0xFF38BDF8.toInt(), 0xFF1E3A8A.toInt())
            NineSlicePreset.PARCHMENT -> listOf(0xFF451A03.toInt(), 0xFFFEF3C7.toInt(), 0xFFD97706.toInt(), 0xFFFDE68A.toInt())
            NineSlicePreset.CYBER_HUD -> listOf(0xFF020617.toInt(), 0xFF22D3EE.toInt(), 0xFF0E7490.toInt(), 0xFF0F172A.toInt())
            else -> listOf(0xFF1E293B.toInt(), 0xFF94A3B8.toInt(), 0xFF475569.toInt(), 0xFF334155.toInt())
        }
        for (y in 0 until size) {
            for (x in 0 until size) {
                val edgeDist = minOf(x, y, size - 1 - x, size - 1 - y)
                val isCornerPixel = (x == 0 || x == size - 1) && (y == 0 || y == size - 1)
                if (isCornerPixel) continue // clean rounded corner notch
                out[y * size + x] = when (edgeDist) {
                    0 -> outer
                    1 -> highlight
                    2 -> inner
                    3 -> if ((x == 3 || x == size - 4) && (y == 3 || y == size - 4)) highlight else fill
                    else -> fill
                }
            }
        }
        return out
    }

    private fun buildStarterGlyph(ch: Char): IntArray {
        // 5x7 crisp bitmap patterns anchored at (x=1, y=0) inside 8x8 glyph cell
        val rows: List<String> = when (ch) {
            'A' -> listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#")
            'B' -> listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.")
            'C' -> listOf(".####", "#....", "#....", "#....", "#....", "#....", ".####")
            'D' -> listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.")
            'E' -> listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####")
            'F' -> listOf("#####", "#....", "#....", "####.", "#....", "#....", "#....")
            'G' -> listOf(".####", "#....", "#....", "#..##", "#...#", "#...#", ".###.")
            'H' -> listOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#")
            'I' -> listOf(".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###.")
            'J' -> listOf("..###", "...#.", "...#.", "...#.", "#..#.", "#..#.", ".##..")
            'K' -> listOf("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#")
            'L' -> listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####")
            'M' -> listOf("#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#")
            'N' -> listOf("#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#")
            'O' -> listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.")
            'P' -> listOf("####.", "#...#", "#...#", "####.", "#....", "#....", "#....")
            'Q' -> listOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#")
            'R' -> listOf("####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#")
            'S' -> listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####.")
            'T' -> listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..")
            'U' -> listOf("#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.")
            'V' -> listOf("#...#", "#...#", "#...#", "#...#", ".#.#.", ".#.#.", "..#..")
            'W' -> listOf("#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#")
            'X' -> listOf("#...#", ".#.#.", "..#..", "..#..", ".#.#.", "#...#", "#...#")
            'Y' -> listOf("#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..")
            'Z' -> listOf("#####", "....#", "...#.", "..#..", ".#...", "#....", "#####")
            '0' -> listOf(".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###.")
            '1' -> listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###.")
            '2' -> listOf(".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####")
            '3' -> listOf("####.", "....#", "....#", ".###.", "....#", "....#", "####.")
            '4' -> listOf("#...#", "#...#", "#...#", "#####", "....#", "....#", "....#")
            '5' -> listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###.")
            '6' -> listOf(".###.", "#....", "####.", "#...#", "#...#", "#...#", ".###.")
            '7' -> listOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#...")
            '8' -> listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.")
            '9' -> listOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##..")
            '!' -> listOf("..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#..")
            '?' -> listOf(".###.", "#...#", "...#.", "..#..", "..#..", ".....", "..#..")
            '.' -> listOf(".....", ".....", ".....", ".....", ".....", ".....", "..#..")
            ',' -> listOf(".....", ".....", ".....", ".....", ".....", "..#..", ".#...")
            ':' -> listOf(".....", "..#..", "..#..", ".....", "..#..", "..#..", ".....")
            '+' -> listOf(".....", "..#..", "..#..", "#####", "..#..", "..#..", ".....")
            '-' -> listOf(".....", ".....", ".....", "#####", ".....", ".....", ".....")
            '/' -> listOf("....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#....")
            '(' -> listOf("...#.", "..#..", ".#...", ".#...", ".#...", "..#..", "...#.")
            ')' -> listOf(".#...", "..#..", "...#.", "...#.", "...#.", "..#..", ".#...")
            else -> emptyList()
        }
        val out = IntArray(64)
        for (y in rows.indices) {
            val rowStr = rows[y]
            for (x in rowStr.indices) {
                if (rowStr[x] == '#') {
                    out[y * 8 + (x + 1)] = 1
                }
            }
        }
        return out
    }
}
