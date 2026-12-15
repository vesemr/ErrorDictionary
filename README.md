# IT Error-Log & Terminology Dictionary (Android)

A native, offline-first bilingual (**English – Turkish**) Android reference application designed for software developers and Computer Programming students. The application bridges the gap between English technical error logs and practical debugging workflows by providing formal English definitions, audio pronunciation, Turkish root-cause analyses, step-by-step solutions, and code snippets.

---

## Key Features

* **Comprehensive Bilingual Database (114 Entries):** Covers essential software, system, and DevOps errors across **7 core categories**:
    * `Runtime` (`NullPointerException`, `OutOfMemoryError`, `StackOverflowError`, `ConcurrentModificationException`, etc.)
    * `Web / HTTP` (`400 Bad Request`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found`, `429 Too Many Requests`, `500/502/503`, etc.)
    * `Database / SQL` (`SQLSTATE[28000]`, `Error 1064 Syntax Error`, `Error 1213 Deadlock`, `Foreign Key Constraint Fails`, etc.)
    * `Network` (`ERR_CONNECTION_REFUSED`, `DNS_PROBE_FINISHED_NXDOMAIN`, `CORS Policy`, `SSLHandshakeException`, etc.)
    * `Syntax & Build` (`SyntaxError`, `Cannot Find Symbol`, `Segmentation Fault`, `npm ERESOLVE`, `ModuleNotFoundError`, etc.)
    * `Android & Git` (`NetworkOnMainThreadException`, `ANR`, `InflateException`, `Git Merge Conflict`, `Detached HEAD`, etc.)
    * `OS & Docker` (`Linux EACCES / ENOSPC / OOM Killer`, `Windows 0x80070005 / 0xC0000005 / BSOD`, `Docker Daemon / Port Allocated / Exit 137`, etc.)
* **Real-Time Dual-Locale Search:** Instant filtering via `SearchView` and `RecyclerView` across English error codes, technical definitions, and Turkish explanations using `Locale.ENGLISH` and `tr-TR` case rules.
* **Non-Blocking English Text-to-Speech (TTS):** Built-in pronunciation engine (`android.speech.tts.TextToSpeech`) executed on a background `ExecutorService` with Android 11+ `<queries>` package visibility support to prevent UI freezes (ANR).
* **Persistent Bookmarks:** Save frequently encountered errors to a dedicated **★ Favoriler** tab backed by `SharedPreferences` with in-memory caching.
* **Clipboard & Cross-App Sharing:** One-tap copying (`ClipboardManager`) and sharing (`Intent.ACTION_SEND`) for quick troubleshooting collaboration.
* **100% Offline Architecture:** Powered by an embedded `assets/errors.json` dataset parsed natively with `org.json` on a background thread, requiring zero internet connection or third-party dependencies.

---
~~~~
## Project Structure
~~~~~~~~~~~~
```text~~~~~~~
app/src/main/
├── AndroidManifest.xml              # App permissions & TTS_SERVICE <queries> visibility
├── assets/
│   └── errors.json                  # Offline JSON dataset (114 bilingual error logs)
├── java/com/example/errordictionary/
│   ├── MainActivity.java            # UI controller, background loader, SearchView, filters & TTS
│   ├── ErrorAdapter.java            # RecyclerView adapter with dual-locale search filtering
│   ├── ErrorItem.java               # Data model (POJO) representing a single error entry
│   ├── JsonHelper.java              # Buffered asset stream reader and org.json parser
│   └── FavoritesHelper.java         # Persistent bookmark manager using SharedPreferences
└── res/layout/
    ├── activity_main.xml            # Main screen layout (Header, SearchView, 9 Filter Chips, List)
    ├── item_error.xml               # CardView layout for individual list items with favorite badge
    └── dialog_error_detail.xml      # Detailed bilingual modal view with TTS and action buttons