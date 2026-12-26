package com.isycat.cardstudio.mtg.plugin

import com.isycat.editormodule.extension.EditorExtension
import com.isycat.editormodule.extension.EditorExtensionHost
import com.isycat.editormodule.extension.EditorModuleApi

/** The Magic card maker, for a program to add to its modules: it opens `.mtgcard` files ([cards]) in tabs. */
class MagicModule : EditorExtension {
    /** The card files, for the program to print as well. */
    val cards = MagicCards()

    override val id = MagicCards.ID
    override val name = "Magic cards"
    override val apiVersion = EditorModuleApi.VERSION

    override fun install(host: EditorExtensionHost) = host.files(cards)
}
