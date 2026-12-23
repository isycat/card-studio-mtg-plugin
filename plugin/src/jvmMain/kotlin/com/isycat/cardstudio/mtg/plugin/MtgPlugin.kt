package com.isycat.cardstudio.mtg.plugin

import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.plugin.MicroApp
import com.isycat.cardstudio.plugin.Plugin

/** The MTG plugin, named in `META-INF/services/com.isycat.cardstudio.plugin.Plugin`: one tab, the card editor. */
class MtgPlugin : Plugin {
    override val name = "MTG cards"
    override val version = VERSION
    override val microApps: List<MicroApp> = listOf(GeneratorMicroApp(MtgGenerator()))

    companion object {
        const val VERSION = "0.2"
    }
}
