package com.isycat.cardstudio.mtg.model.importers

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

internal actual fun pictureSize(bytes: ByteArray): Pair<Int, Int>? =
    runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()?.let { it.width to it.height }
