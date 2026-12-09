package com.akira.island.island

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Полоса прогресса плеера в стиле Nothing: прошедшая часть красная и слегка волнистая
 * (волна бежит, пока играет музыка), оставшаяся белая и прямая, на границе короткая красная засечка.
 * [timeMs] == null — полоса стоит на месте (пауза или «Уменьшить эффекты»).
 */
internal fun DrawScope.drawNothingSeek(shown: Float, enabled: Boolean, dragging: Boolean, timeMs: Long?) {
    val w = size.width
    val cy = size.height / 2f
    val stroke = (if (dragging) 4.dp else 3.dp).toPx()
    val x = w * shown
    val a = if (enabled) 1f else 0.6f

    // Оставшаяся часть: белая прямая линия
    if (x < w) {
        drawLine(Color.White.copy(alpha = a), Offset(x, cy), Offset(w, cy), strokeWidth = stroke, cap = StrokeCap.Round)
    }

    // Прошедшая часть: красная волна, у границы затухает до прямой
    if (x > 0f) {
        val amp = if (timeMs != null) 2.5.dp.toPx() else 0f
        val waveLen = 22.dp.toPx()
        val fade = 14.dp.toPx()
        val step = 3.dp.toPx()
        val phase = if (timeMs != null) (timeMs % 1600L) / 1600f * 2f * PI.toFloat() else 0f
        val path = Path()
        var px = 0f
        path.moveTo(0f, cy)
        while (px < x) {
            px = min(px + step, x)
            val envelope = ((x - px) / fade).coerceIn(0f, 1f)
            path.lineTo(px, cy + amp * envelope * sin(px / waveLen * 2f * PI.toFloat() - phase))
        }
        drawPath(
            path, NothingRed.copy(alpha = a),
            style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Красная засечка на границе
        val tick = 6.dp.toPx()
        drawLine(NothingRed.copy(alpha = a), Offset(x, cy - tick), Offset(x, cy + tick),
            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}
