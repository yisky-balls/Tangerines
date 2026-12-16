# Tangerines (v1.0.0)

Local-first, widget-first, and chat-first Android calorie & body-weight tracker built with Kotlin, Jetpack Compose, Room, Jetpack Glance, WorkManager, and Gemini Structured Outputs.

## Features

- **Zero-Cooldown Chat & Voice Input**: Non-blocking sequential FIFO input queue (`Channel`) with optimistic bubbles + instant local-DB fast path (~5 ms) for foods in your local `FoodDatabase`.
- **Today Overview**: One-tap `Chat | Oggi` switcher showing a clean, time-grouped daily food ledger with macro percentages, inline editing, and food/macro replacement.
- **Hybrid Deterministic Macros**: Exact `/100g` recalculation from Room `FoodDatabase` with head-noun-anchored Italian matching, falling back to Gemini Structured Outputs (`ADD`, `UPDATE`, `REPLACE`, `DELETE`, `PROPOSE_DB_ITEM`, `LOG_WEIGHT`, `NO_OP`) for freeform foods and nutrition-label OCR photos.
- **Widget-First Home Experience**: 2×1 and 4×1 (`+1` quick fruit counter) Jetpack Glance widgets in OLED dot-matrix style (`Doto` + `Space Grotesk`), with background microphone voice logging that never pulls you off the home screen.
- **Progressi Analytics Dashboard**: Daily macro donut & Bulk/Cut-aware `0–100` score, weekly weight pace (linear regression), adaptive TDEE estimation, 28-day dot-matrix consistency calendar & streak, top foods by kcal/protein/grams, interactive weight & calorie charts, and compact bottom-sheet weight logging.
- **Silent Google Sheets Sync**: Background WorkManager sync (`UPSERT`/`DELETE` meals + `Weight Tracking` upserts) to your own Google Sheet via [apps-script/Code.gs](apps-script/Code.gs), with optimistic concurrency protection.

## Tech Stack

- **UI**: Jetpack Compose + Material 3 + custom OLED Dot-Matrix theme (`Doto` & `Space Grotesk`)
- **Storage**: Room SQLite (WAL mode, atomic `withTransaction` writes) + Preferences DataStore (secrets excluded from cloud backup)
- **Widgets**: Jetpack Glance AppWidget + Foreground Microphone Service
- **Networking**: Shared OkHttp HTTP/2 connection pool + Kotlinx Serialization + transient exponential backoff
- **Background Sync**: AndroidX WorkManager + Google Apps Script webhook

## Build & Test

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build R8-optimized v1.0.0 release APK
./gradlew assembleRelease
```

## Google Sheets Setup

1. Open your Google Sheet → **Extensions → Apps Script**.
2. Paste [apps-script/Code.gs](apps-script/Code.gs) (also copyable from **Settings → Code.gs** inside the app).
3. Deploy as **Web App** (*Execute as: Me*, *Who has access: Anyone*) and paste the `/exec` URL in **Settings**.
