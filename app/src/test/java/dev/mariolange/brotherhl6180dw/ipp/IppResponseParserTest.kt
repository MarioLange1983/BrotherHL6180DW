package dev.mariolange.brotherhl6180dw.ipp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

class IppResponseParserTest {

    @Test
    fun parsePrinterAttributes_parsesFullBrotherResponseIncludingMultiValuedAttributes() {
        val response = buildIppResponse(statusCode = 0x0000) { out ->
            IppEncoder.writeStringAttribute(out, 0x41, "printer-make-and-model", "Brother HL-6180DW series")
            IppEncoder.writeStringAttribute(out, 0x42, "printer-name", "HL6180DW")
            IppEncoder.writeEnumAttribute(out, "printer-state", 3)
            IppEncoder.writeIntegerAttribute(out, "marker-levels", 82)
            IppEncoder.writeStringAttribute(out, 0x42, "marker-names", "Black Toner Cartridge")
            // Boolean attribute: printer-is-accepting-jobs = true
            out.write(0x22)
            writeNamedSingleByte(out, "printer-is-accepting-jobs", 1)
            IppEncoder.writeIntegerAttribute(out, "queued-job-count", 2)
            IppEncoder.writeIntegerAttribute(out, "pages-per-minute", 42)
            // Multi-valued resolutions (subsequent values have empty name "")
            IppEncoder.writeResolutionAttribute(out, "printer-resolution-supported", 300, 300)
            IppEncoder.writeResolutionAttribute(out, "", 600, 600)
            IppEncoder.writeResolutionAttribute(out, "", 1200, 1200)
            // Multi-valued trays
            IppEncoder.writeStringAttribute(out, 0x44, "media-source-supported", "tray-1")
            IppEncoder.writeStringAttribute(out, 0x44, "", "tray-2")
        }

        val info = IppResponseParser.parsePrinterAttributes(ByteArrayInputStream(response))
        assertNotNull(info)
        info!!
        assertEquals("Brother HL-6180DW series", info.makeAndModel)
        assertEquals("HL6180DW", info.printerName)
        assertEquals(PrinterState.IDLE, info.state)
        assertEquals(82, info.tonerLevel)
        assertEquals("Black Toner Cartridge", info.tonerName)
        assertTrue(info.acceptingJobs)
        assertEquals(2, info.queuedJobs)
        assertEquals(42, info.speedPpm)
        assertEquals(listOf("300dpi", "600dpi", "1200dpi"), info.supportedResolutions)
        assertEquals(listOf("tray-1", "tray-2"), info.supportedTrays)
    }

    @Test
    fun parsePrinterAttributes_acceptsNonZeroSuccessStatusAndIgnoresNegativeTonerSentinel() {
        // 0x0001 = successful-ok-ignored-or-substituted-attributes (RFC 8011)
        val response = buildIppResponse(statusCode = 0x0001) { out ->
            IppEncoder.writeStringAttribute(out, 0x41, "printer-make-and-model", "Brother HL-6180DW")
            IppEncoder.writeEnumAttribute(out, "printer-state", 4)
            // RFC 3805: -2 means unknown marker level
            IppEncoder.writeIntegerAttribute(out, "marker-levels", -2)
            out.write(0x22)
            writeNamedSingleByte(out, "printer-is-accepting-jobs", 0)
        }

        val info = IppResponseParser.parsePrinterAttributes(ByteArrayInputStream(response))
        assertNotNull(info)
        info!!
        assertEquals(PrinterState.PROCESSING, info.state)
        assertNull(info.tonerLevel)
        assertFalse(info.acceptingJobs)
    }

    @Test
    fun parsePrinterAttributes_returnsNullOnErrorStatusCode() {
        // 0x0400 = client-error-bad-request
        val response = buildIppResponse(statusCode = 0x0400) { out ->
            IppEncoder.writeStringAttribute(out, 0x41, "printer-make-and-model", "Ignored")
        }

        assertNull(IppResponseParser.parsePrinterAttributes(ByteArrayInputStream(response)))
    }

    @Test
    fun parsePrinterAttributes_handlesZeroAvailableFragmentedStream() {
        val response = buildIppResponse(statusCode = 0x0000) { out ->
            IppEncoder.writeStringAttribute(out, 0x41, "printer-make-and-model", "Brother HL-6180DW")
            IppEncoder.writeIntegerAttribute(out, "marker-levels", 55)
        }

        // Simulates a network InputStream whose available() always reports 0 between TCP packets.
        val fragmentedStream = object : InputStream() {
            private var index = 0
            override fun read(): Int = if (index < response.size) response[index++].toInt() and 0xFF else -1
            override fun available(): Int = 0
        }

        val info = IppResponseParser.parsePrinterAttributes(fragmentedStream)
        assertNotNull(info)
        assertEquals("Brother HL-6180DW", info!!.makeAndModel)
        assertEquals(55, info.tonerLevel)
    }

    private fun buildIppResponse(
        statusCode: Int,
        writeBody: (ByteArrayOutputStream) -> Unit
    ): ByteArray {
        val out = ByteArrayOutputStream()
        IppEncoder.writeHeader(out, statusCode)
        IppEncoder.writeDelimiterTag(out, IppConstants.TAG_PRINTER_ATTRIBUTES)
        writeBody(out)
        IppEncoder.writeDelimiterTag(out, IppConstants.TAG_END_OF_ATTRIBUTES)
        return out.toByteArray()
    }

    private fun writeNamedSingleByte(out: ByteArrayOutputStream, name: String, value: Int) {
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        out.write((nameBytes.size ushr 8) and 0xFF)
        out.write(nameBytes.size and 0xFF)
        out.write(nameBytes)
        out.write(0x00)
        out.write(0x01)
        out.write(value)
    }
}
