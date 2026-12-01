package com.spriteforge.studio.ui.editor2d

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spriteforge.studio.domain.model.FrameTag
import com.spriteforge.studio.domain.model.PlaybackLoopMode
import com.spriteforge.studio.domain.model.SpriteFrame

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelineBar(
    frames: List<SpriteFrame>,
    frameThumbnails: List<Bitmap>,
    frameTags: List<FrameTag> = emptyList(),
    activeLoopTagId: String? = null,
    revisionTick: Int,
    currentFrameIndex: Int,
    fps: Int,
    loopMode: PlaybackLoopMode,
    isPlaying: Boolean,
    onionSkinEnabled: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCycleLoopMode: () -> Unit,
    onSelectFrame: (Int) -> Unit,
    onAddFrame: () -> Unit,
    onDuplicateFrame: () -> Unit,
    onDeleteFrame: () -> Unit,
    onSelectFrameTag: (FrameTag) -> Unit = {},
    onDeleteFrameTag: (String) -> Unit = {},
    onOpenTagDialog: () -> Unit = {},
    onOpenTimingInspector: () -> Unit = {},
    onTogglePlay: () -> Unit,
    onToggleOnionSkin: () -> Unit,
    onOpenOnionSkinSettings: () -> Unit = {},
    onChangeFps: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF0B1220),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        IconButton(onClick = onTogglePlay, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play Animation",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        val defaultMs = (1000 / fps.coerceAtLeast(1)).coerceAtLeast(25)
                        val curFrameMs = frames.getOrNull(currentFrameIndex)?.customDurationMs ?: defaultMs
                        val isCustomMs = frames.getOrNull(currentFrameIndex)?.customDurationMs != null
                        Text(
                            text = "${fps}fps",
                            color = Color(0xFFCBD5E1),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFF1E293B))
                                .clickable { onChangeFps(if (fps >= 24) 4 else fps + 4) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                        Text(
                            text = if (isCustomMs) "*${curFrameMs}ms" else "${curFrameMs}ms",
                            color = if (isCustomMs) Color(0xFFFCD34D) else Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFF1E293B))
                                .clickable(onClick = onOpenTimingInspector)
                                .padding(horizontal = 5.dp, vertical = 3.dp)
                        )
                        IconButton(onClick = onCycleLoopMode, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = if (loopMode == PlaybackLoopMode.PING_PONG) {
                                    Icons.Default.SwapHoriz
                                } else {
                                    Icons.Default.Repeat
                                },
                                contentDescription = "Playback Loop: ${loopMode.label}",
                                tint = if (loopMode == PlaybackLoopMode.PING_PONG) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onToggleOnionSkin, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Default.FilterNone,
                                contentDescription = "Onion Skin",
                                tint = if (onionSkinEnabled) MaterialTheme.colorScheme.primary else Color(0xFF64748B),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(onClick = onOpenOnionSkinSettings, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Onion Skin Settings",
                                tint = if (onionSkinEnabled) Color(0xFF7DD3FC) else Color(0xFF64748B),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFF1E293B))
                                .clickable(onClick = onToggleExpanded)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "F${currentFrameIndex + 1}/${frames.size}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                contentDescription = if (expanded) "Collapse Timeline" else "Expand Timeline",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        IconButton(onClick = onDuplicateFrame, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Duplicate Frame",
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        IconButton(
                            onClick = onDeleteFrame,
                            enabled = frames.size > 1,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Frame",
                                tint = if (frames.size > 1) Color(0xFFF87171) else Color(0xFF475569),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(onClick = onAddFrame, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Frame",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "+ Clip Tag",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF38BDF8),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF1E293B))
                                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(7.dp))
                                    .clickable(onClick = onOpenTagDialog)
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                            frameTags.forEach { tag ->
                                val isActiveRange = currentFrameIndex in tag.fromFrame..tag.toFrame
                                val isLoopLocked = tag.id == activeLoopTagId
                                val tagColor = Color(tag.colorHex.toInt())
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            when {
                                                isLoopLocked -> tagColor.copy(alpha = 0.36f)
                                                isActiveRange -> tagColor.copy(alpha = 0.18f)
                                                else -> Color(0xFF111827)
                                            }
                                        )
                                        .border(
                                            width = if (isLoopLocked) 1.5.dp else 1.dp,
                                            color = if (isLoopLocked || isActiveRange) tagColor else Color(0xFF334155),
                                            shape = RoundedCornerShape(7.dp)
                                        )
                                        .clickable { onSelectFrameTag(tag) }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = (if (isLoopLocked) "↻ " else "") + "${tag.name} (${tag.fromFrame + 1}–${tag.toFrame + 1})",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isLoopLocked || isActiveRange) Color.White else tagColor
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Delete Clip Tag",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clickable { onDeleteFrameTag(tag.id) }
                                    )
                                }
                            }
                        }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(bottom = 4.dp)
                    ) {
                        itemsIndexed(frames) { index, _ ->
                            val selected = index == currentFrameIndex
                            val thumbBmp = frameThumbnails.getOrNull(index)
                            val thumbImage = remember(thumbBmp, revisionTick) {
                                thumbBmp?.asImageBitmap()
                            }
                            val matchingTag = frameTags.firstOrNull { index in it.fromFrame..it.toFrame }
                            val tagBorderColor = matchingTag?.let { Color(it.colorHex.toInt()) }

                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF111827))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) Color(0xFF38BDF8) else (tagBorderColor?.copy(alpha = 0.7f) ?: Color(0xFF334155)),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectFrame(index) }
                            ) {
                                if (thumbImage != null) {
                                    Image(
                                        bitmap = thumbImage,
                                        contentDescription = "Frame ${index + 1}",
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(4.dp)
                                    )
                                }
                                Text(
                                    text = "F${index + 1}",
                                    color = if (selected) Color(0xFF38BDF8) else Color(0xFFCBD5E1),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .background(Color(0xCC020617), RoundedCornerShape(topStart = 6.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}
