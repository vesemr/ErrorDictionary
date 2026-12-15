# ErrorDictionary

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%2B%20Room%20DB-02569B)](https://developer.android.com/topic/architecture)
[![UI](https://img.shields.io/badge/UI-Material%20Design%203-6750A4)](https://m3.material.io)

**ErrorDictionary** (`com.vesemr.errordictionary`) is an offline-first native Android application designed as a fast, searchable **IT Error-Log & Technical Terminology Dictionary**. Built with modern **Kotlin**, **Room Database**, **MVVM architecture**, and **Material Design 3**, it provides developers, system administrators, and IT students with instant access to common system errors, root causes, solutions, and English pronunciation support without requiring an internet connection.

---

## Features

* **100% Offline Architecture:** Powered by a local **Room Database** pre-populated from structured JSON datasets—works anywhere with zero network dependency.
* **Smart Ranked Search:** Prioritizes exact error code matches, title matches, and description relevance for instant troubleshooting.
* **Category Filtering:** Quickly filter entries across core technical domains (`Linux`, `Windows`, `Docker`, `General / System`).
* **Favorites, History & Recent Views:** Bookmark critical errors, track recently inspected entries, and revisit previous searches with seamless legacy `SharedPreferences` migration.
* **Built-in English Pronunciation (TTS):** Listen to English technical terms and error descriptions directly from the detail sheet using Android's Text-to-Speech engine.
* **Material Design 3 & Adaptive Themes:** Clean, responsive interface with full **Light Mode** and **Dark Mode** support.
* **Optimized Release Build:** Configured with R8 code shrinking, resource optimization, and custom ProGuard rules for a lightweight APK footprint.

---

## Screenshots

| Light Mode | Detail & TTS Bottom Sheet | Dark Mode |
| :---: | :---: | :---: |
| ![Light Mode](docs/screenshots/light_home.png) | ![Detail Sheet](docs/screenshots/detail_sheet.png) | ![Dark Mode](docs/screenshots/dark_home.png) |

*(Place your emulator/device screenshots inside `docs/screenshots/` to display them here.)*

---

## Tech Stack & Architecture

The project follows Google's recommended **MVVM (Model–View–ViewModel)** architectural pattern with a single-source-of-truth `Repository` layer:

* **Language:** Kotlin (with Kotlin Coroutines for asynchronous database and I/O operations)
* **Local Persistence:** Room Database (`@Entity`, `@Dao`, `RoomDatabase`) + KSP2 annotation processing
* **Lifecycle & State:** `ViewModel`, `LiveData`, `lifecycle-runtime-ktx`
* **UI Components:** Material Components for Android (Material 3), `RecyclerView`, `BottomSheetDialog`, `ConstraintLayout`
* **Build System:** Gradle Kotlin DSL (`.kts`), Version Catalog (`libs.versions.toml`), R8 Minification & Resource Shrinking
* **Testing:**
  * **Unit Tests (`test`):** JUnit 4, `kotlinx-coroutines-test`, JSON dataset integrity & search ranking verification
  * **Instrumented Tests (`androidTest`):** Room database migration & persistence tests, Espresso UI tests

---

## Project Structure

```text
app/src/
├── main/
│   ├── assets/                 # Bundled bilingual IT error & terminology dataset (JSON)
│   ├── java/com/vesemr/errordictionary/
│   │   ├── data/local/         # Room Database, Entities, DAOs, and JSON seeder
│   │   ├── ErrorRepository.kt  # Single source of truth for data & search ranking
│   │   ├── ErrorViewModel.kt   # UI state management & coroutine scopes
│   │   ├── ErrorAdapter.kt     # RecyclerView adapter with diff updates
│   │   ├── ErrorItem.kt        # Domain model
│   │   └── MainActivity.kt     # Main UI, search, filtering, BottomSheet & TTS
│   └── res/                    # Material 3 themes (Day/Night), layouts, drawables & adaptive icons
├── test/                       # Local JVM unit tests (data integrity & search ranking)
└── androidTest/                # On-device Room migration & Espresso UI tests
```

---

## Installation

### Option 1: Direct APK Download (Recommended)
1. Go to the [**Releases**](https://github.com/vesemr/ErrorDictionary/releases) section of this repository.
2. Download the signed **`app-release.apk`** file from the latest release (`v2.0`).
3. Open the APK on your Android device (**Android 7.0 / API 24 or higher**) and allow installation from your browser/file manager if prompted.

### Option 2: Build from Source
1. Clone the repository:
   ```bash
   git clone [https://github.com/vesemr/ErrorDictionary.git](https://github.com/vesemr/ErrorDictionary.git)
   ```
2. Open the project in **Android Studio** (Ladybug / Meerkat or newer with JDK 17+).
3. Let Gradle sync dependencies automatically.
4. Run on an emulator or physical device via **Run > Run 'app'** (`Shift + F10`).

---

## Running Tests

```bash
# Run local JVM unit tests
./gradlew testDebugUnitTest

# Run instrumented Room & UI tests (requires connected device/emulator)
./gradlew connectedDebugAndroidTest
```