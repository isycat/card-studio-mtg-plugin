package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.M15Layout
import kotlin.test.Test
import kotlin.test.assertEquals

class M15LayoutTest {
    @Test
    fun `a wider set symbol ends further right, as printed cards set them`() {
        // Three printed sets' symbols: how wide each is, and where it ends.
        for ((width, right) in listOf(87f to 1850f, 116f to 1856f, 201f to 1864f)) {
            assertEquals(right, M15Layout.setSymbolRight(width), 3f)
        }
    }
}
