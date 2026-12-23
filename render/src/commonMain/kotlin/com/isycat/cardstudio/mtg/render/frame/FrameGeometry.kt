package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.Fonts
import org.jetbrains.skia.Color

/**
 * Where a normal card's text and pictures sit on a frame family, and how its name, type line and power/toughness are
 * set: the modern frame's ([MODERN]), the 2003 frame's ([EIGHTH]), the 1997 frame's ([SEVENTH]) or the 1993 frame's
 * ([ORIGINAL]). The older frames set their flavour text under a gap rather than a bar ([flavorBar]), and the 1997 and
 * 1993 frames print their bars' text on the frame in white or grey with a shadow ([barText], [shadow]).
 */
class FrameGeometry(
    val art: Box,
    val name: Box,
    val nameSize: Float,
    val cost: Box,
    val costSize: Float,
    val type: Box,
    val typeSize: Float,
    val rules: Box,
    val rulesSize: Float,
    val pt: Box,
    val ptSize: Float,
    val setSymbol: Box,
    val watermark: Box,
    val titleFont: String,
    val ptFont: String,
    val flavorBar: Boolean,
    val typeFont: String = titleFont,
    /** The colour of the name, type line and power/toughness, where the card's face doesn't say otherwise. */
    val barText: Int = Color.BLACK,
    val shadow: TextBox.Shadow? = null,
) {
    companion object {
        val MODERN = FrameGeometry(
            art = M15Layout.ART,
            name = M15Layout.NAME,
            nameSize = M15Layout.NAME_SIZE,
            cost = M15Layout.COST,
            costSize = M15Layout.COST_SIZE,
            type = M15Layout.TYPE,
            typeSize = M15Layout.TYPE_SIZE,
            rules = M15Layout.RULES,
            rulesSize = M15Layout.RULES_SIZE,
            pt = M15Layout.PT,
            ptSize = M15Layout.PT_SIZE,
            setSymbol = M15Layout.SET_SYMBOL,
            watermark = M15Layout.WATERMARK,
            titleFont = Fonts.BELEREN,
            ptFont = Fonts.BELEREN_SMALL_CAPS,
            flavorBar = true,
        )

        val EIGHTH = FrameGeometry(
            art = EighthLayout.ART,
            name = EighthLayout.NAME,
            nameSize = EighthLayout.NAME_SIZE,
            cost = EighthLayout.COST,
            costSize = EighthLayout.COST_SIZE,
            type = EighthLayout.TYPE,
            typeSize = EighthLayout.TYPE_SIZE,
            rules = EighthLayout.RULES,
            rulesSize = EighthLayout.RULES_SIZE,
            pt = EighthLayout.PT,
            ptSize = EighthLayout.PT_SIZE,
            setSymbol = EighthLayout.SET_SYMBOL,
            watermark = EighthLayout.WATERMARK,
            titleFont = Fonts.MATRIX_BOLD,
            ptFont = Fonts.MATRIX_SMALL_CAPS,
            flavorBar = false,
        )

        val SEVENTH = FrameGeometry(
            art = SeventhLayout.ART,
            name = SeventhLayout.NAME,
            nameSize = SeventhLayout.NAME_SIZE,
            cost = SeventhLayout.COST,
            costSize = SeventhLayout.COST_SIZE,
            type = SeventhLayout.TYPE,
            typeSize = SeventhLayout.TYPE_SIZE,
            rules = SeventhLayout.RULES,
            rulesSize = SeventhLayout.RULES_SIZE,
            pt = SeventhLayout.PT,
            ptSize = SeventhLayout.PT_SIZE,
            setSymbol = SeventhLayout.SET_SYMBOL,
            watermark = SeventhLayout.WATERMARK,
            titleFont = Fonts.GOUDY_MEDIEVAL,
            ptFont = Fonts.PLANTIN,
            flavorBar = false,
            typeFont = Fonts.PLANTIN,
            barText = Color.WHITE,
            shadow = SeventhLayout.SHADOW,
        )

        val ORIGINAL = FrameGeometry(
            art = OriginalLayout.ART,
            name = OriginalLayout.NAME,
            nameSize = OriginalLayout.NAME_SIZE,
            cost = OriginalLayout.COST,
            costSize = OriginalLayout.COST_SIZE,
            type = OriginalLayout.TYPE,
            typeSize = OriginalLayout.TYPE_SIZE,
            rules = OriginalLayout.RULES,
            rulesSize = OriginalLayout.RULES_SIZE,
            pt = OriginalLayout.PT,
            ptSize = OriginalLayout.PT_SIZE,
            setSymbol = OriginalLayout.SET_SYMBOL,
            watermark = OriginalLayout.WATERMARK,
            titleFont = Fonts.GOUDY_MEDIEVAL,
            ptFont = Fonts.PLANTIN,
            flavorBar = false,
            typeFont = Fonts.PLANTIN,
            barText = OriginalLayout.TEXT,
            shadow = OriginalLayout.SHADOW,
        )
    }
}
