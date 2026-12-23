package com.isycat.cardstudio.mtg.model.importers

/**
 * The width and height of the picture in [bytes], or null when it isn't one the platform reads: on the desktop, any Java
 * reads (PNG, JPEG, GIF, BMP); in the browser, the same kinds, from their headers.
 */
internal expect fun pictureSize(bytes: ByteArray): Pair<Int, Int>?
