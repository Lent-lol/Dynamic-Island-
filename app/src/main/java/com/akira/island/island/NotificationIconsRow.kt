package com.akira.island.island

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.service.ActiveNotificationIcons

/** Значки висящих уведомлений белыми силуэтами, как в строке состояния; не поместившиеся — счётчиком «+N». */
@Composable
fun NotificationIconsRow(modifier: Modifier = Modifier, maxIcons: Int = 3, iconSize: Dp = 13.dp) {
    val entries by ActiveNotificationIcons.entries.collectAsState()
    if (entries.isEmpty()) return
    val shown = entries.take(maxIcons)
    val extra = entries.size - shown.size
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { entry ->
            val bitmap = entry.icon
            if (bitmap != null) {
                Image(bitmap, null, Modifier.size(iconSize), colorFilter = ColorFilter.tint(Color.White))
            } else {
                // Значок не загрузился — хотя бы точка, чтобы было видно, что уведомление есть
                Box(Modifier.size(iconSize * 0.5f).clip(CircleShape).background(Color.White))
            }
        }
        if (extra > 0) Text("+$extra", color = Color.White, fontSize = 10.sp, style = Digits, maxLines = 1)
    }
}
