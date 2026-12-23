@file:Suppress("MagicNumber") // The places of each format's size in its header, as its specification gives them.

package com.isycat.cardstudio.mtg.model.importers

/** The width and height in the header of a PNG, JPEG, GIF or BMP picture (the kinds Java reads), or null. */
internal fun pictureHeaderSize(bytes: ByteArray): Pair<Int, Int>? = when {
    bytes.startsWith(PNG) -> (bytes.intAt(16) to bytes.intAt(20)).takeIf { bytes.size >= 24 }
    bytes.startsWith(JPEG) -> jpegSize(bytes)
    bytes.startsWith(GIF87) || bytes.startsWith(GIF89) -> (bytes.shortLe(6) to bytes.shortLe(8)).takeIf { bytes.size >= 10 }
    bytes.startsWith(BMP) && bytes.size >= 26 -> bytes.intLe(18) to kotlin.math.abs(bytes.intLe(22))
    else -> null
}?.takeIf { (w, h) -> w > 0 && h > 0 }

// A JPEG's size is in its start-of-frame segment, after any others.
private fun jpegSize(bytes: ByteArray): Pair<Int, Int>? {
    var at = 2
    while (at + 9 < bytes.size) {
        if (bytes.byte(at) != 0xFF) return null
        val marker = bytes.byte(at + 1)
        when {
            marker == 0xFF -> at++
            marker == 0xD8 || marker == 0x01 || marker in 0xD0..0xD7 -> at += 2
            marker in START_OF_FRAME -> return bytes.shortBe(at + 7) to bytes.shortBe(at + 5)
            else -> at += 2 + bytes.shortBe(at + 2)
        }
    }
    return null
}

private val PNG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A)
private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
private val GIF87 = "GIF87a".encodeToByteArray()
private val GIF89 = "GIF89a".encodeToByteArray()
private val BMP = "BM".encodeToByteArray()

// Start of frame, for each kind of JPEG coding (the markers between that aren't frames left out).
private val START_OF_FRAME = (0xC0..0xCF).toSet() - setOf(0xC4, 0xC8, 0xCC)

private fun ByteArray.startsWith(prefix: ByteArray) = size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

private fun ByteArray.byte(at: Int) = this[at].toInt() and 0xFF

private fun ByteArray.shortBe(at: Int) = (byte(at) shl 8) or byte(at + 1)

private fun ByteArray.shortLe(at: Int) = byte(at) or (byte(at + 1) shl 8)

private fun ByteArray.intAt(at: Int) = (shortBe(at) shl 16) or shortBe(at + 2)

private fun ByteArray.intLe(at: Int) = shortLe(at) or (shortLe(at + 2) shl 16)
