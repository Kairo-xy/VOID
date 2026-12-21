# VOID — Implementation Roadmap

> **See beyond your storage.**  
> Package: `com.void.explorer` · Platform: Native Android (Kotlin + Jetpack Compose + Material 3) · Target: `minSdk 26` / `targetSdk 35`

## Pre-Flight Audit Summary
- **Workspace:** Clean repository root (`/home/antigravity`)
- **Installed JDK:** OpenJDK 21.0.13 (`/usr/lib/jvm/java-21-openjdk-amd64`)
- **Installed Gradle:** Gradle 8.8 (wrapper pinned to 8.8)
- **Installed Android SDK:** `/opt/android-sdk` (`android-34`, `android-35`, `android-36`; build-tools `33.0.2`, `34.0.0`, `35.0.0`)
- **Pinned Toolchain:** AGP `8.5.2`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, Compose BOM `2024.10.01`, Room `2.6.1`, DataStore `1.1.1`, WorkManager `2.9.1`, Coil `2.7.0`, zip4j `2.11.5`.

## Phased Execution Plan
| Phase | Scope | Hard Gate | Status |
|---|---|---|---|
| **Phase 1 — Foundation** | Gradle/dependencies, `VoidDatabase` (Room schema + indices + migration), `VoidPreferencesStore` (DataStore), `VoidContainer` DI, `VoidTheme` tokens | Clean compile | In Progress |
| **Phase 2 — Navigation & Core UI** | 5-tab navigation shell (`Home`, `Explorer`, `Vision`, `Clean`, `Lab`), global top bar (Search, Queue, Settings), reusable `ui/components/*`, Settings & Personalization | Clean compile | Pending |
| **Phase 3 — Storage Layer & Permissions** | `VoidFileNode`, `StorageRepository`, SAF persisted grants, `MediaStore` fast-path batch queries, `DocumentsContract` cursors, `VoidFileOperations` persistent queue & Conflict Resolver, `VOID Bin` safe delete | Clean compile | Pending |
| **Phase 4 — Explorer & Previews** | Breadcrumbs, multi-root selector, list/compact/grid views, sorting, multi-select, file ops, built-in previews (Image zoom/pan, PDF via `PdfRenderer`, streaming text/code head, audio/video playback, ZIP listing) | Clean compile | Pending |
| **Phase 5 — Scanner & Home** | Incremental coroutine scanner (`Dispatchers.IO.limitedParallelism(4)`), Room rollups, cancel/exclude/rescan, Home dashboard (System vs Scanned transparency, delta card, categories, quick actions, customizable modules) | Clean compile | Pending |
| **Phase 6 — VOID Vision** | Squarified treemap layout engine + interactive `Canvas`, zoom/drill-down, category breakdown, largest folders/files, Cold Folders, scan history & snapshot diff | Clean compile | Pending |
| **Phase 7 — VOID Clean** | Large files, 3-stage duplicate finder (size → partial 64KB+64KB SHA-256 → full streaming SHA-256), empty folders, old downloads, APKs, mandatory Review Screen | Clean compile | Pending |
| **Phase 8 — Search, Archive & Lab** | `SearchQueryParser` + Search UI, `zip4j` archive browser/extractor/creator/verifier, Metadata inspector, streaming SHA-256/SHA-1 hasher, file compare, batch rename with preview, extension analyzer, CSV/JSON SAF export, scan logs | Clean compile | Pending |
| **Phase 9 — Testing & Optimization** | Unit tests (formatter, query parser, treemap, duplicate detector, batch rename, conflict naming), Room DAO tests, Compose UI tests, memory/thumbnail/a11y tuning | `./gradlew testDebugUnitTest` passes | Pending |
| **Phase 10 — CI/CD, APK & Docs** | `.github/workflows/android-build.yml`, `README.md`, R8 release config, final `./gradlew assembleDebug` verification | Clean APK build & report | Pending |
