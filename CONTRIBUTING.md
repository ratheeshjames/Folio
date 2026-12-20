# Contributing to Folio

Thank you for helping improve Folio. Every contribution must preserve Folio's strictly offline, white-labeled, low-clutter design philosophy.

## Core Engineering Rules

### 1. Pure Domain Separation

Everything under `app/src/main/java/com/folio/reader/domain/` must remain **pure Kotlin**:

- Zero Android SDK imports (`android.*`, `androidx.*`).
- Zero SQLite, Room, file I/O, or network imports.
- Strictly immutable input and output data models (`data class`, `enum class`, `sealed interface`).
- Deterministic behavior given identical inputs (pass timestamps explicitly when needed).

### 2. Offline & White-Label Guarantees

- Never add `INTERNET` or other network permissions to `AndroidManifest.xml`.
- Never add analytics, crash-reporting, cloud-sync, or remote font/asset libraries.
- Never reference trademarked vendor names or external logos in UI copy, resources, docs, or comments.

### 3. UI & Accessibility Standards

- Use Jetpack Compose and Material 3 exclusively with centralized tokens in `ui/theme/`.
- Use `Icons.AutoMirrored.Rounded.*` for directional and mirrored icons.
- Enforce `48.dp` minimum touch targets on every interactive control.
- Provide meaningful `contentDescription` attributes on icons and images.
- Set `maxLines = 1`, `softWrap = false`, and `Modifier.wrapContentWidth()` on pill, button, and chip labels inside unconstrained horizontal rows.
- Keep `enableEdgeToEdge()` and proper `WindowInsets` padding intact.
- Prefer generous whitespace and M3 tonal surface elevation over divider lines or stacked borders.

### 4. Code Style

- Keep Kotlin files concise and focused (ideally under 500 lines).
- Use `ViewModel` + `StateFlow` + `collectAsStateWithLifecycle()` for screen state.
- Use `remember` and `derivedStateOf` to avoid unnecessary recompositions.
- Add `Modifier.testTag("snake_case_name")` to primary interactive controls.

## Unit Test Checklist

Before opening a pull request, run:

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew :app:assembleDebug
```

Confirm that `app/src/test/java/com/folio/reader/domain/DomainAcceptanceTests.kt` passes all acceptance test suites covering these 7 core behaviors (plus archive safety and schema validation):

- [ ] **Print-constraint stripping & math isolation** (`printConstraintStrippingAndMathIsolation`)
- [ ] **WCAG dark-theme contrast adaptation** (`wcagDarkThemeAdaptationRaisesContrastToMinimum`)
- [ ] **Zero-scroll progress guard without NaN** (`computeReadingProgressHandlesZeroScrollRangeWithoutNaN`)
- [ ] **LaTeX linter unmatched math/environment diagnostics** (`linterReportsUnmatchedMathDelimiterAndEnvironmentOnLineOne`)
- [ ] **Circular `\input` halting within depth bound** (`circularInputHaltsCleanlyWithinMaxDepth`)
- [ ] **Smart filtering & deterministic sorting** (`smartFilteringAndDeterministicSorting`)
- [ ] **Typography preference clamping bounds** (`typographyPreferencesClampOutOfBoundsValues`)
- [ ] **ZIP path-traversal & absolute-path rejection** (`zipArchiveRejectsTraversalAndAbsolutePaths`)
- [ ] **Backup manifest `schemaVersion` & forward-compatibility checks** (`backupManifestRejectsFutureSchemaVersionAndAllowsUnknownFields`)

## Pull Request Guidelines

1. Keep each pull request focused on a single feature, fix, or refactor.
2. Add or update unit tests for any domain logic, parser, archive, or theme changes.
3. Verify the manifest still declares zero network permissions.
4. Fill out every section of `.github/PULL_REQUEST_TEMPLATE.md`.
5. Ensure no keystores, `.env` files, or local credentials are staged in git.
