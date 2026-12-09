package com.akira.island.island

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Фирменный красный Nothing. */
internal val NothingRed = Color(0xFFD71921)

/**
 * Батарейка в стиле Nothing: белый контур, белая заливка по уровню заряда,
 * красная молния по центру. При зарядке край заливки колышется волной.
 */
@Composable
fun NothingBattery(level: Int, charging: Boolean, modifier: Modifier = Modifier) {
    val time = rememberFxClock(charging)
    Canvas(modifier) {
        val white = Color.White
        val h = size.height
        val stroke = 1.3.dp.toPx()
        val nub = h * 0.16f
        val bodyW = size.width - nub - 1.5.dp.toPx()
        val r = h * 0.3f

        // Контур и «носик»
        drawRoundRect(
            white,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(bodyW - stroke, h - stroke),
            cornerRadius = CornerRadius(r),
            style = Stroke(stroke),
        )
        drawRoundRect(
            white.copy(alpha = 0.7f),
            topLeft = Offset(bodyW + 1.5.dp.toPx(), h * 0.3f),
            size = Size(nub, h * 0.4f),
            cornerRadius = CornerRadius(nub / 2),
        )

        // Заливка с волнистым краем (волна только при зарядке)
        val inset = stroke * 2f
        val innerLeft = inset
        val innerTop = inset
        val innerW = bodyW - inset * 2f
        val innerH = h - inset * 2f
        val frac = level.coerceIn(0, 100) / 100f
        val edge = innerLeft + innerW * frac
        val amp = if (charging && frac > 0.02f && frac < 0.98f) innerH * 0.18f else 0f
        val phase = (time.value % 1400L) / 1400f * 2f * PI.toFloat()

        val fill = Path().apply {
            moveTo(innerLeft, innerTop)
            val steps = 14
            for (i in 0..steps) {
                val k = i / steps.toFloat()
                lineTo(edge + amp * sin(phase + k * 2f * PI.toFloat()), innerTop + innerH * k)
            }
            lineTo(innerLeft, innerTop + innerH)
            close()
        }
        val clip = Path().apply {
            addRoundRect(
                RoundRect(innerLeft, innerTop, innerLeft + innerW, innerTop + innerH, CornerRadius(r * 0.6f))
            )
        }
        clipPath(clip) { drawPath(fill, white) }

        // Красная молния по центру корпуса
        val boltH = h * 0.78f
        val boltW = boltH * 0.62f
        val boltLeft = bodyW / 2f - boltW / 2f
        val boltTop = h / 2f - boltH / 2f
        val bolt = Path().apply {
            moveTo(boltLeft + boltW * 0.62f, boltTop)
            lineTo(boltLeft + boltW * 0.05f, boltTop + boltH * 0.56f)
            lineTo(boltLeft + boltW * 0.46f, boltTop + boltH * 0.56f)
            lineTo(boltLeft + boltW * 0.36f, boltTop + boltH)
            lineTo(boltLeft + boltW * 0.95f, boltTop + boltH * 0.40f)
            lineTo(boltLeft + boltW * 0.54f, boltTop + boltH * 0.40f)
            close()
        }
        drawPath(bolt, NothingRed)
    }
}
