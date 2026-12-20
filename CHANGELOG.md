# Changelog

All notable changes to Folio are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and releases adhere to Semantic Versioning.

## [2.0.0] - 2026-12-19

### Added

- **Strictly Offline Study Vault (`com.folio.reader`)** with zero `INTERNET` permission, zero telemetry, and Room + DataStore local persistence.
- **Pure Domain Engine** (`WcagColorAdapter`, `LatexReflowParser`, `LatexLinter`, `VaultRules`, `DocumentSearchEngine`) with zero Android or I/O imports.
- **Hardened Local Reader Canvas** (`LocalLatexWebView`) with strict CSP enforcement, blocked external requests, zero-reload CSS typography updates, Volume-Key paged scrolling, native overscroll physics, lifecycle scroll flushes, and leak-free disposal.
- **Five Curated Reading Themes** (Paper Daylight, Warm Sepia, Sage Eye-Rest, Charcoal Night, AMOLED Midnight) with automatic WCAG `>= 4.5:1` contrast adaptation and AMOLED non-pure-white halation control.
- **Floating Workspace Navigation Shell** featuring a pill-shaped `FloatingSearchBar`, squircle `SpeedDialFab` with spring choreography, bottom pill navigation, and elevated rounded modal sheets.
- **Inline Source Editor & Diagnostics** with live syntax/environment linting and line-level diagnostic detail dialogs.
- **Versioned Vault Backup Format (`schemaVersion: 2`)** via `ZipArchiveAdapter` with strict zip-slip protection, canonical destination verification, entry/size caps, and forward-compatible unknown-field tolerance while rejecting unsupported schema versions.
- **Glassmorphic Adaptive Launcher Icon & Core Splash Screen API** with light/dark theme backdrops and smooth alpha/scale-out exit animation.
- **Release Hardening & Automated CI/CD** with R8 minification/resource shrinking, ProGuard rules, environment-driven signing, continuous integration workflow, and tagged/manual release workflow.
