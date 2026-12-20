# Folio

Folio is a strictly offline, white-labeled Android LaTeX document reader and personal study vault built with 100% Kotlin, Jetpack Compose, Material 3, MVVM, and `StateFlow`.

## Offline Privacy Guarantee

Folio is designed to stay completely air-gapped on your device:

- **Zero `INTERNET` permission** — verified directly in `app/src/main/AndroidManifest.xml`.
- **Zero telemetry, analytics, or remote SDKs** — no crash reporters, no remote config, no background sync.
- **Zero remote fonts or CDN assets** — all UI typography and reading-canvas styles run locally.
- **Hardened local WebView** — network loads blocked (`blockNetworkLoads = true`, `blockNetworkImage = true`), strict `Content-Security-Policy`, and `shouldInterceptRequest` allowlisting only canonical local document assets.
- **User-owned backups** — all vault data exports cleanly to a versioned local `.zip` archive (`schemaVersion: 2`) via the system Storage Access Framework.

## Feature Highlights

- **Reflowable LaTeX Reader** — strips print-only layout constraints (`multicols*`, `\scriptsize`, etc.) while isolating inline (`$...$`) and display (`$$...$$`, `align*`) math environments.
- **WCAG-Aware Curated Themes** — Paper Daylight, Warm Sepia, Sage Eye-Rest, Charcoal Night, and AMOLED Midnight with automatic binary-search contrast adaptation (`>= 4.5:1`) for colored text tokens.
- **Zero-Reload Typography Controls** — live CSS custom property updates for font size, line spacing, margins, block spacing, typeface family, Formula-Only mode, and Volume-Key paged scrolling.
- **Interactive Outline & Annotations** — collapsible section navigation, jump-and-return chips, bookmarks, highlights, and study notes persisted in Room.
- **Inline Source Editor & Linter** — edits raw `.tex` source with immediate diagnostics for unmatched math delimiters, unclosed environments, and circular `\input` chains.
- **Personal Study Vault** — floating search bar, smart filters (`All`, `Favorites`, `Unread`, `In Progress`, `Recent`), deterministic sorting, custom folders, tag management, multi-select batch actions, and local study profile switching.
- **Safe ZIP Import & Standalone HTML Export** — zip-slip traversal protection, bounded entry sizes/counts, extension allowlisting, and self-contained HTML snapshots.

## Architecture

```text
+-------------------------------------------------------------------+
|                        Jetpack Compose UI                         |
|  VaultScreen  |  ReaderScreen  |  SourceEditorScreen  |  Modals   |
|  FloatingSearchBar  |  SpeedDialFab  |  LocalLatexWebView         |
+---------------------------------+---------------------------------+
                                  |
                         StateFlow / Actions
                                  v
+-------------------------------------------------------------------+
|                        MVVM Presentation                          |
|                FolioViewModel  +  UiState Models                  |
+---------------------------------+---------------------------------+
                                  |
                 +----------------+----------------+
                 v                                 v
+---------------------------------+ +-------------------------------+
|       Pure Domain Engine        | |      Local Data Layer         |
|  (zero Android or I/O imports)  | |  Room DB (Folders/Docs/Notes) |
|  - WcagColorAdapter             | |  Preferences DataStore        |
|  - LatexReflowParser            | |  VaultFileStore (internal)    |
|  - LatexLinter                  | |  ZipArchiveAdapter (schema v2)|
|  - VaultRules                   | |  HtmlSnapshotBuilder          |
|  - DocumentSearchEngine         | |  StarterDocumentSeeder        |
+---------------------------------+ +-------------------------------+
```

## Local Build Instructions

### Prerequisites

- JDK 21 (required by Robolectric API 36 unit tests; app bytecode remains Java 17 compatible)
- Android SDK with API 37 (`platforms;android-37.0`) and Build Tools `37.0.0` (`build-tools;37.0.0`)

### Build & Test Commands

```bash
# Run unit and Robolectric acceptance tests
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug

# Assemble a debug APK
./gradlew :app:assembleDebug

# Assemble a minified, resource-shrunk release APK (requires signing env vars)
KEYSTORE_PATH=/path/to/release.jks \
STORE_PASSWORD=your-store-password \
KEY_PASSWORD=your-key-password \
./gradlew :app:assembleRelease
```

Pass optional release version overrides via Gradle properties:

```bash
./gradlew :app:assembleRelease -PversionName=2.0.0 -PversionCode=2
```

### Signing & Upgrade Compatibility Warning

> **Important:** Android enforces signature continuity when updating an installed app. Release APKs built in CI without persistent repository secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) are signed with a freshly generated **ephemeral PKCS12 keystore**. An APK signed with an ephemeral keystore **cannot upgrade over a previously installed build** without uninstalling first. Always export a `.zip` vault backup before uninstalling or switching signing keys.

## Bundled Offline Fonts & Math Assets

Folio compiles and runs cleanly out of the box using platform fallback typefaces. To enable bundled static fonts and full offline equation typesetting, place local binaries in the directories documented in `app/src/main/assets/ASSETS_README.md`:

- **Reading Fonts (`app/src/main/res/font/`)**
  - `noto_sans_regular.ttf`, `noto_sans_medium.ttf`, `noto_sans_semibold.ttf`, `noto_sans_bold.ttf`
  - `noto_serif_regular.ttf`, `noto_serif_semibold.ttf`, `noto_serif_bold.ttf`
  - `jetbrains_mono_regular.ttf`, `jetbrains_mono_medium.ttf`, `jetbrains_mono_bold.ttf`
- **Offline KaTeX Assets (`app/src/main/assets/katex/`)**
  - Copy the local distribution JS, CSS, and font files without any external CDN references.

Note: When release resource shrinking (`isShrinkResources = true`) is enabled and optional `.ttf` binaries are dynamically resolved via `getIdentifier()`, add a `res/raw/keep.xml` file referencing `@font/*` so R8 retains every bundled font file.

## Backup & Restore Overview

Folio uses a portable, self-contained `.zip` backup archive containing:

- `manifest.json` — strictly validated `schemaVersion: 2` metadata covering folders, documents, reading positions, and annotations (unknown optional fields are tolerated for minor forward compatibility; incompatible schema versions are rejected safely before modifying local state).
- `files/` — all stored `.tex` sources and permitted local figure assets.

Export and restore archives from **Study Profile → Vault Backup & Restore**.

## Screenshots

| Vault | Reader (Paper Daylight) | Reader (Charcoal Night) | Source Editor |
| :---: | :---------------------: | :---------------------: | :-----------: |
| _Coming soon_ | _Coming soon_ | _Coming soon_ | _Coming soon_ |

## License

Folio is released under the [Apache License 2.0](LICENSE).
