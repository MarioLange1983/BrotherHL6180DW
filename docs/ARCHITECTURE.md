# Architecture & Developer Guide

This document describes the internal architecture, protocol pipelines, threading contracts, and testing strategy of the **Brother HL-6180DW Print Service for Android**.

---

## High-Level Data Flow

```mermaid
flowchart LR
    subgraph AndroidSystem["Android Print Framework"]
        PS["Hl6180dwPrintService"]
        SA["SettingsActivity"]
    end

    subgraph UI["ui/ (Compose + MVVM)"]
        VM["SettingsViewModel"]
        SCR["SettingsScreen"]
    end

    subgraph Data["data/"]
        REPO["PrinterSettingsRepository"]
        MODEL["PrinterSettings"]
    end

    subgraph Protocol["Protocol & Transport"]
        IPP["IppClient / IppEncoder / IppResponseParser"]
        PCL["PclConverter (PackBits RLE)"]
        SCAN["SubnetScanner"]
        NET["NetworkUtils (Wi-Fi Binding)"]
    end

    SA --> VM --> SCR
    VM --> REPO --> MODEL
    VM --> IPP
    VM --> SCAN --> IPP
    SCAN --> NET
    PS --> REPO
    PS --> IPP --> NET
    PS --> PCL --> NET
```

---

## Module Responsibilities

### 1. Android Entry Points (Root Package)
Keeping both Android manifest components in the root package (`dev.mariolange.brotherhl6180dw`) preserves upgrade compatibility with Android's saved Print Service registry while keeping each class thin:

- **`Hl6180dwPrintService`**:
  - Publishes printer capabilities (`PrinterCapabilitiesInfo`) pre-configured with the user's saved default duplex mode and print resolution.
  - Extracts `PrintJob` metadata (`document.data`, `info.copies`, `info.attributes`) **synchronously on the Main Thread** before launching background coroutines on `Dispatchers.IO` (Android's `PrintJob` API throws if accessed off the main thread).
  - Tracks active print coroutines in a `ConcurrentHashMap<PrintJobId, Job>` so `onRequestCancelPrintJob` cancels in-flight network/raster work cleanly.
- **`SettingsActivity`**:
  - Requests only missing runtime Wi-Fi/Location permissions.
  - Hosts `BrotherTheme` + `SettingsScreen`, binding actions to `SettingsViewModel` and handling one-shot `SettingsEvent` Toasts and browser `ACTION_VIEW` intents.

### 2. Data Layer (`data/`)
- **`PrinterSettings`**: Immutable configuration model with strongly typed enums (`DuplexMode`, `PaperTray`, `PrintQuality`, `TonerDensity`) whose wire representations match RFC 8011 and legacy `SharedPreferences` keys 1:1. Also centralizes `sanitizeHost()`, `parsePort()`, and `isIppPort()`.
- **`PrinterSettingsRepository`**: Single source of truth wrapping `SharedPreferences("printer_settings")`.

### 3. IPP Protocol Package (`ipp/`)
Eliminates all duplicate IPP framing across the app:

- **`IppConstants`**: RFC 8010/8011 tags, operation IDs (`0x0002` `Print-Job`, `0x000B` `Get-Printer-Attributes`), success status range (`0x0000..0x00FF`), and HTTP constants.
- **`IppEncoder`**: Pure JVM big-endian binary writer that streams directly to any `OutputStream` without intermediate `ByteBuffer` allocations.
- **`IppResponseParser`**: Pure JVM streaming parser:
  - Reads until `TAG_END_OF_ATTRIBUTES` (`0x03`) or true EOF (`-1`) rather than `InputStream.available()` (preventing truncated reads on chunked/fragmented TCP responses).
  - Accepts the full RFC 8011 success status range `0x0000..0x00FF`.
  - Handles multi-valued IPP attributes (zero-length attribute name continuing the previous attribute).
  - Filters RFC 3805 negative marker sentinel values (`-1`, `-2`, `-3`) so invalid percentages are never shown in the UI.
  - Returns a typed `PrinterState` enum instead of hardcoded localized strings.
- **`IppClient`**: Manages `HttpURLConnection` lifecycle (`disconnect()` in `finally`), buffered chunked streaming for PDF jobs, and automatic fallback from alternate IPP ports (e.g., `631`) to Port `80`.

### 4. Networking & Discovery (`network/`)
- **`NetworkUtils`**:
  - Locates the active Wi-Fi `Network` (checking `activeNetwork` first, then falling back to all connected networks so LAN-only Wi-Fi still works when mobile data is active).
  - Forces `Proxy.NO_PROXY` on every `HttpURLConnection` and `Socket` so local printer traffic bypasses system proxies/VPNs.
- **`SubnetScanner`**:
  - Scans hosts `.1`–`.254` on the device's IPv4 `/24` subnet, skipping the device's own IP.
  - Bounds concurrency to 32 simultaneous probes via `kotlinx.coroutines.sync.Semaphore` to avoid file-descriptor exhaustion and radio saturation.
  - Deduplicates probed ports (`preferredPort`, `80`, `631`, `9100`, `515`) and returns results sorted by host octet with the detected port.

### 5. PCL5e Raster Pipeline (`pcl/`)
Used when the user configures a non-IPP RAW TCP port (such as `9100`):

- Renders each PDF page via Android `PdfRenderer` at 300 DPI inside `use` / `try-finally` blocks so native pages and bitmaps are always released.
- Converts RGB pixels to 1-bit monochrome using integer BT.601 luminance (`(77*R + 150*G + 29*B) ushr 8 < 128`).
- Trims trailing all-white bytes per scanline (`ESC*b0W` for blank rows).
- Compresses non-blank scanlines with **PCL Compression Method 2 (TIFF PackBits RLE, `ESC*b2M`)**, reducing monochrome page payloads by 5x–20x.
- Streams through a 32 KB `BufferedOutputStream` with zero per-scanline String/ByteArray allocations.

### 6. UI Layer (`ui/`)
- **`Theme.kt` & `Type.kt`**: Hardware-grounded adaptive Light/Dark palettes (`isSystemInDarkTheme()` → `LocalBrotherColors`: Dark Chassis Slate `#14171B` / Light Uncoated Paper `#F2F1EC`, Brother Cobalt `#1E6FD9` / `#1459B8`) and intentional typography with tabular numerals (`tnum`) for telemetry.
- **`SettingsUiState.kt` & `SettingsViewModel.kt`**: Unidirectional data flow (`StateFlow<SettingsUiState>` + `SharedFlow<SettingsEvent>`). Network requests are only triggered on initial load, explicit Save / Refresh / Test Connection, or selecting a discovered printer—never on individual text-field keystrokes.
- **`SettingsScreen.kt`**: Framed hardware front-panel console (`PrinterFrontPanel` with physical status LED, animated 10-segment `TonerLevelGauge`, and 3-column telemetry strip) above flat hairline-divided sections featuring one-tap tactile `SegmentedSetting` / `TrayGridSetting` controls and quiet `DiagnosticActionRow` utilities.

---

## Testing Strategy

Pure JVM unit tests live under `app/src/test/java/dev/mariolange/brotherhl6180dw/` and run quickly without an emulator:

| Test Suite | Coverage |
| :--- | :--- |
| `data/PrinterSettingsTest.kt` | Host/URL sanitization, port validation & fallbacks, IPP port detection, enum deserialization |
| `ipp/IppEncoderTest.kt` | Binary IPP headers, big-endian integers & resolutions, full `Print-Job` attribute framing |
| `ipp/IppResponseParserTest.kt` | Multi-valued attributes, RFC 8011 non-zero success codes, error codes, negative marker sentinels, zero-`available()` fragmented streams |
| `pcl/PclPackBitsTest.kt` | Lossless PackBits RLE round-trip verification for empty, repeated, mixed, and >128-byte literal runs |
