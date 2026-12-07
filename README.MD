# Good kids PDF Viewer

**Package ID:** `com.GoodkidsPDFViewer.pdfmobile`  
**Version:** `2.0.0` (`versionCode = 2`)  
**Min / Target SDK:** Android 8.0 (API 26) / API 36

A clean, lightweight, 100% offline native Android PDF reader built with Kotlin, Jetpack Compose, Material 3, Android's Storage Access Framework (SAF), and native `android.graphics.pdf.PdfRenderer`.

---

## Key Features

- **Zero Permissions Required:** Opens local PDF files exclusively through Android's system file picker (`OpenDocument` / Storage Access Framework) without requesting `READ_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, or `INTERNET`.
- **Native PDF Rendering:** Crisp, pinch-to-zoom and double-tap zoomable PDF pages powered by `android.graphics.pdf.PdfRenderer`.
- **Navigation & Bookmarks:** Swipe or button page turns, jump-to-page slider/input dialog, and persistent page bookmarks.
- **Local Recents & Reader Mode:** Stores recent document references, last-read page positions, bookmarks, and dark/light reader background preference locally in Jetpack DataStore.
- **In-App Offline Privacy Screen:** Clear breakdown of on-device data handling with one-tap clearing of local history and bookmarks.

---

## Privacy Policy (Google Play Store)

**Effective Date:** December 6, 2026  
**App Name:** Good kids PDF Viewer  
**Package Name:** `com.GoodkidsPDFViewer.pdfmobile`  
**Contact Email:** `maache.fayssal@univ-ouargla.dz`

### 1. Overview

Good kids PDF Viewer is designed for children, families, and general users who want a simple, private, offline PDF reader. **We do not collect, store on external servers, sell, or share any personal or usage data.**

### 2. Data Collection & Sharing

| Category | Collected | Shared with Third Parties | Notes |
| --- | --- | --- | --- |
| Personal Information (name, email, phone) | No | No | No account or sign-in exists. |
| Device Identifiers & Advertising IDs | No | No | No ads, no ad SDKs, no tracking. |
| Analytics & Crash Diagnostics | No | No | No telemetry or analytics SDKs. |
| PDF File Contents | No | No | Rendered strictly on-device via `PdfRenderer`. |

### 3. Permissions & File Access

- **No Internet Permission:** The app does not declare or use the `INTERNET` permission. All functionality runs 100% offline.
- **No Broad Storage Permissions:** The app does not request `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, or `MANAGE_EXTERNAL_STORAGE`.
- **Storage Access Framework (SAF):** The app only accesses the specific PDF files that the user explicitly selects through Android's system document picker, using scoped read permissions (`takePersistableUriPermission`).

### 4. Local On-Device Storage

To support recent documents, reading progress, page bookmarks, and the dark/light reader background toggle, the app stores the following preferences locally in Android's private Jetpack Preferences DataStore (`good_kids_pdf_preferences`) on the user's device:

- Document content URI references and display filenames
- Page counts, last-read page numbers, and saved bookmark page numbers
- Dark/light reader background preference

This data never leaves the device and is not accessible to other apps.

### 5. Data Retention & Deletion

Users can delete their recent document list, reading progress, and saved bookmarks at any time by:

1. Opening **Privacy & Safety** inside the app and tapping **Clear Recent History & Bookmarks**, or
2. Clearing app storage in Android System Settings, or
3. Uninstalling the app.

Clearing local history inside the app does not delete the user's original PDF files from their device.

### 6. Children's Privacy (Google Play Families Policy)

Good kids PDF Viewer is safe for children and complies with applicable children's privacy requirements (including COPPA and GDPR-K) because it operates entirely offline, contains no advertisements, includes no in-app purchases, and does not collect or transmit any personal information from users of any age.

### 7. Changes to This Privacy Policy

If future updates change how the app handles data or permissions, this Privacy Policy will be updated alongside the app release.

### 8. Contact

If you have questions about this Privacy Policy, please contact: **maache.fayssal@univ-ouargla.dz**
