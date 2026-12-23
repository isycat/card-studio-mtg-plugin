package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.text.MarkupToken
import com.isycat.cardstudio.kit.ui.ControlIconSize
import com.isycat.cardstudio.kit.ui.FieldIcon
import com.isycat.cardstudio.kit.ui.FieldIconImage
import com.isycat.cardstudio.kit.ui.TokenIcons
import com.isycat.cardstudio.mtg.model.CostWords
import com.isycat.cardstudio.mtg.model.ManaSymbol
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.render.CardText
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

/**
 * The icons the editor's text fields show symbols as: each symbol's own picture, as the card prints it ([of] an asset
 * pack), drawn once at a size fit for any field and kept. A symbol whose picture is missing shows as the text it is.
 */
@Immutable
class FieldIcons(private val picture: (ManaSymbol) -> FieldIcon?) : TokenIcons {
    private class Drawn(val icon: FieldIcon?)

    private val drawn = ConcurrentMap<String, Drawn>()

    override fun resolve(token: MarkupToken): FieldIcon? = CostWords.symbolOf(token)?.let(::symbol)

    /** [symbol]'s picture. */
    fun symbol(symbol: ManaSymbol): FieldIcon? = drawn.getOrPut(symbol.file) { Drawn(picture(symbol)) }.icon

    companion object {
        /** The symbols as [pack] has them. */
        fun of(pack: AssetPack): FieldIcons = FieldIcons { symbol -> draw(pack, symbol) }

        /** A plain grey disc for every symbol: what the fields show without any pictures, as in tests. */
        val DISCS: FieldIcons by lazy {
            val surface = Surface.makeRasterN32Premul(ICON_PX, ICON_PX)
            surface.canvas.drawCircle(ICON_PX / 2f, ICON_PX / 2f, ICON_PX / 2f, Paint().apply { color = DISC_GREY })
            val disc = FieldIcon(surface.makeImageSnapshot().toComposeImageBitmap(), tinted = false)
            FieldIcons { disc }
        }

        private fun draw(pack: AssetPack, symbol: ManaSymbol): FieldIcon? {
            val svg = pack.svg("${CardText.SYMBOLS}${symbol.file}.svg") ?: return null
            if (svg.width <= 0f || svg.height <= 0f) return null
            val width = (ICON_PX * svg.width / svg.height).roundToInt().coerceAtLeast(1)
            val surface = Surface.makeRasterN32Premul(width, ICON_PX)
            svg.draw(surface.canvas, 0f, 0f, width.toFloat(), ICON_PX.toFloat())
            return FieldIcon(surface.makeImageSnapshot().toComposeImageBitmap(), tinted = false)
        }

        private const val ICON_PX = 64
        private const val DISC_GREY = 0xFFCAC5BE.toInt()
    }
}

/** A symbol as a small icon, for pickers and lists. */
@Composable
fun SymbolIcon(symbol: ManaSymbol, icons: FieldIcons, size: Dp = ControlIconSize, modifier: Modifier = Modifier) {
    FieldIconImage(icons.symbol(symbol) ?: return, size, modifier)
}
