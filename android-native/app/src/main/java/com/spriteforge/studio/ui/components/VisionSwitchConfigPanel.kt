package com.spriteforge.studio.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spriteforge.studio.data.local.CustomServerFormat
import com.spriteforge.studio.data.local.ModelInputNorm
import com.spriteforge.studio.data.local.StudioPreferences
import com.spriteforge.studio.data.local.StudioPreferencesStore
import com.spriteforge.studio.data.local.VisionPipelineMode
import com.spriteforge.studio.engine.vision.CustomLocalModelRunner
import com.spriteforge.studio.engine.vision.CustomModelSlot
import com.spriteforge.studio.engine.vision.DeviceCapabilityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Brand-neutral 3-switch AI/Processing selector shared by 2D and 3D Gallery/Camera dialogs.
 * Contains zero third-party AI brand names, preset service lists, or bundled weights.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisionSwitchConfigPanel(
    prefs: StudioPreferences,
    showDepthModelSlot: Boolean,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capability = remember { DeviceCapabilityGuard.inspect(context) }
    var pendingSlot by remember { mutableStateOf(CustomModelSlot.CUTOUT) }
    var showServerKey by remember { mutableStateOf(false) }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val targetSlot = pendingSlot
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    CustomLocalModelRunner.importModelFromUri(context, uri, targetSlot)
                }
            }.onSuccess { info ->
                StudioPreferencesStore.update(context) { cur ->
                    if (targetSlot == CustomModelSlot.CUTOUT) {
                        cur.copy(
                            customCutoutModelPath = info.savedPath,
                            customCutoutModelName = "${info.displayName} (${"%.1f".format(info.sizeMb)} MB)",
                            customCutoutModelStatus = info.validation.summary
                        )
                    } else {
                        cur.copy(
                            customDepthModelPath = info.savedPath,
                            customDepthModelName = "${info.displayName} (${"%.1f".format(info.sizeMb)} MB)",
                            customDepthModelStatus = info.validation.summary
                        )
                    }
                }
                onFeedback("${targetSlot.label}: ${info.validation.summary}")
            }.onFailure { err ->
                onFeedback(err.message ?: "Could not load model file")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B1220))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Processing Engine",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE2E8F0),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = capability.tierBadge,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF38BDF8),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF131D31))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VisionPipelineMode.entries.forEach { mode ->
                val icon = when (mode) {
                    VisionPipelineMode.STANDARD_OFFLINE -> Icons.Default.OfflineBolt
                    VisionPipelineMode.CUSTOM_LOCAL_MODEL -> Icons.Default.Memory
                    VisionPipelineMode.CUSTOM_SERVER -> Icons.Default.CloudQueue
                }
                FilterChip(
                    selected = prefs.visionMode == mode,
                    onClick = {
                        scope.launch {
                            StudioPreferencesStore.update(context) { it.copy(visionMode = mode) }
                        }
                    },
                    leadingIcon = {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                    },
                    label = { Text(mode.label, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                )
            }
        }

        Text(
            text = prefs.visionMode.hint,
            fontSize = 10.sp,
            color = Color(0xFF94A3B8)
        )

        when (prefs.visionMode) {
            VisionPipelineMode.STANDARD_OFFLINE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Smart Foreground Cutout",
                            fontSize = 11.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Separates subject from room or outdoor clutter automatically",
                            fontSize = 9.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    Switch(
                        checked = prefs.smartCutoutEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                StudioPreferencesStore.update(context) {
                                    it.copy(smartCutoutEnabled = enabled)
                                }
                            }
                        }
                    )
                }
            }

            VisionPipelineMode.CUSTOM_LOCAL_MODEL -> {
                Text(
                    text = capability.recommendationHint,
                    fontSize = 9.sp,
                    color = Color(0xFF38BDF8)
                )
                CustomModelSlotRow(
                    slotLabel = "Cutout Model (.onnx / .tflite)",
                    loadedName = prefs.customCutoutModelName,
                    statusText = prefs.customCutoutModelStatus,
                    onPick = {
                        pendingSlot = CustomModelSlot.CUTOUT
                        modelPickerLauncher.launch(arrayOf("*/*"))
                    },
                    onTest = {
                        scope.launch {
                            val report = withContext(Dispatchers.IO) {
                                CustomLocalModelRunner.inspectModelFile(
                                    context, prefs.customCutoutModelPath, CustomModelSlot.CUTOUT
                                )
                            }
                            StudioPreferencesStore.update(context) {
                                it.copy(customCutoutModelStatus = report.summary)
                            }
                            onFeedback("Cutout: ${report.summary}")
                        }
                    },
                    onClear = {
                        CustomLocalModelRunner.deleteModelFile(prefs.customCutoutModelPath)
                        scope.launch {
                            StudioPreferencesStore.update(context) {
                                it.copy(
                                    customCutoutModelPath = "",
                                    customCutoutModelName = "",
                                    customCutoutModelStatus = ""
                                )
                            }
                        }
                    }
                )
                if (showDepthModelSlot) {
                    CustomModelSlotRow(
                        slotLabel = "Depth Model (.onnx / .tflite)",
                        loadedName = prefs.customDepthModelName,
                        statusText = prefs.customDepthModelStatus,
                        onPick = {
                            pendingSlot = CustomModelSlot.DEPTH
                            modelPickerLauncher.launch(arrayOf("*/*"))
                        },
                        onTest = {
                            scope.launch {
                                val report = withContext(Dispatchers.IO) {
                                    CustomLocalModelRunner.inspectModelFile(
                                        context, prefs.customDepthModelPath, CustomModelSlot.DEPTH
                                    )
                                }
                                StudioPreferencesStore.update(context) {
                                    it.copy(customDepthModelStatus = report.summary)
                                }
                                onFeedback("Depth: ${report.summary}")
                            }
                        },
                        onClear = {
                            CustomLocalModelRunner.deleteModelFile(prefs.customDepthModelPath)
                            scope.launch {
                                StudioPreferencesStore.update(context) {
                                    it.copy(
                                        customDepthModelPath = "",
                                        customDepthModelName = "",
                                        customDepthModelStatus = ""
                                    )
                                }
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Invert Depth", fontSize = 10.sp, color = Color.White)
                            Text(
                                "Turn on if the 3D sculpt pops backward",
                                fontSize = 9.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        Switch(
                            checked = prefs.invertCustomDepth,
                            onCheckedChange = { inv ->
                                scope.launch {
                                    StudioPreferencesStore.update(context) {
                                        it.copy(invertCustomDepth = inv)
                                    }
                                }
                            }
                        )
                    }
                }
                Text("Input Normalization", fontSize = 10.sp, color = Color(0xFFCBD5E1))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModelInputNorm.entries.forEach { norm ->
                        FilterChip(
                            selected = prefs.customModelInputNorm == norm,
                            onClick = {
                                scope.launch {
                                    StudioPreferencesStore.update(context) {
                                        it.copy(customModelInputNorm = norm)
                                    }
                                }
                            },
                            label = { Text(norm.label, fontSize = 9.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text(
                    text = "ImageNet for U²-Netp / Depth Anything V2 · [-0.5..0.5] for RMBG-1.4 / IS-Net",
                    fontSize = 8.sp,
                    color = Color(0xFF64748B)
                )
            }

            VisionPipelineMode.CUSTOM_SERVER -> {
                OutlinedTextField(
                    value = prefs.customServerUrl,
                    onValueChange = { url ->
                        scope.launch {
                            StudioPreferencesStore.update(context) { it.copy(customServerUrl = url) }
                        }
                    },
                    singleLine = true,
                    label = { Text("Endpoint URL (https://...)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prefs.customServerApiKey,
                    onValueChange = { key ->
                        scope.launch {
                            StudioPreferencesStore.update(context) { it.copy(customServerApiKey = key) }
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showServerKey) VisualTransformation.None else PasswordVisualTransformation(),
                    label = { Text("Auth Key / Token (Optional)", fontSize = 11.sp) },
                    trailingIcon = {
                        IconButton(onClick = { showServerKey = !showServerKey }) {
                            Text(
                                text = if (showServerKey) "Hide" else "Show",
                                fontSize = 9.sp,
                                color = Color(0xFF38BDF8)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Expected Server Response", fontSize = 10.sp, color = Color(0xFF94A3B8))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CustomServerFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = prefs.customServerFormat == fmt,
                            onClick = {
                                scope.launch {
                                    StudioPreferencesStore.update(context) {
                                        it.copy(customServerFormat = fmt)
                                    }
                                }
                            },
                            label = { Text(fmt.label, fontSize = 9.sp) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomModelSlotRow(
    slotLabel: String,
    loadedName: String,
    statusText: String,
    onPick: () -> Unit,
    onTest: () -> Unit,
    onClear: () -> Unit
) {
    val statusColor = when {
        statusText.startsWith("✓") -> Color(0xFF34D399)
        statusText.startsWith("⚠") -> Color(0xFFFBBF24)
        statusText.startsWith("✗") -> Color(0xFFF87171)
        else -> Color(0xFF64748B)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(slotLabel, fontSize = 10.sp, color = Color(0xFFCBD5E1))
                Text(
                    text = loadedName.ifBlank { "None selected (uses Standard Offline fallback)" },
                    fontSize = 9.sp,
                    color = if (loadedName.isBlank()) Color(0xFF64748B) else Color(0xFFE2E8F0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(onClick = onPick) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(13.dp))
                Text(" Pick", fontSize = 10.sp)
            }
            if (loadedName.isNotBlank()) {
                TextButton(onClick = onTest) {
                    Text("Test", fontSize = 9.sp, color = Color(0xFF38BDF8))
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = "Clear model", modifier = Modifier.size(15.dp))
                }
            }
        }
        if (loadedName.isNotBlank()) {
            Text(
                text = statusText.ifBlank { "Loaded — tap Test to verify compatibility" },
                fontSize = 9.sp,
                color = statusColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
