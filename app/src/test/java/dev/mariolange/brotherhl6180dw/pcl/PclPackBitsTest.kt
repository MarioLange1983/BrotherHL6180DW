package dev.mariolange.brotherhl6180dw.pcl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class PclPackBitsTest {

    @Test
    fun encodePackBits_handlesEmptyInput() {
        val dest = ByteArray(16)
        assertEquals(0, PclConverter.encodePackBits(ByteArray(0), 0, dest))
    }

    @Test
    fun encodePackBits_compressesRepeatedRunsEffectively() {
        val input = ByteArray(200) { 0xFF.toByte() }
        val dest = ByteArray(input.size + 16)

        val encodedLen = PclConverter.encodePackBits(input, input.size, dest)
        // 200 identical bytes = 128-byte run (2B) + 72-byte run (2B) = 4 bytes!
        assertEquals(4, encodedLen)
        assertArrayEquals(input, decodePackBits(dest, encodedLen))
    }

    @Test
    fun encodePackBits_roundTripsMixedLiteralsAndRepeats() {
        val input = byteArrayOf(
            0x01, 0x02, 0x03, 0x04,
            0xAA.toByte(), 0xAA.toByte(), 0xAA.toByte(), 0xAA.toByte(), 0xAA.toByte(),
            0x10, 0x20,
            0x00, 0x00,
            0x7F
        )
        val dest = ByteArray(input.size * 2)

        val encodedLen = PclConverter.encodePackBits(input, input.size, dest)
        assertTrue(encodedLen <= input.size)
        assertArrayEquals(input, decodePackBits(dest, encodedLen))
    }

    @Test
    fun encodePackBits_roundTripsLongNonRepeatingSequenceOver128Bytes() {
        val input = ByteArray(300) { (it % 251).toByte() }
        val dest = ByteArray(input.size + 16)

        val encodedLen = PclConverter.encodePackBits(input, input.size, dest)
        assertArrayEquals(input, decodePackBits(dest, encodedLen))
    }

    /** Reference RFC/TIFF PackBits decoder for verifying lossless PCL Mode 2 round-trips. */
    private fun decodePackBits(encoded: ByteArray, length: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < length) {
            val control = encoded[i++].toInt() // signed byte -128..127
            when {
                control in 0..127 -> {
                    val count = control + 1
                    out.write(encoded, i, count)
                    i += count
                }
                control in -127..-1 -> {
                    val count = 1 - control
                    val value = encoded[i++]
                    repeat(count) { out.write(value.toInt() and 0xFF) }
                }
                // -128 is a no-op
            }
        }
        return out.toByteArray()
    }
}
