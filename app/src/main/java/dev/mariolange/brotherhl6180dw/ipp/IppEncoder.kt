package dev.mariolange.brotherhl6180dw.ipp

import dev.mariolange.brotherhl6180dw.data.DuplexMode
import dev.mariolange.brotherhl6180dw.data.PaperTray
import dev.mariolange.brotherhl6180dw.data.PrintQuality
import dev.mariolange.brotherhl6180dw.data.TonerDensity
import java.io.OutputStream
import java.nio.charset.StandardCharsets

/**
 * Pure JVM model of IPP Print-Job attributes decoupled from Android framework types.
 *
 * @property copies Number of copies to print (values <= 1 omit the `copies` attribute).
 * @property duplex Two-sided printing mode.
 * @property mediaPwgName PWG Standardized Media Name (e.g. `"iso_a4_210x297mm"`).
 * @property tray Input paper tray; [PaperTray.AUTO] omits `media-source`.
 * @property quality Resolution & IPP print-quality preset.
 * @property density Toner darkness & toner-save-mode preset.
 */
data class IppPrintJobAttributes(
    val copies: Int = 1,
    val duplex: DuplexMode = DuplexMode.ONE_SIDED,
    val mediaPwgName: String = IppConstants.DEFAULT_MEDIA_A4,
    val tray: PaperTray = PaperTray.AUTO,
    val quality: PrintQuality = PrintQuality.NORMAL_600,
    val density: TonerDensity = TonerDensity.MEDIUM
)

/**
 * RFC 8010 binary IPP/1.1 request encoder.
 *
 * Writes big-endian primitives directly to the target [OutputStream] without intermediate
 * `ByteBuffer` allocations per attribute.
 */
object IppEncoder {

    /**
     * Writes an 8-byte IPP/1.1 request header:
     * `[version-major, version-minor, operation-id (2B), request-id (4B)]`.
     */
    fun writeHeader(
        os: OutputStream,
        operationId: Int,
        requestId: Int = IppConstants.DEFAULT_REQUEST_ID
    ) {
        os.write(IppConstants.VERSION_MAJOR)
        os.write(IppConstants.VERSION_MINOR)
        writeShort(os, operationId)
        writeInt(os, requestId)
    }

    /** Writes a single IPP delimiter tag (e.g. [IppConstants.TAG_OPERATION_ATTRIBUTES]). */
    fun writeDelimiterTag(os: OutputStream, tag: Int) {
        os.write(tag)
    }

    /** Writes a UTF-8 string-valued IPP attribute (charset, language, uri, keyword, name, etc.). */
    fun writeStringAttribute(os: OutputStream, tag: Int, name: String, value: String) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        val valueBytes = value.toByteArray(StandardCharsets.UTF_8)
        os.write(tag)
        writeShort(os, nameBytes.size)
        os.write(nameBytes)
        writeShort(os, valueBytes.size)
        os.write(valueBytes)
    }

    /** Writes a 4-byte signed integer IPP attribute (`0x21`). */
    fun writeIntegerAttribute(os: OutputStream, name: String, value: Int) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        os.write(IppConstants.TAG_INTEGER)
        writeShort(os, nameBytes.size)
        os.write(nameBytes)
        writeShort(os, 4)
        writeInt(os, value)
    }

    /** Writes a 4-byte enum IPP attribute (`0x23`). */
    fun writeEnumAttribute(os: OutputStream, name: String, value: Int) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        os.write(IppConstants.TAG_ENUM)
        writeShort(os, nameBytes.size)
        os.write(nameBytes)
        writeShort(os, 4)
        writeInt(os, value)
    }

    /** Writes a 9-byte resolution IPP attribute (`0x32`: x-res 4B, y-res 4B, unit 1B). */
    fun writeResolutionAttribute(
        os: OutputStream,
        name: String,
        xRes: Int,
        yRes: Int,
        units: Int = IppConstants.RESOLUTION_UNIT_DPI
    ) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        os.write(IppConstants.TAG_RESOLUTION)
        writeShort(os, nameBytes.size)
        os.write(nameBytes)
        writeShort(os, 9)
        writeInt(os, xRes)
        writeInt(os, yRes)
        os.write(units)
    }

    /**
     * Writes a complete `Get-Printer-Attributes` (0x000B) IPP request targeting [printerUri].
     */
    fun writeGetPrinterAttributesRequest(
        os: OutputStream,
        printerUri: String,
        requestId: Int = IppConstants.DEFAULT_REQUEST_ID
    ) {
        writeHeader(os, IppConstants.OP_GET_PRINTER_ATTRIBUTES, requestId)
        writeDelimiterTag(os, IppConstants.TAG_OPERATION_ATTRIBUTES)
        writeStringAttribute(os, IppConstants.TAG_CHARSET, "attributes-charset", IppConstants.DEFAULT_CHARSET)
        writeStringAttribute(os, IppConstants.TAG_NATURAL_LANGUAGE, "attributes-natural-language", IppConstants.DEFAULT_LANGUAGE)
        writeStringAttribute(os, IppConstants.TAG_URI, "printer-uri", printerUri)
        writeDelimiterTag(os, IppConstants.TAG_END_OF_ATTRIBUTES)
    }

    /**
     * Writes a minimal `Get-Printer-Attributes` probe used during fast subnet scanning.
     */
    fun writeMinimalProbeRequest(os: OutputStream) {
        writeHeader(os, IppConstants.OP_GET_PRINTER_ATTRIBUTES)
        writeDelimiterTag(os, IppConstants.TAG_OPERATION_ATTRIBUTES)
        writeDelimiterTag(os, IppConstants.TAG_END_OF_ATTRIBUTES)
    }

    /**
     * Writes the IPP `Print-Job` (0x0002) request header and all job/operation attributes,
     * terminated by [IppConstants.TAG_END_OF_ATTRIBUTES]. The caller writes document bytes next.
     *
     * Note: Brother HL-6180DW firmware accepts job template attributes (`sides`, `media`,
     * `printer-resolution`, `print-darkness`, etc.) directly inside the operation attributes
     * section, which is preserved here for hardware compatibility.
     */
    fun writePrintJobHeader(
        os: OutputStream,
        printerUri: String,
        jobName: String,
        attributes: IppPrintJobAttributes? = null,
        requestId: Int = IppConstants.DEFAULT_REQUEST_ID
    ) {
        writeHeader(os, IppConstants.OP_PRINT_JOB, requestId)
        writeDelimiterTag(os, IppConstants.TAG_OPERATION_ATTRIBUTES)

        writeStringAttribute(os, IppConstants.TAG_CHARSET, "attributes-charset", IppConstants.DEFAULT_CHARSET)
        writeStringAttribute(os, IppConstants.TAG_NATURAL_LANGUAGE, "attributes-natural-language", IppConstants.DEFAULT_LANGUAGE)
        writeStringAttribute(os, IppConstants.TAG_URI, "printer-uri", printerUri)
        writeStringAttribute(os, IppConstants.TAG_NAME_WITHOUT_LANGUAGE, "job-name", jobName)

        if (attributes != null) {
            if (attributes.copies > 1) {
                writeIntegerAttribute(os, "copies", attributes.copies)
            }

            writeStringAttribute(os, IppConstants.TAG_KEYWORD, "sides", attributes.duplex.ippValue)
            writeStringAttribute(os, IppConstants.TAG_KEYWORD, "media", attributes.mediaPwgName)

            if (attributes.tray != PaperTray.AUTO) {
                writeStringAttribute(os, IppConstants.TAG_KEYWORD, "media-source", attributes.tray.ippValue)
            }

            writeResolutionAttribute(
                os,
                "printer-resolution",
                attributes.quality.dpi,
                attributes.quality.dpi
            )
            writeEnumAttribute(os, "print-quality", attributes.quality.ippQualityEnum)

            writeIntegerAttribute(os, "print-darkness", attributes.density.darknessPercent)
            writeStringAttribute(
                os,
                IppConstants.TAG_KEYWORD,
                "toner-save-mode",
                attributes.density.tonerSaveMode
            )
        }

        writeDelimiterTag(os, IppConstants.TAG_END_OF_ATTRIBUTES)
    }

    private fun writeShort(os: OutputStream, value: Int) {
        os.write((value ushr 8) and 0xFF)
        os.write(value and 0xFF)
    }

    private fun writeInt(os: OutputStream, value: Int) {
        os.write((value ushr 24) and 0xFF)
        os.write((value ushr 16) and 0xFF)
        os.write((value ushr 8) and 0xFF)
        os.write(value and 0xFF)
    }
}
