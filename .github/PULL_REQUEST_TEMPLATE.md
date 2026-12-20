## Summary

Describe what this pull request changes and why.

## Related Issue

Closes #

## Verification Checklist

- [ ] `./gradlew testDebugUnitTest` passes locally (including all `DomainAcceptanceTests`).
- [ ] `./gradlew lintDebug` passes with no new critical issues.
- [ ] `./gradlew :app:assembleDebug` builds cleanly.
- [ ] `app/src/main/AndroidManifest.xml` still declares **zero** network permissions (`INTERNET`, etc.).
- [ ] Pure domain files under `domain/` remain free of Android, Room, SQLite, or I/O imports.
- [ ] No vendor trademark names, external URLs, remote fonts, or hardcoded credentials were introduced.
- [ ] UI changes preserve `enableEdgeToEdge()`, `48.dp` minimum touch targets, `Icons.AutoMirrored.Rounded.*`, and single-line horizontal pill/chip labels.
- [ ] No keystores, `.env` files, or release credentials are included in this diff.

## Screenshots / Notes (Optional)

Attach before/after captures or notes for UI and rendering changes.
