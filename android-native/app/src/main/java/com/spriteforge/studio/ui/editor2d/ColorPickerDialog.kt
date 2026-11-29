package com.spriteforge.studio.ui.editor2d

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spriteforge.studio.domain.model.HueShiftRampGenerator
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ColorPickerDialog(
    initialColorArgb: Int,
    onDismiss: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onAddToPalette: (Int) -> Unit,
    onAddRampToPalette: ((List<Int>) -> Unit)? = null
) {
    val initialHsv = remember(initialColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColorArgb, it) }
    }
    var hue by remember(initialColorArgb) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(initialColorArgb) { mutableFloatStateOf(initialHsv[1]) }
    var valBright by remember(initialColorArgb) { mutableFloatStateOf(initialHsv[2]) }
    var hexText by remember(initialColorArgb) {
        mutableStateOf(String.format(Locale.US, "%06X", initialColorArgb and 0x00FFFFFF))
    }

    val currentArgb = AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, valBright))

    fun syncHexFromHsv() {
        val c = AndroidColor.HSVToColor(255, floatArrayOf(hue, sat, valBright))
        hexText = String.format(Locale.US, "%06X", c and 0x00FFFFFF)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("HSV & Hex Color Picker", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(currentArgb))
                            .border(2.dp, Color.White, CircleShape)
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val cleaned = raw.uppercase(Locale.US).filter { it in "0123456789ABCDEF" }.take(6)
                            hexText = cleaned
                            if (cleaned.length == 6) {
                                runCatching {
                                    val parsed = (0xFF000000L or cleaned.toLong(16)).toInt()
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(parsed, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    valBright = hsv[2]
                                }
                            }
                        },
                        prefix = { Text("#", fontFamily = FontFamily.Monospace) },
                        label = { Text("Hex RGB") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Hue Gradient Bar + Slider
                Text("Hue: ${hue.roundToInt()}°", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                ) {
                    drawRect(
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
                        )
                    )
                }
                Slider(
                    value = hue,
                    onValueChange = {
                        hue = it
                        syncHexFromHsv()
                    },
                    valueRange = 0f..360f
                )

                Text("Saturation: ${(sat * 100f).roundToInt()}%", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Slider(
                    value = sat,
                    onValueChange = {
                        sat = it
                        syncHexFromHsv()
                    },
                    valueRange = 0f..1f
                )

                Text("Brightness: ${(valBright * 100f).roundToInt()}%", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Slider(
                    value = valBright,
                    onValueChange = {
                        valBright = it
                        syncHexFromHsv()
                    },
                    valueRange = 0f..1f
                )

                val shadingRamp = remember(currentArgb) {
                    HueShiftRampGenerator.generateHueShiftedRamp(currentArgb)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hue-Shifted Ramp", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    if (onAddRampToPalette != null) {
                        TextButton(
                            onClick = {
                                onAddRampToPalette(shadingRamp)
                                onDismiss()
                            }
                        ) {
                            Text("+ Add Ramp", fontSize = 11.sp)
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(shadingRamp) { swatch ->
                        val isCenter = swatch == currentArgb
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(
                                    width = if (isCenter) 2.dp else 1.dp,
                                    color = if (isCenter) Color.White else Color(0xFF334155),
                                    shape = CircleShape
                                )
                                .clickable {
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(swatch, hsv)
                                    hue = hsv[0]
                                    sat = hsv[1]
                                    valBright = hsv[2]
                                    hexText = String.format(Locale.US, "%06X", swatch and 0x00FFFFFF)
                                }
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                OutlinedButton(
                    onClick = {
                        onAddToPalette(currentArgb)
                        onDismiss()
                    }
                ) {
                    Text("+ Palette", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSelectColor(currentArgb)
                    onDismiss()
                }
            ) {
                Text("Use Color", fontSize = 12.sp)
            }
        }
    )
}
