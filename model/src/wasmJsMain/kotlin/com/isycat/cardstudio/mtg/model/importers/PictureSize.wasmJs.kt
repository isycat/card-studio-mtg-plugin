package com.isycat.cardstudio.mtg.model.importers

internal actual fun pictureSize(bytes: ByteArray): Pair<Int, Int>? = pictureHeaderSize(bytes)
