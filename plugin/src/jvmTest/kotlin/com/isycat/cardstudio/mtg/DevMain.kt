package com.isycat.cardstudio.mtg

import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.kit.dev.runInStandIn
import com.isycat.cardstudio.mtg.plugin.MtgGenerator

/**
 * `gradlew :plugin:run`: the card editor in a window of its own, inside a stand-in for cardSTUDIO, keeping its settings
 * where the app would (`~/.cardstudio/plugins/<id>`).
 */
fun main() = runInStandIn { GeneratorMicroApp(MtgGenerator()) }
