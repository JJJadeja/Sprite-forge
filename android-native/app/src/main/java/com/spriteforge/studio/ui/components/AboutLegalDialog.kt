package com.spriteforge.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class LegalTab(val label: String) {
    ABOUT("About"),
    PRIVACY("Privacy"),
    LICENSES("Licenses")
}

private const val SUPPORT_EMAIL = "for.only.support@gmail.com"
private const val DEVELOPER_NAME = "Jaydeepsinh"
private const val APP_PACKAGE = "com.shilpypix.studio"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutLegalDialog(
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    var activeTab by remember { mutableStateOf(LegalTab.ABOUT) }
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color(0xFFF8FAFC),
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Text(
                text = "ShilpyPix · About & Legal",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegalTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, fontSize = 11.sp) }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        LegalTab.ABOUT -> {
                            InfoBlock(
                                title = "ShilpyPix Studio",
                                body = "Offline-first 2D pixel art, 3D voxel sculpting, sprite sheet baking, tilemap, font, and 9-slice UI toolkit for Android."
                            )
                            InfoBlock(
                                title = "Developer",
                                body = DEVELOPER_NAME
                            )
                            InfoBlock(
                                title = "Package ID",
                                body = APP_PACKAGE,
                                mono = true
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF090F1D))
                                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(SUPPORT_EMAIL))
                                        onFeedback("Copied $SUPPORT_EMAIL")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Support Email",
                                        fontSize = 10.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = SUPPORT_EMAIL,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF38BDF8),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy Support Email",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "Tap email above to copy. No account or developer server required.",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }

                        LegalTab.PRIVACY -> {
                            InfoBlock(
                                title = "Last Updated",
                                body = "December 20, 2026 · Developer: $DEVELOPER_NAME"
                            )
                            InfoBlock(
                                title = "1. No Developer Server",
                                body = "ShilpyPix does not require an account or login. The developer does not operate a server that collects, stores, sells, or shares your personal information or artwork."
                            )
                            InfoBlock(
                                title = "2. Local Projects, Photos & Models",
                                body = "All sprites, 3D models, tilemaps, fonts, UI panels, and exports stay locally on your device. Photos picked or captured and any user-imported .onnx or .tflite files are processed directly on your device."
                            )
                            InfoBlock(
                                title = "3. Google Play Services & ML Kit",
                                body = "On-device subject cutout uses Google Play Services ML Kit Subject Segmentation. Play Services may connect once to download and maintain the local model and handles diagnostics under Google's Privacy Policy and ML Kit Terms of Service."
                            )
                            InfoBlock(
                                title = "4. Optional Custom Server Mode",
                                body = "Only if you manually enter your own server URL in Custom Server settings will a selected photo be sent directly to that URL. The developer does not operate or control custom servers."
                            )
                            InfoBlock(
                                title = "5. Ads, Tracking & Children",
                                body = "ShilpyPix does not currently show ads or use ad trackers. It is a general-audience creative tool not directed at children under 13. If ads are added later, this policy and Play Store disclosures will be updated first."
                            )
                            InfoBlock(
                                title = "6. Delete Data & Contact",
                                body = "Delete projects in-app, use Clear All in any editor, or clear app storage / uninstall to remove all local data. Contact: $SUPPORT_EMAIL"
                            )
                        }

                        LegalTab.LICENSES -> {
                            Text(
                                text = "ShilpyPix does not bundle third-party .onnx or .tflite AI model weights inside the app. The libraries below are included under their respective licenses:",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8),
                                lineHeight = 15.sp
                            )

                            LicenseEntry(
                                name = "Google Filament & SceneView",
                                license = "Apache License 2.0",
                                copyright = "Copyright Google LLC & SceneView contributors"
                            )
                            LicenseEntry(
                                name = "Google LiteRT (TensorFlow Lite)",
                                license = "Apache License 2.0",
                                copyright = "Copyright The TensorFlow Authors / Google LLC"
                            )
                            LicenseEntry(
                                name = "Kotlin, Coroutines, Serialization, AndroidX & Jetpack Compose",
                                license = "Apache License 2.0",
                                copyright = "Copyright JetBrains s.r.o. & The Android Open Source Project"
                            )
                            LicenseEntry(
                                name = "Microsoft ONNX Runtime",
                                license = "MIT License",
                                copyright = "Copyright (c) Microsoft Corporation"
                            )
                            LicenseEntry(
                                name = "Google Play Services ML Kit Subject Segmentation",
                                license = "Google ML Kit Terms of Service",
                                copyright = "https://developers.google.com/ml-kit/terms"
                            )

                            HorizontalDivider(color = Color(0xFF1E293B))

                            InfoBlock(
                                title = "Apache License, Version 2.0 (Summary Notice)",
                                body = "Licensed under the Apache License, Version 2.0 (the \"License\"); you may not use these libraries except in compliance with the License. You may obtain a copy of the License at:\nhttps://www.apache.org/licenses/LICENSE-2.0\n\nUnless required by applicable law or agreed to in writing, software distributed under the License is distributed on an \"AS IS\" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied."
                            )

                            InfoBlock(
                                title = "MIT License (ONNX Runtime)",
                                body = "Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the \"Software\"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:\n\nThe above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.\n\nTHE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE."
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun InfoBlock(
    title: String,
    body: String,
    mono: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF38BDF8)
        )
        Text(
            text = body,
            fontSize = 11.sp,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            color = Color(0xFFCBD5E1),
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun LicenseEntry(
    name: String,
    license: String,
    copyright: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF090F1D))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = name,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFF8FAFC)
        )
        Text(
            text = license,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF34D399)
        )
        Text(
            text = copyright,
            fontSize = 10.sp,
            color = Color(0xFF94A3B8)
        )
    }
}
