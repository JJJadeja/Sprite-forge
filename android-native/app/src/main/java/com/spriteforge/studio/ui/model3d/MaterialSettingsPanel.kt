package com.spriteforge.studio.ui.model3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spriteforge.studio.domain.model.VoxelMaterialPreset
import com.spriteforge.studio.domain.model.VoxelMaterialPresets
import com.spriteforge.studio.domain.model.VoxelMaterialProperties
import com.spriteforge.studio.domain.model.toHexRgbString
import com.spriteforge.studio.ui.components.HueSlidingBar
import com.spriteforge.studio.ui.components.ToneSlidingBar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose Material Settings panel for assigning PBR metallic and roughness
 * shading properties per voxel color inside the ModelEditor3D studio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialSettingsPanel(
    selectedColorArgb: Int,
    properties: VoxelMaterialProperties,
    colorEntries: List<VoxelColorEntry>,
    onSelectColor: (Int) -> Unit,
    onPickBrushColor: (Int) -> Unit = onSelectColor,
    onMetallicChange: (Float) -> Unit,
    onRoughnessChange: (Float) -> Unit,
    onEmissiveChange: (Float) -> Unit = {},
    onNoiseChange: (Float) -> Unit = {},
    onApplyPreset: (VoxelMaterialPreset) -> Unit,
    onResetColor: () -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = properties.clamped()
    val customizedCount = colorEntries.count { it.isCustomized }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Material Settings",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "$customizedCount customized voxel colors",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }

                if (customizedCount > 0) {
                    TextButton(onClick = onResetAll) {
                        Text("Reset All", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    }
                }
            }

            // Horizontal Sliding Swatch Bar + Smooth Hue/Tone Sliding Bars
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(colorEntries, key = { it.colorArgb }) { entry ->
                    val isSelected = entry.colorArgb == selectedColorArgb
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFF1E293B) else Color.Transparent)
                            .clickable { onSelectColor(entry.colorArgb) }
                            .padding(horizontal = 5.dp, vertical = 4.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(entry.colorArgb))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF475569),
                                        shape = CircleShape
                                    )
                            )
                            if (entry.isCustomized) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF38BDF8))
                                        .border(1.dp, Color(0xFF0F172A), CircleShape)
                                )
                            }
                        }
                        if (entry.count > 0) {
                            Text(
                                text = "${entry.count}",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (isSelected) Color.White else Color(0xFF64748B)
                            )
                        }
                    }
                }
            }

            HueSlidingBar(
                colorArgb = selectedColorArgb,
                onColorChange = onPickBrushColor,
                barHeight = 16.dp
            )
            ToneSlidingBar(
                colorArgb = selectedColorArgb,
                onColorChange = onPickBrushColor,
                barHeight = 14.dp
            )

            HorizontalDivider(color = Color(0xFF1E293B))

            // Selected voxel color + real-time PBR shading preview orb
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PbrSpherePreviewSwatch(
                        colorArgb = selectedColorArgb,
                        metallic = clamped.metallic,
                        roughness = clamped.roughness,
                        emissive = clamped.emissive,
                        noise = clamped.noise,
                        modifier = Modifier.size(44.dp)
                    )
                    Column {
                        Text(
                            text = selectedColorArgb.toHexRgbString(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        )
                        Text(
                            text = "M ${(clamped.metallic * 100f).roundToInt()}% · R ${(clamped.roughness * 100f).roundToInt()}% · E ${(clamped.emissive * 100f).roundToInt()}% · N ${(clamped.noise * 100f).roundToInt()}%",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF38BDF8)
                        )
                    }
                }

                IconButton(onClick = onResetColor) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset selected color material",
                        tint = Color(0xFF94A3B8)
                    )
                }
            }

            // Quick Finish Presets (wrapping grid, zero cropped labels)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VoxelMaterialPresets.ALL.forEach { preset ->
                    val isMatching =
                        abs(preset.properties.metallic - clamped.metallic) < 0.05f &&
                            abs(preset.properties.roughness - clamped.roughness) < 0.05f &&
                            abs(preset.properties.emissive - clamped.emissive) < 0.08f &&
                            abs(preset.properties.noise - clamped.noise) < 0.08f
                    FilterChip(
                        selected = isMatching,
                        onClick = { onApplyPreset(preset) },
                        label = { Text(preset.label, fontSize = 11.sp) }
                    )
                }
            }

            // Metallic Slider
            MaterialPropertySliderRow(
                label = "Metallic",
                value = clamped.metallic,
                range = 0f..1f,
                onValueChange = onMetallicChange
            )

            // Roughness Slider
            MaterialPropertySliderRow(
                label = "Roughness",
                value = clamped.roughness,
                range = 0.04f..1f,
                onValueChange = onRoughnessChange
            )

            // Emissive Glow Slider
            MaterialPropertySliderRow(
                label = "Emissive Glow",
                value = clamped.emissive,
                range = 0f..1f,
                accentColor = Color(0xFFF59E0B),
                onValueChange = onEmissiveChange
            )

            // Procedural Surface Noise Slider
            MaterialPropertySliderRow(
                label = "Surface Noise",
                value = clamped.noise,
                range = 0f..1f,
                accentColor = Color(0xFFA78BFA),
                onValueChange = onNoiseChange
            )
        }
    }
}

@Composable
private fun MaterialPropertySliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color = Color(0xFF38BDF8),
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 12.sp, color = Color(0xFFCBD5E1), fontWeight = FontWeight.Medium)
            Text(
                text = String.format(Locale.US, "%.2f", value),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun PbrSpherePreviewSwatch(
    colorArgb: Int,
    metallic: Float,
    roughness: Float,
    emissive: Float = 0f,
    noise: Float = 0f,
    modifier: Modifier = Modifier
) {
    val base = Color(colorArgb)
    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .border(
                width = if (emissive > 0.1f) 2.dp else 1.dp,
                color = if (emissive > 0.1f) lerp(Color(0xFF334155), base, emissive) else Color(0xFF334155),
                shape = CircleShape
            )
    ) {
        val radius = size.minDimension / 2f
        val specularStrength = (1f - roughness * 0.78f).coerceIn(0.15f, 1f)
        val highlight = lerp(Color.White, base, metallic * 0.45f)
            .copy(alpha = (0.35f + specularStrength * 0.65f).coerceIn(0f, 1f))
        val midtone = lerp(base, Color.White, emissive * 0.35f)
        val shadowBase = lerp(base, Color(0xFF020617), (0.45f + metallic * 0.35f).coerceIn(0f, 0.9f))
        val shadow = lerp(shadowBase, base, emissive * 0.85f)

        val focusOffset = Offset(size.width * 0.34f, size.height * 0.30f)
        val highlightRadius = radius * (0.28f + roughness * 0.72f)

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to highlight,
                    0.35f to midtone,
                    1.0f to shadow
                ),
                center = focusOffset,
                radius = radius * 1.45f
            )
        )
        if (emissive > 0.04f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(base, Color.White, 0.4f).copy(alpha = (emissive * 0.55f).coerceIn(0f, 0.65f)),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = radius * 1.15f
                )
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.15f + (1f - roughness) * 0.75f).coerceIn(0f, 0.95f)),
                    Color.Transparent
                ),
                center = focusOffset,
                radius = highlightRadius.coerceAtLeast(4f)
            ),
            radius = highlightRadius,
            center = focusOffset
        )
        if (noise > 0.04f) {
            val dots = 10
            for (i in 0 until dots) {
                val fx = (((i * 37) % 11) / 10f) * 0.68f + 0.16f
                val fy = (((i * 53) % 11) / 10f) * 0.68f + 0.16f
                drawCircle(
                    color = if (i % 2 == 0) Color.Black.copy(alpha = noise * 0.35f) else Color.White.copy(alpha = noise * 0.25f),
                    radius = 1.6f,
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
        }
    }
}
