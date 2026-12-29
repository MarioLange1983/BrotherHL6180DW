package dev.mariolange.brotherhl6180dw.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrinterSettingsTest {

    @Test
    fun sanitizeHost_stripsSchemesPathsPortsAndWhitespace() {
        assertEquals("192.168.10.160", PrinterSettings.sanitizeHost("  192.168.10.160  "))
        assertEquals("192.168.10.160", PrinterSettings.sanitizeHost("http://192.168.10.160/ipp"))
        assertEquals("192.168.10.160", PrinterSettings.sanitizeHost("https://192.168.10.160:443/ipp"))
        assertEquals("192.168.10.160", PrinterSettings.sanitizeHost("ipp://192.168.10.160:631/ipp/print"))
        assertEquals("printer.local", PrinterSettings.sanitizeHost("printer.local:80/"))
        assertEquals("", PrinterSettings.sanitizeHost("   "))
    }

    @Test
    fun parsePort_validatesRangeAndFallsBackOnInvalidInput() {
        assertEquals(80, PrinterSettings.parsePort("80"))
        assertEquals(631, PrinterSettings.parsePort(" 631 "))
        assertEquals(9100, PrinterSettings.parsePort("9100"))
        assertEquals(80, PrinterSettings.parsePort(""))
        assertEquals(80, PrinterSettings.parsePort("abc"))
        assertEquals(80, PrinterSettings.parsePort("0"))
        assertEquals(80, PrinterSettings.parsePort("70000"))
        assertEquals(631, PrinterSettings.parsePort("-1", fallback = 631))
    }

    @Test
    fun isIppPort_identifiesHttpHttpsAndIppPorts() {
        assertTrue(PrinterSettings.isIppPort(80))
        assertTrue(PrinterSettings.isIppPort(631))
        assertTrue(PrinterSettings.isIppPort(443))
        assertFalse(PrinterSettings.isIppPort(9100))
        assertFalse(PrinterSettings.isIppPort(515))
    }

    @Test
    fun enumRoundTrips_handleUnknownValuesSafely() {
        assertEquals(DuplexMode.LONG_EDGE, DuplexMode.fromIppValue("two-sided-long-edge"))
        assertEquals(DuplexMode.ONE_SIDED, DuplexMode.fromIppValue("invalid"))
        assertEquals(PaperTray.MANUAL, PaperTray.fromIppValue("by-pass-tray"))
        assertEquals(PaperTray.AUTO, PaperTray.fromIppValue(null))
        assertEquals(PrintQuality.HIGH_1200, PrintQuality.fromId("1200dpi"))
        assertEquals(PrintQuality.NORMAL_600, PrintQuality.fromId("unknown"))
        assertEquals(TonerDensity.LIGHT, TonerDensity.fromPrefValue("light"))
        assertEquals(TonerDensity.MEDIUM, TonerDensity.fromPrefValue(null))
    }
}
