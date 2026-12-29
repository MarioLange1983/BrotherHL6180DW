package dev.mariolange.brotherhl6180dw.ipp

import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PaperTray
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.TonerDensity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class IppEncoderTest {

    @Test
    fun writeMinimalProbeRequest_producesValid10ByteIppFrame() {
        val out = ByteArrayOutputStream()
        IppEncoder.writeMinimalProbeRequest(out)

        assertArrayEquals(
            byteArrayOf(
                0x01, 0x01,             // IPP 1.1
                0x00, 0x0B,             // Get-Printer-Attributes
                0x00, 0x00, 0x00, 0x01, // Request ID 1
                0x01,                   // Operation Attributes Tag
                0x03                    // End of Attributes Tag
            ),
            out.toByteArray()
        )
    }

    @Test
    fun writeIntegerAndResolutionAttributes_encodeBigEndianValuesCorrectly() {
        val intOut = ByteArrayOutputStream()
        IppEncoder.writeIntegerAttribute(intOut, "copies", 3)
        val intBytes = intOut.toByteArray()
        assertEquals(0x21.toByte(), intBytes[0])
        assertEquals(0x00.toByte(), intBytes[1])
        assertEquals(0x06.toByte(), intBytes[2]) // "copies".length
        assertEquals(3, intBytes.last().toInt())

        val resOut = ByteArrayOutputStream()
        IppEncoder.writeResolutionAttribute(resOut, "printer-resolution", 600, 600)
        val resBytes = resOut.toByteArray()
        assertEquals(0x32.toByte(), resBytes[0])
        // Last 9 bytes: 600 (0x00000258), 600 (0x00000258), unit DPI (0x03)
        val valueStart = resBytes.size - 9
        assertArrayEquals(
            byteArrayOf(0x00, 0x00, 0x02, 0x58, 0x00, 0x00, 0x02, 0x58, 0x03),
            resBytes.copyOfRange(valueStart, resBytes.size)
        )
    }

    @Test
    fun writePrintJobHeader_includesConfiguredAttributesAndEndsWithDelimiter() {
        val out = ByteArrayOutputStream()
        val attributes = IppPrintJobAttributes(
            copies = 2,
            duplex = DuplexMode.LONG_EDGE,
            mediaPwgName = "iso_a4_210x297mm",
            tray = PaperTray.TRAY_2,
            quality = PrintQuality.HIGH_1200,
            density = TonerDensity.LIGHT
        )

        IppEncoder.writePrintJobHeader(
            os = out,
            printerUri = "ipp://192.168.10.160/ipp",
            jobName = "Invoice.pdf",
            attributes = attributes
        )

        val bytes = out.toByteArray()
        val asciiView = String(bytes, StandardCharsets.ISO_8859_1)

        // Header: IPP 1.1, Print-Job (0x0002)
        assertEquals(0x01.toByte(), bytes[0])
        assertEquals(0x01.toByte(), bytes[1])
        assertEquals(0x00.toByte(), bytes[2])
        assertEquals(0x02.toByte(), bytes[3])
        // Ends with End-of-Attributes tag (0x03)
        assertEquals(0x03.toByte(), bytes.last())

        assertTrue(asciiView.contains("printer-uri"))
        assertTrue(asciiView.contains("ipp://192.168.10.160/ipp"))
        assertTrue(asciiView.contains("Invoice.pdf"))
        assertTrue(asciiView.contains("copies"))
        assertTrue(asciiView.contains("two-sided-long-edge"))
        assertTrue(asciiView.contains("tray-2"))
        assertTrue(asciiView.contains("printer-resolution"))
        assertTrue(asciiView.contains("print-darkness"))
        assertTrue(asciiView.contains("toner-save-mode"))
    }
}
