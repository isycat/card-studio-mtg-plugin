package com.isycat.cardstudio.mtg.ui

import com.isycat.cardstudio.kit.ui.PartMap
import com.isycat.cardstudio.kit.ui.PicturePanelKeys

/** Where each part of the card is edited, as the kit's [com.isycat.cardstudio.kit.ui.PartFields] looks it up. */
object Parts : PartMap {
    /**
     * The part whose field edits [part] as the scene names it: the colour indicator is chosen with the frame's
     * colours, and a piece of a part (`rules:intro`, `loyalty:costs`) with the part. A picture and an adventure's
     * parts have fields of their own.
     */
    override fun fieldOf(part: String): String = when {
        part.startsWith("art:") || part.startsWith(ADVENTURE) -> part
        else -> when (val whole = part.substringBefore(':')) {
            "color-indicator" -> "frame"
            else -> whole
        }
    }

    /** An adventure's parts and fields are named `adventure:name`, `adventure:rules`… */
    const val ADVENTURE = "adventure:"

    /** Whether picking [field] focuses it; a picture's box is only scrolled to and outlined. */
    override fun focusesOnPick(field: String): Boolean = !WHOLE_ITEM.matches(field)

    private val WHOLE_ITEM = Regex("art:\\d+")

    /** The panel section [part] is edited in. */
    override fun sectionOf(part: String): String = when {
        part.startsWith("art:") -> Sections.ART
        part.startsWith(ADVENTURE) -> Sections.CARD
        else ->
            when (part) {
                "frame", "color-indicator" -> Sections.DESIGN
                "name", "cost", "type", "rules", "flavor", "pt", "loyalty" -> Sections.CARD
                "set", "info" -> Sections.INFO
                else -> Sections.MISC
            }
    }
}

/** The panels' sections, by id. */
object Sections {
    const val DESIGN = "design"
    const val ART = PicturePanelKeys.ARTWORK
    const val CARD = "card"
    const val INFO = "info"
    const val MISC = "misc"
}
