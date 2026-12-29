# SaferQR Architecture

## Overview

**SaferQR** (`com.saferqr.app`) follows a clean, offline-first Android MVVM architecture with Jetpack Compose, CameraX, ML Kit Barcode Scanning, OkHttp, and Room.

## Package Structure

- `com.saferqr.app.domain.model` — Immutable domain models (`ParsedPayload`, `SecurityAssessment`, `RiskLevel`, `RedirectHop`, `UnrollResult`, `InspectionResult`).
- `com.saferqr.app.domain.parser` — Offline `PayloadParser` (URLs + tracker detection, `WIFI:`, vCard/MECARD, GS1 product barcodes, SMS, Email, Phone, Geo) and `BarcodeValidators` (GS1 modulo-10 check digits & EAN-13 country prefixes).
- `com.saferqr.app.domain.security` — `SecurityAnalyzer` risk-scoring engine for schemes, Punycode/IDN homographs, direct IP hosts, embedded credentials, shorteners, Open/WEP Wi-Fi, HTTPS downgrades, and SSRF blocks.
- `com.saferqr.app.data.network` — `RedirectUnroller` using OkHttp with `followRedirects(false)`, `HEAD` + lightweight `GET` fallback, loop cap, and private/loopback IP SSRF protection.
- `com.saferqr.app.data.local` — `SaferQrDatabase` (`safer_qr_history.db`), `ScanHistoryEntity`, and `ScanHistoryDao` for offline searchable scan history.
- `com.saferqr.app.data.repository` — `HistoryRepository` coordinating Room persistence, payload reconstruction, and redirect unrolling.
- `com.saferqr.app.scanner` — `BarcodeAnalyzer` bridging CameraX `ImageAnalysis` and gallery image URIs to offline ML Kit `BarcodeScanning`.
- `com.saferqr.app.ui` — `InspectorViewModel`, `ScannerScreen`, `HistoryScreen`, `PayloadInspectorSheet`, and Material 3 dark theme (`SaferQrTheme`).
