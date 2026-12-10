package com.akira.island.island

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import com.akira.island.core.IslandBus
import com.akira.island.data.SettingsRepo
import com.akira.island.service.StatusBarHider
import java.util.Date

/**
 * Капсула с точечными часами слева, на месте системных часов. Рисуется только пока Shizuku реально
 * скрыл системные часы ([StatusBarHider.hidden]), иначе часов было бы два или ни одного.
 * Положение и размер взяты со скриншота: отступ слева около 3% ширины экрана, длина около половины ширины.
 */
@Composable
fun BoxScope.StatusClockCapsule() {
    val hidden by StatusBarHider.hidden.collectAsState()
    val expanded by IslandBus.expanded.collectAsState()
    val s by SettingsRepo.state.collectAsState()
    val fade by animateFloatAsState(if (expanded) 0f else 1f, label = "statusClockFade")
    if (!hidden) return

    val context = LocalContext.current
    val now = rememberWallNow(1000)
    val time = DateFormat.getTimeFormat(context).format(Date(now))
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    Box(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = (screenWidthDp * 0.031f).dp, top = ISLAND_PAD_DP.dp)
            .width((screenWidthDp * 0.516f).dp)
            .height(s.heightDp.dp)
            .graphicsLayer { alpha = fade }
            .clip(RoundedCornerShape(50))
            .background(islandFill(s)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.padding(start = 18.dp)) { DotClockText(time, height = 16.dp) }
    }
}
