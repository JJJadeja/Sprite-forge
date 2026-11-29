package com.spriteforge.studio.data.local

import android.content.Context
import android.graphics.Color
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PaletteFileParser {

    suspend fun importFromUri(context: Context, uri: Uri): List<Int> = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return@withContext emptyList()
        parseText(text)
    }

    fun parseText(raw: String): List<Int> {
        val trimmed = raw.trim()
        if (trimmed.startsWith("GIMP Palette", ignoreCase = true)) {
            return parseGpl(trimmed)
        }
        return parseHex(trimmed)
    }

    private fun parseHex(raw: String): List<Int> {
        val regex = Regex("#?([0-9A-Fa-f]{6})")
        return raw.lineSequence()
            .mapNotNull { line ->
                val match = regex.find(line.trim()) ?: return@mapNotNull null
                val rgb = match.groupValues[1].toLong(16)
                (0xFF000000L or rgb).toInt()
            }
            .distinct()
            .toList()
    }

    private fun parseGpl(raw: String): List<Int> {
        val colors = ArrayList<Int>()
        for (line in raw.lineSequence()) {
            val clean = line.trim()
            if (clean.isEmpty() ||
                clean.startsWith("#") ||
                clean.startsWith("GIMP", ignoreCase = true) ||
                clean.startsWith("Name:", ignoreCase = true) ||
                clean.startsWith("Columns:", ignoreCase = true)
            ) continue

            val parts = clean.split(Regex("\\s+"))
            if (parts.size >= 3) {
                val r = parts[0].toIntOrNull()?.coerceIn(0, 255) ?: continue
                val g = parts[1].toIntOrNull()?.coerceIn(0, 255) ?: continue
                val b = parts[2].toIntOrNull()?.coerceIn(0, 255) ?: continue
                colors.add(Color.rgb(r, g, b))
            }
        }
        return colors.distinct()
    }
}
