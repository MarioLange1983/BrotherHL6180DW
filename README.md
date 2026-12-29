# Brother HL-6180DW Print Service for Android

A modern, open-source Android Print Service plugin for the **Brother HL-6180DW** monochrome laser printer. Built with Kotlin, Jetpack Compose, and Material 3, supporting native PDF printing over **IPP/1.1** as well as a **PCL5e PackBits-compressed RAW TCP** fallback.

> **Disclaimer:** This is an unofficial, third-party open-source project and is **not** affiliated with, authorized, maintained, or endorsed by Brother Industries, Ltd.

---

## Features

- **Native Android Print Service:** Integrates directly into Android's system print dialog without cluttering your launcher or app drawer.
- **Live Printer Status Telemetry:** Queries model name, printer state (Ready / Printing / Stopped), rated speed, toner percentage, and queue count via IPP `Get-Printer-Attributes`.
- **IPP/1.1 Direct PDF Printing:** Streams PDFs directly over Port `80`, `631`, or `443` with automatic fallback to Port `80`.
- **Compressed PCL5e Fallback:** For non-IPP RAW TCP ports (e.g., `9100`), renders PDF pages to 1-bit monochrome raster using BT.601 luminance thresholding, trailing-whitespace trimming, and TIFF PackBits RLE compression (`ESC*b2M`).
- **Throttled `/24` Subnet Auto-Discovery:** Scans the local Wi-Fi subnet with bounded concurrency (32 parallel probes) across IPP, RAW, and LPD ports.
- **Wi-Fi Network Binding:** Explicitly binds local sockets and HTTP connections to the Wi-Fi `Network` with `Proxy.NO_PROXY` so LAN-only printers work even with mobile data or system proxies active.
- **Advanced Print Defaults:** Configure Duplex (`one-sided`, `two-sided-long-edge`, `two-sided-short-edge`), Paper Tray (`auto`, `tray-1`, `tray-2`, `by-pass-tray`), Resolution (`300`, `600`, `1200` DPI), and Toner Density (`light`, `medium`, `dark`).
- **Built-in Diagnostics:** Single-pass connection test, one-click IPP test page, and quick shortcut to the printer's web admin interface.
- **Bilingual UI:** Full English (`en`) and German (`de`) localization.

---

## Architecture & Project Layout

For a deeper technical overview of the IPP binary encoder/parser, PCL5e raster pipeline, and Wi-Fi binding strategy, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

```text
app/src/main/java/dev/mariolange/brotherhl6180dw/
├── Hl6180dwPrintService.kt          # Android PrintService entry point & job lifecycle
├── SettingsActivity.kt              # Thin Activity host for Compose UI, permissions & Toasts
├── data/
│   ├── PrinterSettings.kt           # Immutable settings model, host/port sanitizer & enums
│   └── PrinterSettingsRepository.kt # SharedPreferences persistence layer
├── ipp/
│   ├── IppConstants.kt              # RFC 8010/8011 tags, operation IDs & MIME constants
│   ├── IppEncoder.kt                # Allocation-light binary IPP/1.1 request encoder
│   ├── IppResponseParser.kt         # Streaming RFC 8010/8011 binary response parser
│   ├── IppClient.kt                 # Unified IPP HTTP client with Port 80 fallback
│   └── PrinterIppInfo.kt            # Structured printer telemetry model & PrinterState enum
├── network/
│   ├── NetworkUtils.kt              # Wi-Fi Network binding, HTTP & TCP socket factories
│   └── SubnetScanner.kt             # Concurrency-bounded /24 LAN printer discovery
├── pcl/
│   └── PclConverter.kt              # PDF-to-PCL5e rasterizer with TIFF PackBits RLE
└── ui/
    ├── theme/
    │   └── Theme.kt                 # Material 3 dark color scheme & status colors
    └── settings/
        ├── SettingsUiState.kt       # Immutable UI state & one-shot SettingsEvent types
        ├── SettingsViewModel.kt     # StateFlow ViewModel orchestrating I/O & discovery
        └── SettingsScreen.kt        # Decomposed, previewable Compose UI cards
```

---

## Technical Specifications

| Specification | Value |
| :--- | :--- |
| **Minimum SDK** | Android 10 (API 29) |
| **Target / Compile SDK** | Target API 34 / Compile API 37 |
| **Protocols** | IPP/1.1 over HTTP(S) (Primary), RAW TCP + PCL5e Mode 2 (Fallback) |
| **Supported Ports** | `80` (HTTP/IPP), `631` (IPP), `443` (IPPS), `9100` (RAW PCL) |
| **UI Framework** | Jetpack Compose + Material 3 + Lifecycle ViewModel (`StateFlow`) |
| **Language** | Kotlin 2.x / JVM 11 target |

---

## Getting Started

1. Build or download the APK and install it on your Android device.
2. Open Android **Settings → Connected devices → Connection preferences → Printing** (or search for *"Printing"*).
3. Select **Brother HL-6180DW** and toggle the print service **On**.
4. Open **Printer Settings** (gear icon) to:
   - Enter your printer's IP address (or tap **Scan Subnet**) and port (`80` or `631`).
   - Adjust default Duplex, Paper Tray, Quality/Resolution, and Toner Density.
   - Tap **Save Settings**, **Test Connection**, or **Print Test Page**.
5. Print from any Android app (Chrome, PDF viewers, Gallery, etc.) using the standard system **Print** dialog.

---

## Building & Testing

```bash
# Run JVM unit tests (IPP encoder/parser, PCL PackBits RLE, settings sanitization)
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APKs (arm64-v8a, armeabi-v7a, universal)
./gradlew assembleRelease
```

---

## Troubleshooting & Port Configuration

Most Brother HL-6180DW printers expose IPP on **Port 80** (`/ipp`) and/or **Port 631**, while Port `9100` (RAW TCP) may be disabled in firmware depending on network policy:

- **Port 80 (HTTP / IPP):** Recommended default for Brother HL-6180DW.
- **Port 631 (IPP):** Standard IPP port; if a request fails on `631`, the service automatically falls back to Port `80`.
- **Port 9100 (RAW TCP):** Uses the built-in PCL5e PackBits raster converter.
- **Connection Timeouts:** Ensure your phone is connected to the same Wi-Fi LAN as the printer and that **Nearby Wi-Fi Devices** / **Location** permissions are granted on Android 13+.

---

## License

Distributed under the [MIT License](LICENSE).
