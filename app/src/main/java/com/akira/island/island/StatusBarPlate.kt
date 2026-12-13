package com.akira.island.island

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akira.island.data.SettingsRepo
import com.akira.island.service.ActiveNotificationIcons
import com.akira.island.service.StatusBarHider
import java.util.Date
import kotlinx.coroutines.flow.MutableStateFlow

/** Общее состояние для плашки: занят ли остров событием (тогда он закрывает часть плашки). */
object StatusPlateState {
    val busy = MutableStateFlow(false)
}

/**
 * Режим «Строка состояния»: слева широкая плашка с точечными часами и значками уведомлений.
 * Плашка идёт от левого поля экрана до центра, а там над камерой стоит остров; камеру плашка не заслоняет
 * и ничего на ней не рисует. Пока остров занят событием, часы и значки под ним гаснут.
 * Работает только пока Shizuku реально скрыл системные часы и значки уведомлений.
 */
@Composable
fun BoxScope.StatusBarPlate() {
    val s by SettingsRepo.state.collectAsState()
    val barHidden by StatusBarHider.hidden.collectAsState()
    val busy by StatusPlateState.busy.collectAsState()
    val entries by ActiveNotificationIcons.entries.collectAsState()
    val fade by animateFloatAsState(if (busy) 0f else 1f, label = "statusPlateFade")
    if (!(barHidden && s.statusBarMode)) return

    val context = LocalContext.current
    val now = rememberWallNow(1000)
    val time = DateFormat.getTimeFormat(context).format(Date(now))
    val screenWidth = LocalConfiguration.current.screenWidthDp.toFloat()
    val margin = screenWidth * 0.023f
    val plateWidth = screenWidth / 2f - margin
    val startPad = 16f
    val clockHeight = 15f
    val gap = 10f

    // Сколько значков помещается между часами и островом, который стоит над камерой по центру
    val total = entries.size
    val available = plateWidth - startPad - s.widthDp / 2f - 8f - dotClockWidthDp(time, clockHeight) - gap
    val shown = (3 downTo 0).firstOrNull { n -> n <= total && iconsWidthDp(n, total) <= available } ?: 0
    val showIcons = total > 0 && iconsWidthDp(shown, total) <= available

    Box(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = margin.dp, top = ISLAND_PAD_DP.dp)
            .width(plateWidth.dp)
            .height(s.heightDp.dp)
            .clip(RoundedCornerShape(50))
            .background(islandFill(s)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(start = startPad.dp).graphicsLayer { alpha = fade },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DotClockText(time, height = clockHeight.dp)
            if (showIcons) {
                Spacer(Modifier.width(gap.dp))
                NotificationIconsRow(maxIcons = shown)
            }
        }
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
