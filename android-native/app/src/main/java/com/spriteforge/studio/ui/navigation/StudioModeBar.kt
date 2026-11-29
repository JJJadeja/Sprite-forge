package com.spriteforge.studio.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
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
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFF0EA5E9) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF020617) else Color(0xFF94A3B8),
            modifier = Modifier.size(14.dp)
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
