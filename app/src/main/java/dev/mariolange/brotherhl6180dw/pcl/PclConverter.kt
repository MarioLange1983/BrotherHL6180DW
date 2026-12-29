package dev.mariolange.brotherhl6180dw.pcl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.charset.StandardCharsets

/**
 * Converts Android PDF documents into PCL5e raster graphics streams for RAW TCP (port 9100)
 * fallback printing on the Brother HL-6180DW.
 *
 * Optimizations over naive uncompressed raster output:
 * - **Buffered I/O** (`32 KB`) eliminates thousands of per-scanline socket writes.
 * - **Perceptual luminance thresholding** using integer BT.601 weights (`77R + 150G + 29B >> 8`).
 * - **Trailing-whitespace trimming** omits blank right-hand bytes on each scanline.
 * - **PCL Compression Method 2 (TIFF PackBits RLE)** typically shrinks monochrome text pages
 *   by 5x–20x over Wi-Fi.
 * - **Deterministic resource cleanup** guarantees `PdfRenderer`, `Page`, and `Bitmap` instances
 *   are always released even on I/O failures.
 */
object PclConverter {

    private const val ESC = "\u001B"
    private const val DEFAULT_DPI = 300
    private const val POINTS_PER_INCH = 72
    private const val IO_BUFFER_SIZE = 32_768

    private val CMD_RESET = "${ESC}E".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_A4_PAPER = "$ESC&l26A".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_PORTRAIT = "$ESC&l0O".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_START_GRAPHICS = "$ESC*r1A".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_COMPRESSION_TIFF = "$ESC*b2M".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_END_GRAPHICS = "$ESC*rB".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_FORM_FEED = byteArrayOf(0x0C)
    private val CMD_EMPTY_ROW = "$ESC*b0W".toByteArray(StandardCharsets.US_ASCII)
    private val CMD_ROW_PREFIX = "$ESC*b".toByteArray(StandardCharsets.US_ASCII)

    /**
     * Renders every page of the PDF represented by [pfd] at [dpi] and writes a complete
     * PCL5e print job to [outputStream].
     *
     * Does not close [outputStream] (the caller owns the socket stream lifecycle), but flushes
     * all buffered bytes before returning.
     */
    @Throws(IOException::class)
    fun convertPdfToPcl(
        pfd: ParcelFileDescriptor,
        outputStream: OutputStream,
        dpi: Int = DEFAULT_DPI
    ) {
        val bufferedOut = BufferedOutputStream(outputStream, IO_BUFFER_SIZE)
        val cmdResolution = "$ESC*t${dpi}R".toByteArray(StandardCharsets.US_ASCII)

        PdfRenderer(pfd).use { renderer ->
            bufferedOut.write(CMD_RESET)
            bufferedOut.write(CMD_A4_PAPER)
            bufferedOut.write(CMD_PORTRAIT)

            for (pageIndex in 0 until renderer.pageCount) {
                renderer.openPage(pageIndex).use { page ->
                    val width = (page.width * dpi / POINTS_PER_INCH).coerceAtLeast(1)
                    val height = (page.height * dpi / POINTS_PER_INCH).coerceAtLeast(1)

                    val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    try {
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                        writeBitmapAsPcl(bitmap, bufferedOut, cmdResolution)
                        bufferedOut.write(CMD_FORM_FEED)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }

            bufferedOut.write(CMD_RESET)
            bufferedOut.flush()
        }
    }

    private fun writeBitmapAsPcl(
        bitmap: Bitmap,
        outputStream: OutputStream,
        cmdResolution: ByteArray
    ) {
        val width = bitmap.width
        val height = bitmap.height

        outputStream.write(cmdResolution)
        outputStream.write(CMD_START_GRAPHICS)
        outputStream.write(CMD_COMPRESSION_TIFF)

        val rowBytes = (width + 7) / 8
        val pixels = IntArray(width)
        val rawRow = ByteArray(rowBytes)
        // Worst-case PackBits expansion is at most rawLength + ceil(rawLength / 128) + 1.
        val compressedRow = ByteArray(rowBytes + (rowBytes / 128) + 2)
        val lengthDigits = ByteArray(10)

        for (y in 0 until height) {
            bitmap.getPixels(pixels, 0, width, 0, y, width, 1)
            rawRow.fill(0)

            var lastNonZeroByte = -1
            for (x in 0 until width) {
                val pixel = pixels[x]
                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                // Integer BT.601 luminance approximation: (0.299R + 0.587G + 0.114B)
                val luma = (77 * r + 150 * g + 29 * b) ushr 8

                if (luma < 128) {
                    val byteIndex = x ushr 3
                    val bitMask = 1 shl (7 - (x and 7))
                    rawRow[byteIndex] = (rawRow[byteIndex].toInt() or bitMask).toByte()
                    if (byteIndex > lastNonZeroByte) {
                        lastNonZeroByte = byteIndex
                    }
                }
            }

            if (lastNonZeroByte < 0) {
                outputStream.write(CMD_EMPTY_ROW)
            } else {
                val trimmedLen = lastNonZeroByte + 1
                val compressedLen = encodePackBits(rawRow, trimmedLen, compressedRow)
                writeRasterRowHeader(outputStream, compressedLen, lengthDigits)
                outputStream.write(compressedRow, 0, compressedLen)
            }
        }

        outputStream.write(CMD_END_GRAPHICS)
    }

    /**
     * Writes `ESC * b <length> W` without allocating temporary `String` or `ByteArray` objects.
     */
    private fun writeRasterRowHeader(
        outputStream: OutputStream,
        length: Int,
        digitBuffer: ByteArray
    ) {
        outputStream.write(CMD_ROW_PREFIX)
        var value = length
        var pos = digitBuffer.size
        if (value == 0) {
            pos--
            digitBuffer[pos] = '0'.code.toByte()
        } else {
            while (value > 0) {
                pos--
                digitBuffer[pos] = ('0'.code + (value % 10)).toByte()
                value /= 10
            }
        }
        outputStream.write(digitBuffer, pos, digitBuffer.size - pos)
        outputStream.write('W'.code)
    }

    /**
     * Encodes [length] bytes from [source] into [dest] using PCL Compression Method 2
     * (TIFF PackBits RLE):
     * - Control byte `0..127`: copy `n + 1` literal bytes.
     * - Control byte `-1..-127`: repeat the next byte `1 - n` times (2..128 copies).
     *
     * @return Number of compressed bytes written to [dest].
     */
    internal fun encodePackBits(source: ByteArray, length: Int, dest: ByteArray): Int {
        if (length <= 0) return 0

        var srcPos = 0
        var dstPos = 0

        while (srcPos < length) {
            val current = source[srcPos]
            var runLen = 1
            while (srcPos + runLen < length && runLen < 128 && source[srcPos + runLen] == current) {
                runLen++
            }

            if (runLen >= 2) {
                dest[dstPos++] = (1 - runLen).toByte()
                dest[dstPos++] = current
                srcPos += runLen
            } else {
                val literalStart = srcPos
                srcPos++
                while (srcPos < length && (srcPos - literalStart) < 128) {
                    // Stop literal run if we hit a repeat run of 3+ identical bytes
                    // (or 2+ identical bytes at the very end of the buffer).
                    val next = source[srcPos]
                    if (srcPos + 1 < length && source[srcPos + 1] == next) {
                        val atEnd = srcPos + 2 == length
                        val tripleRun = srcPos + 2 < length && source[srcPos + 2] == next
                        if (tripleRun || atEnd) break
                    }
                    srcPos++
                }
                val literalLen = srcPos - literalStart
                dest[dstPos++] = (literalLen - 1).toByte()
                System.arraycopy(source, literalStart, dest, dstPos, literalLen)
                dstPos += literalLen
            }
        }

        return dstPos
    }
}
