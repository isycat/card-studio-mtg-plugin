package com.isycat.cardstudio.mtg.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The tab's icon: the five colours as five dots in a ring, in Material's 24dp grid so it sits among the rail's Material
 * icons. One colour (tinted by the rail like the others).
 */
val ColorWheel: ImageVector by lazy {
    ImageVector.Builder(name = "ColorWheel", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            repeat(DOTS) { i ->
                val angle = 2 * PI * i / DOTS
                val x = (CENTRE + RING * sin(angle)).toFloat()
                val y = (CENTRE - RING * cos(angle)).toFloat()
                moveTo(x, y - DOT)
                arcTo(DOT, DOT, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = x, y1 = y + DOT)
                arcTo(DOT, DOT, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = x, y1 = y - DOT)
                close()
            }
        }
    }.build()
}

private const val DOTS = 5
private const val CENTRE = 12.0
private const val RING = 7.4
private const val DOT = 2.8f
