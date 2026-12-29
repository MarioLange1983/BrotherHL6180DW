package dev.mariolange.brotherhl6180dw.ipp

/**
 * Protocol constants for IPP/1.1 binary encoding and decoding as defined in RFC 8010 and RFC 8011.
 */
object IppConstants {
    // IPP Version 1.1
    const val VERSION_MAJOR: Int = 0x01
    const val VERSION_MINOR: Int = 0x01

    // Operation IDs (RFC 8011 Section 4.4.15)
    const val OP_PRINT_JOB: Int = 0x0002
    const val OP_GET_PRINTER_ATTRIBUTES: Int = 0x000B

    // Status code ranges (RFC 8011 Section 13.1)
    const val STATUS_SUCCESS_MIN: Int = 0x0000
    const val STATUS_SUCCESS_MAX: Int = 0x00FF

    // Delimiter Tags (RFC 8010 Section 3.5.1)
    const val TAG_OPERATION_ATTRIBUTES: Int = 0x01
    const val TAG_JOB_ATTRIBUTES: Int = 0x02
    const val TAG_END_OF_ATTRIBUTES: Int = 0x03
    const val TAG_PRINTER_ATTRIBUTES: Int = 0x04
    const val TAG_UNSUPPORTED_ATTRIBUTES: Int = 0x05

    // Value Tags (RFC 8010 Section 3.5.2)
    const val TAG_INTEGER: Int = 0x21
    const val TAG_BOOLEAN: Int = 0x22
    const val TAG_ENUM: Int = 0x23
    const val TAG_RESOLUTION: Int = 0x32
    const val TAG_NAME_WITHOUT_LANGUAGE: Int = 0x42
    const val TAG_KEYWORD: Int = 0x44
    const val TAG_URI: Int = 0x45
    const val TAG_CHARSET: Int = 0x47
    const val TAG_NATURAL_LANGUAGE: Int = 0x48

    // Resolution units (RFC 8010 Section 3.9)
    const val RESOLUTION_UNIT_DPI: Int = 0x03

    // HTTP transport headers
    const val MIME_TYPE_IPP: String = "application/ipp"
    const val USER_AGENT: String = "Android/BrotherHL6180DW"
    const val IPP_PATH: String = "/ipp"

    // Default IPP attribute values
    const val DEFAULT_CHARSET: String = "utf-8"
    const val DEFAULT_LANGUAGE: String = "en"
    const val DEFAULT_MEDIA_A4: String = "iso_a4_210x297mm"
    const val DEFAULT_REQUEST_ID: Int = 1
}
