package com.isycat.cardstudio.mtg.module

import com.isycat.cardstudio.modules.entry.openModule
import com.isycat.cardstudio.mtg.plugin.MagicModule

/** What a page runs as it loads the module's script. */
fun main() = openModule { MagicModule() }
