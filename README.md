<p align="center">
  <img src="docs/saferqr-icon.png" alt="SaferQR App Icon" width="128" />
</p>

# SaferQR

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

**SaferQR** is a security-focused Android QR & barcode payload inspector built with **Kotlin**, **Jetpack Compose**, **CameraX**, **ML Kit Barcode Scanning (offline)**, **OkHttp**, and **Room**. It reveals what a QR code or barcode actually does before your phone opens a link, dials a number, or joins a Wi-Fi network.

## Key Features

- **Offline Raw Payload Preview (ML Kit + CameraX)**
  - Scans QR codes, Wi-Fi tags (`WIFI:`), vCards / MECARDs, product barcodes (EAN-13, EAN-8, UPC-A, UPC-E, Code 128, PDF417, Data Matrix, Aztec), SMS, Email, Phone, and Geo payloads completely offline.
  - Supports scanning from gallery images and manual paste/test inspection.
  - Displays structured fields alongside an expandable **Exact Raw Payload** monospace block — never auto-opens links or silently joins Wi-Fi networks.
- **Security Risk Engine**
  - Flags dangerous URI schemes (`javascript:`, `data:`, `file:`, `intent:`), unencrypted `http://`, Punycode/IDN homographs (`xn--`), direct IP hosts, embedded `@` credentials, high-risk TLDs, Open/WEP Wi-Fi networks, and invalid GS1 barcode check digits.
  - Extracts hidden query parameters, highlights tracking parameters (`utm_*`, `fbclid`, `gclid`, etc.), and offers **Open Without Trackers**.
- **Redirect & Domain Check**
  - Unrolls shortened URLs (`bit.ly`, `tinyurl.com`, `t.co`, `rb.gy`, etc.) in the background using OkHttp with manual hop tracking (no cookies, no body download, `HEAD` with `GET` fallback).
  - Displays the full hop-by-hop redirect chain with HTTP status codes, HTTPS lock indicators, HTTPS downgrade alerts, and SSRF protection blocking private/loopback IP redirects.
- **Clean Offline Scan History (Room Database)**
  - Automatically logs scanned Wi-Fi passwords, restaurant menus, links, contacts, and product barcodes offline.
  - Searchable across titles, raw payloads, resolved final URLs, and custom notes; filterable by category (`Pinned`, `Wi-Fi`, `Links`, `Menus`, `Products`, `Contacts`) with custom labeling and pinning.

## Demo

See [demo/saferqr-demo.mp4](demo/saferqr-demo.mp4) for a live Android emulator walkthrough.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
