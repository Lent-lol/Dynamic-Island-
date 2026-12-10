package com.akira.island.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Цифры 0-9 в сетке 5 на 7 точек: каждая строка — 5 бит, старший бит слева. */
private val DOT_GLYPHS = arrayOf(
    intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110), // 0
    intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110), // 1
    intArrayOf(0b01110, 0b10001, 0b00001, 0b00010, 0b00100, 0b01000, 0b11111), // 2
    intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110), // 3
    intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010), // 4
    intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110), // 5
    intArrayOf(0b00110, 0b01000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110), // 6
    intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000), // 7
    intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110), // 8
    intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00010, 0b01100), // 9
)

private fun isSeparator(c: Char) = c == ':' || c == '.'

/** Время (например «9:33») точечным шрифтом: горящие точки белые, погасшие едва заметны. */
@Composable
fun DotClock(text: String, modifier: Modifier = Modifier, height: Dp = 38.dp, color: Color = Color.White) {
    val chars = text.filter { isSeparator(it) || Character.digit(it, 10) >= 0 }
    val gapCols = 1.5f
    var cols = 0f
    chars.forEachIndexed { i, c ->
        if (i > 0) cols += gapCols
        cols += if (isSeparator(c)) 1f else 5f
    }
    Canvas(modifier.size(height / 7 * cols, height).semantics { contentDescription = text }) {
        val pitch = size.height / 7f
        val r = pitch * 0.42f
        val off = color.copy(alpha = 0.1f)
        var x = 0f
        chars.forEachIndexed { i, c ->
            if (i > 0) x += pitch * gapCols
            if (isSeparator(c)) {
                for (row in 0 until 7) {
                    val lit = row == 2 || row == 4
                    drawCircle(if (lit) color else off, r, Offset(x + pitch / 2f, pitch * (row + 0.5f)))
                }
                x += pitch
            } else {
                val glyph = DOT_GLYPHS[Character.digit(c, 10)]
                for (row in 0 until 7) for (col in 0 until 5) {
                    val lit = ((glyph[row] shr (4 - col)) and 1) == 1
                    drawCircle(if (lit) color else off, r, Offset(x + pitch * (col + 0.5f), pitch * (row + 0.5f)))
                }
                x += pitch * 5f
            }
        }
    }
}

/** Часы раскрытого острова: цифры точками, «AM/PM» и подобное — мелким текстом рядом. Нет времени в тексте — как раньше. */
@Composable
fun DotClockText(time: String, height: Dp = 38.dp) {
    val core = Regex("""\d{1,2}[:.]\d{2}""").find(time)
    if (core == null) {
        Text(clockText(time, 36.sp), color = Color.White, fontSize = 36.sp, style = Digits)
        return
    }
    val rest = (time.substring(0, core.range.first) + " " + time.substring(core.range.last + 1)).trim()
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Start) {
        DotClock(core.value, height = height)
        if (rest.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(rest, color = Color.White.copy(alpha = 0.6f), fontSize = (height.value * 0.37f).sp,
                modifier = Modifier.padding(bottom = 1.dp))
        }
    }
}
