# VOID

> **See beyond your storage.**

Native Android storage intelligence engine and minimalist AMOLED file explorer built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and **DataStore**.

- **Application ID:** `com.void.explorer`
- **AGP Namespace / Kotlin Package:** `com.voidexplorer.app` *(Note: `void` is a reserved Java keyword, so AGP requires a non-keyword `namespace` for generated `R`/`BuildConfig` Java classes while keeping the installable `applicationId` as `com.void.explorer`.)*
- **Design Language:** Pure-AMOLED Minimalism (`#000000` true black, hairline `#242424` borders, crisp tabular numerals `tnum`)
- **Zero Bloat:** Zero `INTERNET` permission, zero ads, zero analytics, zero root/Shizuku required.

## Architecture

```mermaid
flowchart TD
    UI["Compose UI (5-Tab Shell + Search + Settings + Previews)"] --> VM["VoidMainViewModel (StateFlow / UDF)"]
    VM --> Domain["Pure Domain Engines (SearchQueryParser, SquarifiedTreemapLayout, DuplicateDetector, BatchRenamePlanner)"]
    VM --> Storage["StorageRepository (SAF DocumentsContract + MediaStore + StatFs)"]
    VM --> Ops["VoidFileOperations Queue (Copy/Move/Delete/VOID Bin)"]
    VM --> Scanner["VoidScannerEngine (bounded parallelism=4)"]
    VM --> Archive["VoidArchiveEngine (zip4j)"]
    Scanner --> DB["Room (VoidDatabase + indices)"]
    Ops --> DB
    VM --> Prefs["DataStore (VoidPreferencesStore)"]
```

## Product Pillars
1. **Home** — Dual storage transparency (*System Storage* via `StatFs` vs *VOID Scanned Storage*), scan delta card, category jumps, quick actions, favourites, recent & largest files.
2. **Explorer** — Scoped-storage `content://` (SAF) & `MediaStore` browsing, breadcrumbs, List/Compact/Grid views, multi-select, real file ops (Create Folder, Rename, Copy, Move, Delete/VOID Bin, Share, Bookmark), built-in previews (zoomable images, `PdfRenderer` PDFs, streaming 64 KB text/code head, ZIP entry listing).
3. **Vision** — Interactive squarified treemap (`Canvas`), category breakdown bars, largest folders/files, Cold Folders, scan history & snapshot diff.
4. **Clean** — Large files (configurable 50 MB / 100 MB / 500 MB / 1 GB), **3-stage duplicate finder** (exact size → partial 64 KB + 64 KB SHA-256 → full streaming SHA-256), empty folders, old downloads, APKs, always ending at a mandatory **Review Screen**.
5. **Lab** — Metadata inspector, streaming SHA-256 / SHA-1 hasher with expected checksum verification, byte-level file comparison, batch rename with live Before → After preview, extension analyzer, `zip4j` archive inspector/creator, CSV/JSON SAF export, and scan logs.

## Scoped Storage & Permissions Guide
- **No `MANAGE_EXTERNAL_STORAGE` requested.** Play Store compliant out of the box.
- Uses **Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`)** with `takePersistableUriPermission` for deep folder scanning and read/write operations.
- Uses granular **Android 13+ MediaStore permissions** (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`) for fast library queries.
- `Android/data` and `Android/obb` are treated as restricted on modern Android and logged transparently without crashing or looping.

## Build & Test Commands
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Run Android lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Build minified R8 release APK (uses env vars or local keystore.properties when present)
./gradlew assembleRelease
```

## License
MIT License.
