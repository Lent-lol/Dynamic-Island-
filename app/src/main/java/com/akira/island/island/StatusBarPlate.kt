package com.akira.island.island

import android.media.AudioManager
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.IslandBus
import com.akira.island.data.IslandSettings
import com.akira.island.data.SettingsRepo
import com.akira.island.service.ActiveNotificationIcons
import com.akira.island.service.StatusBarHider
import com.akira.island.service.StatusIcons
import java.util.Date
import kotlinx.coroutines.flow.MutableStateFlow

/** Общее состояние строки состояния: вторая активность (будильник и т.п.), которая уезжает внутрь острова. */
object StatusPlateState {
    val busy = MutableStateFlow(false)
    val secondary = MutableStateFlow<Act?>(null)
}

/** Раньше рисовала отдельную плашку; теперь остров растягивается сам (см. [StatusBarCompact]). Оставлена пустой. */
@Composable
fun BoxScope.StatusBarPlate() {
}

/**
 * Режим «Строка состояния»: сам остров растянут на всю ширину экрана. В покое слева часы и значки
 * уведомлений, справа вторая активность (будильник и т.п.) и значки системы; над камерой ничего не рисуется.
 * Когда есть событие, оно показывается в центре, как раньше, а значки по бокам гаснут.
 */
@Composable
fun StatusBarCompact(act: Act, s: IslandSettings, wideWidth: Dp, belowStatusBar: Boolean) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.toFloat()
    val barWidth = screenWidth * (1f - 2 * 0.023f)
    val h = compactCapsuleHeight(act, s)
    val idle = act is Act.Idle
    val fade by animateFloatAsState(if (idle) 1f else 0f, label = "statusClusters")
    Box(Modifier.width(barWidth.dp).height(h), contentAlignment = Alignment.Center) {
        if (!idle) CompactContentBody(act, s, wideWidth, belowStatusBar)
        if (fade > 0.01f) StatusBarClusters(s, barWidth, h, fade)
    }
}

@Composable
private fun BoxScope.StatusBarClusters(s: IslandSettings, barWidth: Float, h: Dp, fade: Float) {
    val entries by ActiveNotificationIcons.entries.collectAsState()
    val battery by IslandBus.battery.collectAsState()
    val secondary by StatusPlateState.secondary.collectAsState()
    val context = LocalContext.current
    val now = rememberWallNow(1000)
    val time = DateFormat.getTimeFormat(context).format(Date(now))
    val startPad = 16f
    val clockHeight = 15f
    val gap = 10f

    // Сколько значков уведомлений помещается между часами и камерой
    val total = entries.size
    val available = barWidth / 2f - startPad - s.widthDp / 2f - 8f - dotClockWidthDp(time, clockHeight) - gap
    val shown = (3 downTo 0).firstOrNull { n -> n <= total && iconsWidthDp(n, total) <= available } ?: 0
    val showIcons = total > 0 && iconsWidthDp(shown, total) <= available

    Row(
        Modifier.align(Alignment.CenterStart).padding(start = startPad.dp).graphicsLayer { alpha = fade },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DotClockText(time, height = clockHeight.dp)
        if (showIcons) {
            Spacer(Modifier.width(gap.dp))
            NotificationIconsRow(maxIcons = shown)
        }
    }
    Row(
        Modifier.align(Alignment.CenterEnd).padding(end = startPad.dp).graphicsLayer { alpha = fade },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        secondary?.let { act -> BubbleContent(act, s, h * 0.8f) }
        SystemIconsRow(batteryLevel = battery.level, charging = battery.charging)
    }
}

/** Правая часть строки: звук, VPN, мобильная сеть, Wi-Fi и батарея — только то, что сейчас есть. */
@Composable
private fun SystemIconsRow(batteryLevel: Int, charging: Boolean) {
    val wifi by StatusIcons.wifiLevel.collectAsState()
    val cell by StatusIcons.cellLevel.collectAsState()
    val kind by StatusIcons.cellType.collectAsState()
    val vpn by StatusIcons.vpn.collectAsState()
    val ringer by StatusIcons.ringerMode.collectAsState()
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        when (ringer) {
            AudioManager.RINGER_MODE_SILENT -> Icon(Icons.Rounded.NotificationsOff, null, tint = Color.White, modifier = Modifier.size(14.dp))
            AudioManager.RINGER_MODE_VIBRATE -> Icon(Icons.Rounded.Vibration, null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        if (vpn) Icon(Icons.Rounded.VpnKey, null, tint = Color.White, modifier = Modifier.size(14.dp))
        if (cell >= 0) {
            if (kind.isNotEmpty()) Text(kind, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            CellBars(cell, Modifier.size(13.dp, 11.dp))
        }
        if (wifi >= 0) WifiGlyph(wifi, Modifier.size(15.dp, 11.dp))
        if (batteryLevel >= 0) NothingBattery(batteryLevel.coerceIn(0, 100), charging, Modifier.size(22.dp, 11.dp))
    }
}

/** Четыре столбика уровня сети: горящие белые, остальные приглушены. */
@Composable
private fun CellBars(level: Int, modifier: Modifier) {
    Canvas(modifier) {
        val barWidth = size.width / 5.5f
        for (i in 0 until 4) {
            val barHeight = size.height * (0.35f + 0.65f * i / 3f)
            drawRoundRect(
                color = if (i < level) Color.White else Color.White.copy(alpha = 0.3f),
                topLeft = Offset(i * barWidth * 1.5f, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 3f),
            )
        }
    }
}

/** Значок Wi-Fi: точка и три дуги, горят столько дуг, какой уровень сигнала. */
@Composable
private fun WifiGlyph(level: Int, modifier: Modifier) {
    Canvas(modifier) {
        val lit = when (level) {
            0 -> 0
            1 -> 1
            2 -> 2
            else -> 3
        }
        val stroke = size.height * 0.14f
        val cx = size.width / 2f
        val cy = size.height
        for (i in 1..3) {
            val r = size.height * (0.3f * i + 0.05f)
            drawArc(
                color = if (i <= lit) Color.White else Color.White.copy(alpha = 0.3f),
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(2 * r, 2 * r),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        drawCircle(Color.White, radius = size.height * 0.09f, center = Offset(cx, cy - size.height * 0.06f))
    }
}

/** Ширина ряда значков: n значков по 13dp с зазором 4dp и, если есть лишние, счётчик «+N». */
private fun iconsWidthDp(n: Int, total: Int): Float =
    (if (n > 0) 17f * n - 4f else 0f) + (if (total > n) (if (n > 0) 4f else 0f) + 16f else 0f)

/** Ширина точечных часов в dp: считается так же, как рисуется (сетка 5×7, зазор 1,5 колонки). */
private fun dotClockWidthDp(time: String, height: Float): Float {
    val core = Regex("""\d{1,2}[:.]\d{2}""").find(time) ?: return time.length * height * 0.6f
    var cols = 0f
    core.value.forEachIndexed { i, c ->
        if (i > 0) cols += 1.5f
        cols += if (c == ':' || c == '.') 1f else 5f
    }
    val rest = (time.substring(0, core.range.first) + " " + time.substring(core.range.last + 1)).trim()
    val suffix = if (rest.isEmpty()) 0f else 8f + rest.length * height * 0.23f
    return height / 7f * cols + suffix
}
