package dev.mariolange.brotherhl6180dw.ipp

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Streaming binary parser for RFC 8010/8011 IPP `Get-Printer-Attributes` responses.
 *
 * Unlike `InputStream.available()`-based loops (which can prematurely terminate on fragmented
 * network streams), this parser reads until [IppConstants.TAG_END_OF_ATTRIBUTES] or true EOF.
 */
object IppResponseParser {

    private const val DEFAULT_MODEL = "Brother HL-6180DW series"
    private const val DEFAULT_TONER_NAME = "Black Toner Cartridge"
    private const val MAX_ATTRIBUTE_LENGTH = 65535

    /**
     * Parses an IPP response stream into [PrinterIppInfo].
     *
     * Returns `null` if the stream is truncated before the IPP header or if the printer
     * returned a non-success IPP status code outside `0x0000..0x00FF`.
     */
    fun parsePrinterAttributes(inputStream: InputStream): PrinterIppInfo? {
        val buffered = if (inputStream is BufferedInputStream) {
            inputStream
        } else {
            BufferedInputStream(inputStream)
        }
        val dis = DataInputStream(buffered)

        return try {
            // IPP Header: version (2B), status-code (2B), request-id (4B)
            dis.readUnsignedByte() // version major
            dis.readUnsignedByte() // version minor
            val statusCode = dis.readUnsignedShort()
            if (statusCode !in IppConstants.STATUS_SUCCESS_MIN..IppConstants.STATUS_SUCCESS_MAX) {
                return null
            }
            dis.readInt() // request-id

            var makeAndModel = ""
            var printerName = ""
            var state = PrinterState.IDLE
            var tonerLevel: Int? = null
            var tonerName = ""
            var acceptingJobs = true
            var queuedJobs = 0
            var speedPpm = 40
            val resolutions = LinkedHashSet<String>()
            val trays = LinkedHashSet<String>()
            val mediaTypes = LinkedHashSet<String>()

            var lastAttributeName = ""

            while (true) {
                val tag = dis.read()
                if (tag == -1 || tag == IppConstants.TAG_END_OF_ATTRIBUTES) {
                    break
                }
                // Delimiter tags (0x00..0x0F) carry no name/value payload.
                if (tag <= 0x0F) {
                    lastAttributeName = ""
                    continue
                }

                val nameLen = dis.readUnsignedShort()
                val name = if (nameLen > 0) {
                    val nameBytes = ByteArray(nameLen)
                    dis.readFully(nameBytes)
                    String(nameBytes, StandardCharsets.UTF_8).also { lastAttributeName = it }
                } else {
                    lastAttributeName
                }

                val valLen = dis.readUnsignedShort()
                if (valLen > MAX_ATTRIBUTE_LENGTH) break
                val valBytes = ByteArray(valLen)
                dis.readFully(valBytes)

                when (name) {
                    "printer-make-and-model" -> {
                        makeAndModel = String(valBytes, StandardCharsets.UTF_8).trim()
                    }
                    "printer-name" -> {
                        printerName = String(valBytes, StandardCharsets.UTF_8).trim()
                    }
                    "printer-state" -> {
                        if (valLen == 4) {
                            state = PrinterState.fromIppCode(readBigEndianInt(valBytes, 0))
                        }
                    }
                    "marker-levels" -> {
                        if (valLen == 4) {
                            // RFC 3805 uses negative values (-1, -2, -3) for unknown/other levels.
                            val parsedLevel = readBigEndianInt(valBytes, 0)
                            if (parsedLevel in 0..100) {
                                tonerLevel = parsedLevel
                            }
                        }
                    }
                    "marker-names" -> {
                        val candidate = String(valBytes, StandardCharsets.UTF_8).trim()
                        if (candidate.isNotEmpty() && tonerName.isEmpty()) {
                            tonerName = candidate
                        }
                    }
                    "printer-is-accepting-jobs" -> {
                        if (valLen == 1) {
                            acceptingJobs = valBytes[0].toInt() != 0
                        }
                    }
                    "queued-job-count" -> {
                        if (valLen == 4) {
                            queuedJobs = readBigEndianInt(valBytes, 0).coerceAtLeast(0)
                        }
                    }
                    "pages-per-minute" -> {
                        if (valLen == 4) {
                            val ppm = readBigEndianInt(valBytes, 0)
                            if (ppm > 0) speedPpm = ppm
                        }
                    }
                    "printer-resolution-supported" -> {
                        if (valLen == 9) {
                            val xRes = readBigEndianInt(valBytes, 0)
                            if (xRes > 0) {
                                resolutions.add("${xRes}dpi")
                            }
                        }
                    }
                    "media-source-supported" -> {
                        val tray = String(valBytes, StandardCharsets.UTF_8).trim()
                        if (tray.isNotEmpty()) trays.add(tray)
                    }
                    "media-type-supported" -> {
                        val mediaType = String(valBytes, StandardCharsets.UTF_8).trim()
                        if (mediaType.isNotEmpty()) mediaTypes.add(mediaType)
                    }
                }
            }

            PrinterIppInfo(
                makeAndModel = makeAndModel.ifBlank { DEFAULT_MODEL },
                printerName = printerName,
                state = state,
                tonerLevel = tonerLevel,
                tonerName = tonerName.ifBlank { DEFAULT_TONER_NAME },
                acceptingJobs = acceptingJobs,
                queuedJobs = queuedJobs,
                speedPpm = speedPpm,
                supportedResolutions = resolutions.toList(),
                supportedTrays = trays.toList(),
                supportedMediaTypes = mediaTypes.toList()
            )
        } catch (_: EOFException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readBigEndianInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }
}
