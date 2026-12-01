package com.spriteforge.studio.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StudioTopHeader(
    title: String,
    subtitle: String,
    onTitleClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = Color(0xFF0B1220),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (onTitleClick != null) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = actions
                )
            }
            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
        }
    }
}

@Composable
fun StudioHeaderAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Color(0xFFE2E8F0),
    highlighted: Boolean = false
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (highlighted) Color(0xFF0369A1).copy(alpha = 0.35f) else Color(0xFF131D31))
            .border(
                width = 1.dp,
                color = if (highlighted) Color(0xFF38BDF8).copy(alpha = 0.7f) else Color(0xFF1E293B),
                shape = RoundedCornerShape(9.dp)
            )
            .alpha(if (enabled) 1f else 0.38f)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) Color(0xFF38BDF8) else tint,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
fun StudioToastBanner(data: SnackbarData) {
    Surface(
        color = Color(0xEE0F172A),
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 4.dp,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        Text(
            text = data.visuals.message,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFE2E8F0),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
fun StudioModeBar(
    activeRoute: String,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF090F1D),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(11.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            ModeSegment(
                label = "Hub",
                icon = Icons.Default.Home,
                selected = activeRoute == StudioRoutes.HOME,
                onClick = { onSelectMode(StudioRoutes.HOME) },
                modifier = Modifier.weight(0.75f)
            )
            ModeSegment(
                label = "2D",
                icon = Icons.Default.Brush,
                selected = activeRoute == StudioRoutes.EDITOR_2D,
                onClick = { onSelectMode(StudioRoutes.EDITOR_2D) },
                modifier = Modifier.weight(0.7f)
            )
            ModeSegment(
                label = "3D",
                icon = Icons.Default.ViewInAr,
                selected = activeRoute == StudioRoutes.MODEL_3D,
                onClick = { onSelectMode(StudioRoutes.MODEL_3D) },
                modifier = Modifier.weight(0.7f)
            )
            ModeSegment(
                label = "Bake",
                icon = Icons.Default.CameraAlt,
                selected = activeRoute == StudioRoutes.BAKER_3D,
                onClick = { onSelectMode(StudioRoutes.BAKER_3D) },
                modifier = Modifier.weight(0.8f)
            )
            ModeSegment(
                label = "Map",
                icon = Icons.Default.GridOn,
                selected = activeRoute == StudioRoutes.TILEMAP,
                onClick = { onSelectMode(StudioRoutes.TILEMAP) },
                modifier = Modifier.weight(0.75f)
            )
            ModeSegment(
                label = "UI",
                icon = Icons.Default.Title,
                selected = activeRoute == StudioRoutes.UI_KIT,
                onClick = { onSelectMode(StudioRoutes.UI_KIT) },
                modifier = Modifier.weight(0.68f)
            )
        }
    }
}

@Composable
private fun ModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF0EA5E9) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF020617) else Color(0xFF94A3B8),
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = " $label",
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color(0xFF020617) else Color(0xFFCBD5E1),
            maxLines = 1
        )
    }
}

