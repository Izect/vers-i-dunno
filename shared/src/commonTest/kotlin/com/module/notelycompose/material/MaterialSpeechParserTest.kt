package com.module.notelycompose.material

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MaterialSpeechParserTest {

    @Test
    fun testParseMaterialSpeechFull() {
        val speech = "Aluminum length 10 width 5 height 2 thickness 0.5"
        val item = MaterialSpeechParser.parse(speech)

        assertNotNull(item)
        assertEquals("Aluminum", item.materialName)
        assertEquals(10f, item.length)
        assertEquals(5f, item.width)
        assertEquals(2f, item.height)
        assertEquals(0.5f, item.thickness)
        assertEquals(100f, item.volume)
    }

    @Test
    fun testParseMaterialWithThicknessOnly() {
        val speech = "Plywood length 8 width 4 thickness 0.75"
        val item = MaterialSpeechParser.parse(speech)

        assertNotNull(item)
        assertEquals("Plywood", item.materialName)
        assertEquals(8f, item.length)
        assertEquals(4f, item.width)
        assertEquals(0.75f, item.thickness)
        assertEquals(24f, item.volume)
    }

    @Test
    fun testParseMaterialWithHeightOnly() {
        val speech = "Concrete length 12 width 6 height 4"
        val item = MaterialSpeechParser.parse(speech)

        assertNotNull(item)
        assertEquals("Concrete", item.materialName)
        assertEquals(12f, item.length)
        assertEquals(6f, item.width)
        assertEquals(4f, item.height)
        assertEquals(288f, item.volume)
    }

    @Test
    fun testParseMaterialWithNumberWords() {
        val speech = "Steel length ten width five height two thickness zero point five"
        val item = MaterialSpeechParser.parse(speech)

        assertNotNull(item)
        assertEquals("Steel", item.materialName)
        assertEquals(10f, item.length)
        assertEquals(5f, item.width)
        assertEquals(2f, item.height)
        assertEquals(0.5f, item.thickness)
    }

    @Test
    fun testParseMaterialWithByFormat() {
        val speech = "Oak 10 by 5 by 2"
        val item = MaterialSpeechParser.parse(speech)

        assertNotNull(item)
        assertEquals("Oak", item.materialName)
        assertEquals(10f, item.length)
        assertEquals(5f, item.width)
        assertEquals(2f, item.height)
    }

    @Test
    fun testRejectNonMaterialSpeech() {
        val randomSpeech = "Hello how are you doing today"
        assertNull(MaterialSpeechParser.parse(randomSpeech))
    }

    @Test
    fun testRejectMissingMaterial() {
        val speech = "length 10 width 5 height 2"
        assertNull(MaterialSpeechParser.parse(speech))
    }

    @Test
    fun testParseMaterialWithZeroWidth() {
        val speech = "Wood length 16 height 17 thickness 5.5"
        val item = MaterialSpeechParser.parse(speech)

        assertNotNull(item)
        assertEquals("Wood", item.materialName)
        assertEquals(16f, item.length)
        assertEquals(0f, item.width)
        assertEquals(17f, item.height)
        assertEquals(5.5f, item.thickness)
    }

    @Test
    fun testParsePartialSpeechProgressive() {
        val partial1 = MaterialSpeechParser.parsePartial("wood")
        assertEquals("Wood", partial1.materialName)
        assertNull(partial1.length)

        val partial2 = MaterialSpeechParser.parsePartial("wood length 12")
        assertEquals("Wood", partial2.materialName)
        assertEquals(12f, partial2.length)
        assertNull(partial2.width)

        val partial3 = MaterialSpeechParser.parsePartial("wood length 12 width 13")
        assertEquals("Wood", partial3.materialName)
        assertEquals(12f, partial3.length)
        assertEquals(13f, partial3.width)
        assertNull(partial3.height)

        val partial4 = MaterialSpeechParser.parsePartial("wood length 12 width 13 height 14 thickness 2.5")
        assertEquals("Wood", partial4.materialName)
        assertEquals(12f, partial4.length)
        assertEquals(13f, partial4.width)
        assertEquals(14f, partial4.height)
        assertEquals(2.5f, partial4.thickness)
    }

    @Test
    fun testFormatDimension() {
        assertEquals("12", MaterialSpeechParser.formatDimension(12.0f))
        assertEquals("2.5", MaterialSpeechParser.formatDimension(2.5f))
        assertEquals("", MaterialSpeechParser.formatDimension(0f))
        assertEquals("", MaterialSpeechParser.formatDimension(null))
    }

    @Test
    fun testFormattedStringOutput() {
        val item = MaterialItem(
            materialName = "Aluminum",
            length = 10f,
            width = 5f,
            height = 2f,
            thickness = 0.5f
        )
        val formatted = item.toFormattedString()
        assertTrue(formatted.contains("Material: Aluminum"))
        assertTrue(formatted.contains("Length: 10.0"))
        assertTrue(formatted.contains("Width: 5.0"))
        assertTrue(formatted.contains("Height: 2.0"))
        assertTrue(formatted.contains("Thickness: 0.5"))
        assertTrue(formatted.contains("Volume: 100.0"))
    }
}
