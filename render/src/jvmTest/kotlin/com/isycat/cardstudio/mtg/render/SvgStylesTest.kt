package com.isycat.cardstudio.mtg.render

import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals

class SvgStylesTest {
    private val sheet =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10"><defs><style>.a{fill:#ff0000;}.a,.b{fill-rule:evenodd;}""" +
            """/* a note */</style></defs><rect class="a b" style="opacity:1" width="10" height="10"/></svg>"""

    @Test
    fun `class styles move onto their elements, before the element's own`() {
        val inlined = SvgStyles.inline(sheet)
        assertEquals(true, """<rect style="fill:#ff0000;fill-rule:evenodd;opacity:1" width="10" height="10"/>""" in inlined, inlined)
    }

    @Test
    fun `a picture styled by its sheet draws in its colours`() {
        val image = requireNotNull(Svg.of(sheet.encodeToByteArray())?.toImage(10))
        val bitmap = Bitmap().apply { allocN32Pixels(image.width, image.height) }
        image.readPixels(bitmap)
        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(5, 5))
    }

    @Test
    fun `a picture without a sheet is left as it is`() {
        val plain = """<svg viewBox="0 0 1 1"><rect class="a" width="1" height="1"/></svg>"""
        assertEquals(plain, SvgStyles.inline(plain))
    }
}
