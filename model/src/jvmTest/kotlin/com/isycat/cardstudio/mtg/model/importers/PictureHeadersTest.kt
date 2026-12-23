package com.isycat.cardstudio.mtg.model.importers

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PictureHeadersTest {
    private fun picture(format: String, width: Int, height: Int): ByteArray {
        val type = if (format == "png") BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB
        return ByteArrayOutputStream().also { ImageIO.write(BufferedImage(width, height, type), format, it) }.toByteArray()
    }

    /** The browser reads an imported picture's size from its header, where the desktop reads the picture: the same sizes. */
    @Test
    fun `a picture's size is read from its header as Java reads it`() {
        for (format in listOf("png", "jpg", "gif", "bmp")) {
            val bytes = picture(format, 37, 23)
            assertEquals(37 to 23, pictureHeaderSize(bytes), format)
            assertEquals(pictureSize(bytes), pictureHeaderSize(bytes), format)
        }
        assertNull(pictureHeaderSize("RIFF0000WEBPVP8 ".encodeToByteArray()))
        assertNull(pictureHeaderSize(ByteArray(3)))
    }
}
