# AGENTS.md – BrotherHL6180DW

Diese Datei definiert verbindliche Arbeitsregeln, die automatische Versionierung, lokale Git-Regeln, Build-/Release-Pflichten sowie die technischen Eckdaten für das Android-Print-Service-Plugin **BrotherHL6180DW**.

---

## 1. Workflow, Kommunikation & Git-Regeln

- **Pläne immer direkt in der CLI anzeigen:** Wenn ein Plan, eine Analyse oder Vorschläge erstellt werden, muss der vollständige Plan **direkt in der CLI-Antwort als Markdown-Text** ausgegeben werden (nicht nur als Link auf ein externes Artifact).
- **Sprache:** Kommunikation und Antworten auf **Deutsch**; Code-Bezeichner (Klassen, Methoden, Variablen) auf **Englisch**, sauber und konsistent zum Projekt.
- **Git-Regeln (nur lokale Commits):**
  - Änderungen nach abgeschlossener Verifizierung **ausschließlich lokal committen** (`git commit`).
  - **Niemals** selbstständig `git push` ausführen, sofern der Nutzer dies nicht ausdrücklich anfordert.
- **Verifizierung & Release-Build:** Nach Code-Änderungen immer Unit-Tests und Debug-Build prüfen sowie nach **jedem Versionssprung** zusätzlich die **Release-APKs** bauen:
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ./gradlew assembleRelease
  ```
  *(Hinweis zur Java-Umgebung: Falls `JAVA_HOME` in der Shell auf ein ungültiges Verzeichnis zeigt, z. B. `/opt/Ghidra/jdk/`, vor Gradle-Aufrufen ein gültiges JDK setzen, z. B. `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` oder das Android Studio JBR.)*

---

## 2. Automatische Versionierung & Release-APK-Pflicht

Bei **jeder** abgeschlossenen Code-Änderung (Bugfix, Refactoring, UI-Update, Lokalisierung, neues Feature) wird die Version in `app/build.gradle.kts` **automatisch erhöht**:

- **`versionCode`**: Bei jeder Änderung strikt um **`+1`** erhöhen (z. B. `2` → `3`).
- **`versionName`**: Schema `v.<MAJOR>.<MINOR>.<PATCH>-alpha`
  - **Patch (`+0.0.1`)**: Bugfixes, Performance-Optimierungen, Lokalisierung, kleinere UI-Anpassungen.
  - **Minor (`+0.1.0`, Patch auf `0`)**: Größere neue Features, umfassende Refactorings oder UI-Redesigns.
  - **Major (`+1.0.0`)**: Meilenstein-Releases (nur nach expliziter Freigabe).
- **APK-Dateiname:** Wird in `app/build.gradle.kts` zentral über `appVersionName` generiert (`BrotherHL6180DW_${appVersionName}_${abi}.apk` bzw. `_universal.apk`) – keine doppelte Pflege nötig.
- **Release-APK nach Versionssprung:** Nach jedem Erhöhen der Version automatisch `./gradlew assembleRelease` ausführen (inkl. grüner Unit-Tests) und den Pfad zur erzeugten `arm64-v8a`-Release-APK (sowie ggf. `armeabi-v7a` / `universal`) in der Antwort angeben.
- **Abschluss-Ausweis:** Am Ende jeder Aufgabe die neue Version kurz in der Antwort ausweisen (z. B. `Version erhöht: v.0.1.0-alpha (versionCode 2)`) sowie den aktuellen lokalen Commit-Hash nennen.

---

## 3. Eckdaten der App

| Eigenschaft | Wert |
| :--- | :--- |
| **App-Name** | BrotherHL6180DW |
| **Application ID / Namespace** | `dev.mariolange.brotherhl6180dw` |
| **Aktuelle Version** | `v.0.2.1-alpha` (`versionCode = 4`) |
| **SDK-Versionen** | `minSdk = 29`, `targetSdk = 34`, `compileSdk = 37` |
| **Sprache & UI** | Kotlin `2.4.10`, Jetpack Compose (BOM `2026.08.00`), Material 3 (System Light/Dark Theme) |
| **Toolchain** | AGP `9.4.1`, Gradle `9.7.1`, Java 11 Target (Daemon Toolchain `25`) |
| **ABI-Splits** | `arm64-v8a`, `armeabi-v7a` + `isUniversalApk = true`, R8/ProGuard im Release aktiv |
| **Protokolle** | IPP/1.1 über HTTP(S) (Port `80` / `631` / `443`, Port-80-Fallback), RAW TCP + PCL5e Mode 2 PackBits (z. B. Port `9100`) |
| **Android-Integration** | Hintergrund-`PrintService` ohne Launcher-Icon im App-Drawer (`SettingsActivity` über Systemeinstellungen → Drucken) |

---

## 4. Architektur & Hauptmodule

Weitere technische Details zu IPP-Binärformat, PCL5e-Pipeline und Wi-Fi-Binding siehe `docs/ARCHITECTURE.md`.

- **Root-Package (`dev.mariolange.brotherhl6180dw/`):**
  - `Hl6180dwPrintService.kt`: Schlanker Android-`PrintService` (Discovery-Session, Job-Lifecycle, Abbruch laufender Coroutines via `ConcurrentHashMap<PrintJobId, Job>`). Bleibt für Upgrade-Kompatibilität im Root-Package.
  - `SettingsActivity.kt`: Schlanker Compose-Host (Runtime-Permissions, Event-Toasts, Browser-Intent für das Drucker-Webinterface). Bleibt für Manifest-/PrintService-Kompatibilität im Root-Package.
- **`data/`**:
  - `PrinterSettings.kt`: Immutables Einstellungsmodell, typisierte Enums (`DuplexMode`, `PaperTray`, `PrintQuality`, `TonerDensity`) sowie `sanitizeHost()`, `parsePort()` und `isIppPort()`.
  - `PrinterSettingsRepository.kt`: Single Source of Truth für `SharedPreferences("printer_settings")`.
- **`ipp/`**:
  - `IppConstants.kt`: RFC-8010/8011-Tags, Operations-IDs, Statuscode-Bereiche und HTTP-Header.
  - `IppEncoder.kt`: Reiner JVM-Binär-Encoder für IPP/1.1-Requests ohne unnötige `ByteBuffer`-Allokationen.
  - `IppResponseParser.kt`: Streaming-Parser für `Get-Printer-Attributes` (liest bis `0x03`/EOF statt `available()`, RFC-8011-Erfolgsbereich `0x0000..0x00FF`, Multi-Value-Attribute, Filterung negativer RFC-3805-Toner-Sentinels).
  - `IppClient.kt`: Zentraler IPP-HTTP-Client mit `disconnect()`-Cleanup, Chunked-Streaming und automatischem Port-80-Fallback.
  - `PrinterIppInfo.kt`: Telemetrie-Datenmodell inkl. typisiertem `PrinterState`-Enum (keine hartcodierten UI-Strings im Parser).
- **`network/`**:
  - `NetworkUtils.kt`: Explizites Wi-Fi-`Network`-Binding (inkl. Fallback auf LAN-only-WLAN bei aktivem Mobilfunk) und `Proxy.NO_PROXY` für HTTP und TCP-Sockets.
  - `SubnetScanner.kt`: Durch `Semaphore(32)` begrenzter `/24`-Subnetz-Scanner über priorisierte Drucker-Ports (`preferred`, `80`, `631`, `9100`, `515`).
- **`pcl/`**:
  - `PclConverter.kt`: PDF-zu-PCL5e-Rasterizer mit `BufferedOutputStream` (32 KB), BT.601-Luminanz-Schwellenwert, Trailing-Whitespace-Trimming, TIFF-PackBits-RLE (`ESC*b2M`) und deterministischem Resource-Cleanup.
- **`ui/`**:
  - `theme/Theme.kt` & `theme/Type.kt`: Hardware-inspiriertes adaptives Material-3-Theme (System Light/Dark via `isSystemInDarkTheme()`, `BrotherTheme`, `LocalBrotherColors`, `BrotherTypography`, `TabularMetricStyle` mit `tnum`).
  - `settings/SettingsUiState.kt` & `SettingsViewModel.kt`: Unidirektionaler State-Flow (`StateFlow<SettingsUiState>` + `SharedFlow<SettingsEvent>`), keine Netzwerkanfragen pro Tastendruck.
  - `settings/SettingsScreen.kt`: Hardware-Frontpanel-Konsole (`PrinterFrontPanel`, 10-Segment-`TonerLevelGauge`, 3-Spalten-Telemetrie) + flache Hairline-Sektionen mit taktilen `SegmentedSetting`-/`TrayGridSetting`-Steuerungen und `DiagnosticActionRow`s inkl. `@Preview`.

---

## 5. Entwicklungs-, Protokoll- & Qualitätsregeln

1. **Main-Thread-Vertrag bei `PrintService`:** Alle `PrintJob`-Eigenschaften (`document.data`, `info.copies`, `info.attributes`) **zwingend auf dem Main-Thread** auslesen, bevor die Übertragung an `Dispatchers.IO` übergeben wird. Umgekehrt darf kein Blocking I/O auf dem Main-Thread stattfinden.
2. **Protokoll- & Hardware-Kompatibilität:**
   - IPP-Framing, Port-80-Fallback, Wi-Fi-Binding (`Proxy.NO_PROXY`) und PCL5e-Kommandos (`ESC E`, `ESC*b2M`) niemals ohne Verifikation gegen die Unit-Tests verändern.
   - Unit-Tests unter `app/src/test/java/dev/mariolange/brotherhl6180dw/` (`PrinterSettingsTest`, `IppEncoderTest`, `IppResponseParserTest`, `PclPackBitsTest`) müssen bei jeder Änderung grün bleiben.
3. **Lokalisierung (Zweisprachig EN + DE):** Neue oder geänderte UI-Texte **immer** konsistent in beiden String-Dateien pflegen (keine hartcodierten UI-Strings im Kotlin-Code):
   - `app/src/main/res/values/strings.xml` (Englisch / Default)
   - `app/src/main/res/values-de/strings.xml` (Deutsch)
4. **Saubere Modularisierung & geringe APK-Größe:**
   - Neue Features in passende Pakete auslagern, nicht in `SettingsActivity.kt` oder `Hl6180dwPrintService.kt` anhängen.
   - Keine schweren Icon-Bibliotheken wie `material-icons-extended` hinzufügen – stattdessen kompakte Vector-Drawables in `res/drawable/` nutzen.
5. **Native Android- & Compose-Standards:**
   - Alle Touch-Targets mindestens `48×48 dp`; allein stehende `IconButton`s immer mit lokalisierter `contentDescription`.
   - Kein Launcher-Icon (`CATEGORY_LAUNCHER`) im `AndroidManifest.xml` hinzufügen.
   - Einmalige UI-Meldungen (Toasts/Fehler) über `SettingsEvent` (`SharedFlow`) statt direkt aus Netzwerk-/Service-Klassen auslösen.
